import java.io.IOException;
import java.math.BigInteger;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Safely saves a built debug APK into a target directory as {@code version N.apk}
 * (1, 2, 3, ...) without ever overwriting or deleting existing files.
 *
 * <p>Uses only the Java standard library so it can be executed directly by Gradle via
 * {@code java gradle/scripts/ApkVersionSaver.java} on Linux, macOS, and Windows.
 */
public final class ApkVersionSaver {

    static final Pattern VERSION_FILE_PATTERN = Pattern.compile("^version ([1-9][0-9]*)\\.apk$");
    private static final Pattern METADATA_VARIANT_PATTERN =
        Pattern.compile("\"variantName\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern METADATA_SINGLE_OUTPUT_PATTERN =
        Pattern.compile("\"outputFile\"\\s*:\\s*\"([^\"]+)\"");
    private static final String DEFAULT_DEBUG_APK_NAME = "app-debug.apk";
    private static final String OUTPUT_METADATA_NAME = "output-metadata.json";
    private static final int MAX_COLLISION_RETRIES = 100;
    private static final Duration LOCK_TIMEOUT = Duration.ofSeconds(30);

    private static final ConcurrentHashMap<Path, ReentrantLock> JVM_LOCKS =
        new ConcurrentHashMap<>();

    private ApkVersionSaver() {}

    public static final class SaveResult {
        public final Path sourceApk;
        public final Path savedApk;
        public final BigInteger versionNumber;
        public final long sizeBytes;

        SaveResult(Path sourceApk, Path savedApk, BigInteger versionNumber, long sizeBytes) {
            this.sourceApk = sourceApk;
            this.savedApk = savedApk;
            this.versionNumber = versionNumber;
            this.sizeBytes = sizeBytes;
        }
    }

    public static void main(String[] args) {
        try {
            SaveResult result = runCli(args);
            System.out.println(
                "Saved debug APK version " + result.versionNumber
                    + " to " + result.savedApk
                    + " (" + result.sizeBytes + " bytes)."
            );
        } catch (Exception e) {
            System.err.println("ERROR: Failed to save numbered debug APK: " + e.getMessage());
            System.exit(1);
        }
    }

    static SaveResult runCli(String[] args) throws IOException {
        Path sourceFile = null;
        Path apkDir = null;
        Path targetDir = null;
        Path lockFile = null;

        for (int i = 0; i < args.length; i++) {
            String flag = args[i];
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("Missing value for argument: " + flag);
            }
            String value = args[++i];
            switch (flag) {
                case "--source":
                    sourceFile = Path.of(value);
                    break;
                case "--apk-dir":
                    apkDir = Path.of(value);
                    break;
                case "--target-dir":
                    targetDir = Path.of(value);
                    break;
                case "--lock-file":
                    lockFile = Path.of(value);
                    break;
                default:
                    throw new IllegalArgumentException("Unknown argument: " + flag);
            }
        }

        if ((sourceFile == null) == (apkDir == null)) {
            throw new IllegalArgumentException(
                "Specify exactly one of --source <apk-file> or --apk-dir <debug-apk-dir>."
            );
        }
        if (targetDir == null) {
            throw new IllegalArgumentException("Missing required argument: --target-dir <dir>.");
        }

        Path resolvedSource = (sourceFile != null)
            ? sourceFile.toAbsolutePath().normalize()
            : resolveDebugApkFromDir(apkDir.toAbsolutePath().normalize());
        Path resolvedTargetDir = targetDir.toAbsolutePath().normalize();
        Path resolvedLockFile = (lockFile != null)
            ? lockFile.toAbsolutePath().normalize()
            : resolvedTargetDir.resolve(".apk-version.lock");

        return saveDebugApk(resolvedSource, resolvedTargetDir, resolvedLockFile);
    }

    /**
     * Resolves the built debug APK inside an AGP debug output directory, validating
     * {@code output-metadata.json} when present so a non-debug variant is rejected.
     */
    public static Path resolveDebugApkFromDir(Path apkDir) throws IOException {
        if (!Files.isDirectory(apkDir)) {
            throw new IOException("Debug APK output directory does not exist: " + apkDir);
        }
        Path metadataFile = apkDir.resolve(OUTPUT_METADATA_NAME);
        String outputFileName = DEFAULT_DEBUG_APK_NAME;

        if (Files.isRegularFile(metadataFile)) {
            String json = Files.readString(metadataFile, StandardCharsets.UTF_8);
            Matcher variantMatcher = METADATA_VARIANT_PATTERN.matcher(json);
            if (!variantMatcher.find()) {
                throw new IOException(
                    "Invalid " + OUTPUT_METADATA_NAME + ": missing variantName in " + metadataFile
                );
            }
            String variantName = variantMatcher.group(1);
            if (!"debug".equals(variantName)) {
                throw new IOException(
                    "Refusing to copy non-debug APK variant '" + variantName + "' from " + apkDir
                );
            }
            Matcher outputMatcher = METADATA_SINGLE_OUTPUT_PATTERN.matcher(json);
            if (!outputMatcher.find()) {
                throw new IOException(
                    "Invalid " + OUTPUT_METADATA_NAME + ": missing outputFile in " + metadataFile
                );
            }
            String candidate = outputMatcher.group(1);
            if (candidate.isBlank()
                || candidate.contains("/")
                || candidate.contains("\\")
                || candidate.contains("..")) {
                throw new IOException(
                    "Unsafe outputFile path in " + OUTPUT_METADATA_NAME + ": '" + candidate + "'"
                );
            }
            outputFileName = candidate;
        }

        Path resolved = apkDir.resolve(outputFileName).normalize();
        if (!resolved.startsWith(apkDir)) {
            throw new IOException("Resolved APK path escapes output directory: " + resolved);
        }
        return resolved;
    }

    /**
     * Finds the highest existing {@code version N.apk} number in {@code targetDir}
     * (where N is a positive integer with no leading zeros). Returns {@link BigInteger#ZERO}
     * if the directory does not exist or contains no matching entries.
     */
    public static BigInteger findHighestVersion(Path targetDir) throws IOException {
        if (!Files.exists(targetDir)) {
            return BigInteger.ZERO;
        }
        if (!Files.isDirectory(targetDir)) {
            throw new IOException("Target path exists and is not a directory: " + targetDir);
        }
        BigInteger highest = BigInteger.ZERO;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(targetDir)) {
            for (Path entry : stream) {
                Path fileName = entry.getFileName();
                if (fileName == null) {
                    continue;
                }
                Matcher matcher = VERSION_FILE_PATTERN.matcher(fileName.toString());
                if (matcher.matches()) {
                    BigInteger num = new BigInteger(matcher.group(1));
                    if (num.compareTo(highest) > 0) {
                        highest = num;
                    }
                }
            }
        }
        return highest;
    }

    /**
     * Atomically copies {@code sourceApk} to the next {@code version N.apk} inside
     * {@code targetDir}, guarded by both an intra-JVM {@link ReentrantLock} and an OS
     * {@link FileLock}, plus non-overwriting publish semantics.
     */
    public static SaveResult saveDebugApk(Path sourceApk, Path targetDir, Path lockFile)
        throws IOException {
        Objects.requireNonNull(sourceApk, "sourceApk");
        Objects.requireNonNull(targetDir, "targetDir");
        Objects.requireNonNull(lockFile, "lockFile");

        // Validate source BEFORE acquiring lock or creating targetDir so failed builds
        // never create an empty apk/ directory.
        validateSourceApk(sourceApk);
        long sourceSize = Files.size(sourceApk);

        Path normalizedLock = lockFile.toAbsolutePath().normalize();
        Path normalizedTargetDir = targetDir.toAbsolutePath().normalize();

        ReentrantLock jvmLock = JVM_LOCKS.computeIfAbsent(normalizedLock, k -> new ReentrantLock());
        boolean jvmLocked = false;
        try {
            jvmLocked = jvmLock.tryLock(LOCK_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for APK save lock.", e);
        }
        if (!jvmLocked) {
            throw new IOException(
                "Timed out waiting for in-process APK save lock: " + normalizedLock
            );
        }

        try {
            Path lockParent = normalizedLock.getParent();
            if (lockParent != null) {
                Files.createDirectories(lockParent);
            }
            try (FileChannel lockChannel = FileChannel.open(
                normalizedLock,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE
            )) {
                FileLock fileLock = acquireFileLockWithTimeout(lockChannel, normalizedLock);
                try {
                    return copyWithLockHeld(sourceApk, sourceSize, normalizedTargetDir);
                } finally {
                    releaseQuietly(fileLock);
                }
            }
        } finally {
            jvmLock.unlock();
        }
    }

    private static void validateSourceApk(Path sourceApk) throws IOException {
        if (!Files.exists(sourceApk)) {
            throw new IOException("Source debug APK not found: " + sourceApk);
        }
        if (!Files.isRegularFile(sourceApk)) {
            throw new IOException("Source debug APK is not a regular file: " + sourceApk);
        }
        long size = Files.size(sourceApk);
        if (size <= 0L) {
            throw new IOException("Source debug APK is empty (0 bytes): " + sourceApk);
        }
    }

    private static FileLock acquireFileLockWithTimeout(FileChannel channel, Path lockPath)
        throws IOException {
        long deadlineNanos = System.nanoTime() + LOCK_TIMEOUT.toNanos();
        while (true) {
            try {
                FileLock lock = channel.tryLock();
                if (lock != null) {
                    return lock;
                }
            } catch (OverlappingFileLockException e) {
                // Retry briefly if another classloader/component holds a lock in this JVM.
            }
            if (System.nanoTime() >= deadlineNanos) {
                throw new IOException(
                    "Timed out acquiring file lock for safe APK numbering: " + lockPath
                );
            }
            try {
                Thread.sleep(50L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while waiting for APK file lock.", e);
            }
        }
    }

    private static SaveResult copyWithLockHeld(Path sourceApk, long sourceSize, Path targetDir)
        throws IOException {
        if (Files.exists(targetDir) && !Files.isDirectory(targetDir)) {
            throw new IOException("Target path exists and is not a directory: " + targetDir);
        }
        Files.createDirectories(targetDir);

        // Stage into a unique temp file in the target directory so partial copies never appear
        // as version N.apk and hard-linking stays on the same filesystem.
        String stagingName = ".apk-staging-" + ProcessHandle.current().pid()
            + "-" + UUID.randomUUID() + ".tmp";
        Path stagingFile = targetDir.resolve(stagingName);
        boolean stagingCreated = false;

        try {
            Files.copy(sourceApk, stagingFile);
            stagingCreated = true;

            long stagedSize = Files.size(stagingFile);
            if (stagedSize != sourceSize) {
                throw new IOException(
                    "Staged APK size mismatch: expected " + sourceSize + " bytes, got "
                        + stagedSize + " bytes."
                );
            }

            BigInteger highest = findHighestVersion(targetDir);
            for (int attempt = 0; attempt < MAX_COLLISION_RETRIES; attempt++) {
                BigInteger nextVersion = highest.add(BigInteger.ONE);
                Path destination = targetDir.resolve("version " + nextVersion + ".apk");
                if (Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) {
                    highest = nextVersion;
                    continue;
                }
                if (publishWithoutOverwrite(stagingFile, destination)) {
                    long publishedSize = Files.size(destination);
                    if (publishedSize != sourceSize) {
                        throw new IOException(
                            "Published APK size mismatch at " + destination + ": expected "
                                + sourceSize + " bytes, got " + publishedSize + " bytes."
                        );
                    }
                    return new SaveResult(sourceApk, destination, nextVersion, publishedSize);
                }
                highest = nextVersion;
            }

            throw new IOException(
                "Could not reserve a unique version N.apk filename after "
                    + MAX_COLLISION_RETRIES + " attempts in " + targetDir
            );
        } finally {
            if (stagingCreated) {
                try {
                    Files.deleteIfExists(stagingFile);
                } catch (IOException cleanupError) {
                    System.err.println(
                        "WARNING: Failed to remove temporary staging file " + stagingFile
                            + ": " + cleanupError.getMessage()
                    );
                }
            }
        }
    }

    /**
     * Publishes {@code stagingFile} to {@code destination} strictly without overwriting.
     *
     * @return {@code true} if published, {@code false} if {@code destination} already existed.
     */
    private static boolean publishWithoutOverwrite(Path stagingFile, Path destination)
        throws IOException {
        try {
            Files.createLink(destination, stagingFile);
            return true;
        } catch (FileAlreadyExistsException e) {
            return false;
        } catch (UnsupportedOperationException | SecurityException hardLinkUnavailable) {
            // Fallback for filesystems without hard-link support:
            // Files.copy without REPLACE_EXISTING uses exclusive create semantics (O_CREAT|O_EXCL).
            try {
                Files.copy(stagingFile, destination);
                return true;
            } catch (FileAlreadyExistsException e) {
                return false;
            }
        }
    }

    private static void releaseQuietly(FileLock lock) {
        if (lock != null && lock.isValid()) {
            try {
                lock.release();
            } catch (IOException ignored) {
                // Closing the underlying FileChannel also releases the lock.
            }
        }
    }
}
