import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Standalone JVM test runner exercising {@link ApkVersionSaver} against real temporary
 * directories, covering numbering, gaps, malformed names, errors, copy failure, and
 * both multi-threaded and multi-process concurrency.
 */
public final class ApkVersionSaverTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        Path scriptPath = Path.of(args.length > 0 ? args[0] : "gradle/scripts/ApkVersionSaver.java")
            .toAbsolutePath().normalize();

        runTest("emptyDirectoryStartsAtOneAndIncrements", ApkVersionSaverTest::testEmptyDirectory);
        runTest("gapsPickHighestPlusOneWithoutFilling", ApkVersionSaverTest::testGaps);
        runTest("unrelatedAndMalformedNamesIgnoredAndPreserved", ApkVersionSaverTest::testMalformedAndUnrelated);
        runTest("collidingDirectorySkippedAndPreserved", ApkVersionSaverTest::testCollidingDirectory);
        runTest("largeVersionNumberSupported", ApkVersionSaverTest::testLargeVersionNumber);
        runTest("missingAndEmptySourceFailWithoutCreatingTarget", ApkVersionSaverTest::testMissingAndEmptySource);
        runTest("nonDebugAndUnsafeMetadataRejected", ApkVersionSaverTest::testMetadataValidation);
        runTest("unwritableTargetFailsWithoutOverwriting", ApkVersionSaverTest::testUnwritableTarget);
        runTest("concurrentThreadsNeverOverwrite", ApkVersionSaverTest::testConcurrentThreads);
        runTest("concurrentProcessesNeverOverwrite", () -> testConcurrentProcesses(scriptPath));

        System.out.println("SUMMARY: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) {
            System.exit(1);
        }
    }

    @FunctionalInterface
    private interface TestBody {
        void run() throws Exception;
    }

    private static void runTest(String name, TestBody body) {
        try {
            body.run();
            passed++;
            System.out.println("PASS: " + name);
        } catch (Throwable t) {
            failed++;
            System.err.println("FAIL: " + name + " -> " + t.getMessage());
            t.printStackTrace(System.err);
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static Path makeTempDir(String prefix) throws IOException {
        return Files.createTempDirectory("attendx-apk-test-" + prefix + "-");
    }

    private static void deleteRecursively(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                try {
                    p.toFile().setWritable(true);
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static Path writeDummyApk(Path dir, String name, String content) throws IOException {
        Files.createDirectories(dir);
        Path file = dir.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static void testEmptyDirectory() throws Exception {
        Path root = makeTempDir("empty");
        try {
            Path src1 = writeDummyApk(root.resolve("src"), "a.apk", "payload-one");
            Path src2 = writeDummyApk(root.resolve("src"), "b.apk", "payload-two");
            Path target = root.resolve("apk");
            Path lock = root.resolve("locks/save.lock");

            ApkVersionSaver.SaveResult r1 = ApkVersionSaver.saveDebugApk(src1, target, lock);
            assertEquals(BigInteger.ONE, r1.versionNumber, "first version must be 1");
            assertEquals("version 1.apk", r1.savedApk.getFileName().toString(), "first filename");
            assertEquals("payload-one", Files.readString(r1.savedApk), "first content");

            ApkVersionSaver.SaveResult r2 = ApkVersionSaver.saveDebugApk(src2, target, lock);
            assertEquals(BigInteger.TWO, r2.versionNumber, "second version must be 2");
            assertEquals("version 2.apk", r2.savedApk.getFileName().toString(), "second filename");
            assertEquals("payload-one", Files.readString(r1.savedApk), "version 1 unchanged");
            assertEquals("payload-two", Files.readString(r2.savedApk), "version 2 content");
            assertEquals(2L, countEntries(target), "no leftover staging files in apk/");
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testGaps() throws Exception {
        Path root = makeTempDir("gaps");
        try {
            Path target = root.resolve("apk");
            writeDummyApk(target, "version 1.apk", "old-1");
            writeDummyApk(target, "version 3.apk", "old-3");
            writeDummyApk(target, "version 10.apk", "old-10");
            Path src = writeDummyApk(root.resolve("src"), "new.apk", "new-11");

            ApkVersionSaver.SaveResult result = ApkVersionSaver.saveDebugApk(
                src, target, root.resolve("save.lock")
            );
            assertEquals(BigInteger.valueOf(11), result.versionNumber, "must skip gaps to 11");
            assertEquals("version 11.apk", result.savedApk.getFileName().toString(), "filename");
            assertEquals("old-1", Files.readString(target.resolve("version 1.apk")), "v1 intact");
            assertEquals("old-3", Files.readString(target.resolve("version 3.apk")), "v3 intact");
            assertEquals("old-10", Files.readString(target.resolve("version 10.apk")), "v10 intact");
            assertEquals("new-11", Files.readString(result.savedApk), "v11 content");
            assertTrue(Files.notExists(target.resolve("version 2.apk")), "gap 2 must stay empty");
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testMalformedAndUnrelated() throws Exception {
        Path root = makeTempDir("malformed");
        try {
            Path target = root.resolve("apk");
            List<String> ignoredNames = List.of(
                "README.txt",
                "app-debug.apk",
                "version 0.apk",
                "version -2.apk",
                "version 01.apk",
                "version 099.apk",
                "version 1.0.apk",
                "Version 5.apk",
                "version  9.apk",
                "version 7.apk.bak",
                "version 8.apks",
                "my version 12.apk",
                "version abc.apk",
                "version1.apk"
            );
            for (String name : ignoredNames) {
                writeDummyApk(target, name, "keep-" + name);
            }

            Path src = writeDummyApk(root.resolve("src"), "app-debug.apk", "fresh-debug");
            ApkVersionSaver.SaveResult r1 = ApkVersionSaver.saveDebugApk(
                src, target, root.resolve("save.lock")
            );
            assertEquals(BigInteger.ONE, r1.versionNumber, "malformed names must not bump count");
            assertEquals("version 1.apk", r1.savedApk.getFileName().toString(), "starts at 1");

            for (String name : ignoredNames) {
                assertEquals(
                    "keep-" + name,
                    Files.readString(target.resolve(name)),
                    "unrelated file preserved: " + name
                );
            }
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testCollidingDirectory() throws Exception {
        Path root = makeTempDir("collision-dir");
        try {
            Path target = root.resolve("apk");
            writeDummyApk(target, "version 1.apk", "v1");
            Files.createDirectories(target.resolve("version 2.apk"));
            Path src = writeDummyApk(root.resolve("src"), "app-debug.apk", "v3");

            ApkVersionSaver.SaveResult result = ApkVersionSaver.saveDebugApk(
                src, target, root.resolve("save.lock")
            );
            assertEquals(BigInteger.valueOf(3), result.versionNumber, "skips dir named version 2.apk");
            assertTrue(Files.isDirectory(target.resolve("version 2.apk")), "dir preserved");
            assertEquals("v3", Files.readString(result.savedApk), "v3 saved");
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testLargeVersionNumber() throws Exception {
        Path root = makeTempDir("big");
        try {
            Path target = root.resolve("apk");
            String huge = "999999999999999999999999999";
            writeDummyApk(target, "version " + huge + ".apk", "old-huge");
            Path src = writeDummyApk(root.resolve("src"), "app-debug.apk", "next-huge");

            ApkVersionSaver.SaveResult result = ApkVersionSaver.saveDebugApk(
                src, target, root.resolve("save.lock")
            );
            assertEquals(
                new BigInteger(huge).add(BigInteger.ONE),
                result.versionNumber,
                "BigInteger version increment"
            );
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testMissingAndEmptySource() throws Exception {
        Path root = makeTempDir("missing");
        try {
            Path target = root.resolve("apk");
            Path lock = root.resolve("save.lock");

            expectThrows(
                () -> ApkVersionSaver.saveDebugApk(root.resolve("missing.apk"), target, lock),
                "missing APK must fail"
            );
            assertTrue(Files.notExists(target), "failed missing source must not create apk/");

            Path empty = root.resolve("empty.apk");
            Files.write(empty, new byte[0]);
            expectThrows(
                () -> ApkVersionSaver.saveDebugApk(empty, target, lock),
                "0-byte APK must fail"
            );
            assertTrue(Files.notExists(target), "failed empty source must not create apk/");
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testMetadataValidation() throws Exception {
        Path root = makeTempDir("metadata");
        try {
            Path releaseDir = root.resolve("release");
            writeDummyApk(releaseDir, "app-release.apk", "release-bytes");
            Files.writeString(
                releaseDir.resolve("output-metadata.json"),
                "{\"variantName\":\"release\",\"elements\":[{\"outputFile\":\"app-release.apk\"}]}"
            );
            expectThrows(
                () -> ApkVersionSaver.resolveDebugApkFromDir(releaseDir),
                "release variant must be rejected"
            );

            Path traversalDir = root.resolve("traversal");
            Files.createDirectories(traversalDir);
            Files.writeString(
                traversalDir.resolve("output-metadata.json"),
                "{\"variantName\":\"debug\",\"elements\":[{\"outputFile\":\"../secret.apk\"}]}"
            );
            expectThrows(
                () -> ApkVersionSaver.resolveDebugApkFromDir(traversalDir),
                "path traversal outputFile must be rejected"
            );

            Path badJsonDir = root.resolve("badjson");
            Files.createDirectories(badJsonDir);
            Files.writeString(badJsonDir.resolve("output-metadata.json"), "{broken");
            expectThrows(
                () -> ApkVersionSaver.resolveDebugApkFromDir(badJsonDir),
                "invalid metadata JSON must be rejected"
            );

            Path validDir = root.resolve("debug");
            writeDummyApk(validDir, "app-debug.apk", "debug-bytes");
            Files.writeString(
                validDir.resolve("output-metadata.json"),
                "{\"variantName\":\"debug\",\"elements\":[{\"outputFile\":\"app-debug.apk\"}]}"
            );
            assertEquals(
                validDir.resolve("app-debug.apk").toAbsolutePath().normalize(),
                ApkVersionSaver.resolveDebugApkFromDir(validDir),
                "valid debug metadata resolves"
            );
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testUnwritableTarget() throws Exception {
        Path root = makeTempDir("unwritable");
        try {
            Path src = writeDummyApk(root.resolve("src"), "app-debug.apk", "new-content");
            // Create a regular file at target path so creating target directory fails even as root.
            Path targetAsFile = root.resolve("apk");
            Files.writeString(targetAsFile, "not-a-directory");
            expectThrows(
                () -> ApkVersionSaver.saveDebugApk(src, targetAsFile, root.resolve("save.lock")),
                "file at targetDir path must fail cleanly"
            );
            assertEquals("not-a-directory", Files.readString(targetAsFile), "file untouched");
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testConcurrentThreads() throws Exception {
        Path root = makeTempDir("threads");
        try {
            int count = 8;
            Path target = root.resolve("apk");
            Path lock = root.resolve("save.lock");
            ExecutorService pool = Executors.newFixedThreadPool(count);
            CountDownLatch ready = new CountDownLatch(count);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<ApkVersionSaver.SaveResult>> futures = new ArrayList<>();

            for (int i = 0; i < count; i++) {
                final int id = i;
                Path src = writeDummyApk(root.resolve("src"), "t" + id + ".apk", "thread-payload-" + id);
                Callable<ApkVersionSaver.SaveResult> task = () -> {
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    return ApkVersionSaver.saveDebugApk(src, target, lock);
                };
                futures.add(pool.submit(task));
            }

            assertTrue(ready.await(10, TimeUnit.SECONDS), "all threads ready");
            start.countDown();

            Set<BigInteger> versions = new HashSet<>();
            Set<String> payloads = new HashSet<>();
            for (Future<ApkVersionSaver.SaveResult> f : futures) {
                ApkVersionSaver.SaveResult r = f.get(30, TimeUnit.SECONDS);
                assertTrue(versions.add(r.versionNumber), "duplicate version assigned: " + r.versionNumber);
                payloads.add(Files.readString(r.savedApk));
            }
            pool.shutdownNow();

            assertEquals(count, versions.size(), "all unique versions 1..N");
            for (int i = 1; i <= count; i++) {
                assertTrue(versions.contains(BigInteger.valueOf(i)), "missing version " + i);
            }
            assertEquals(count, payloads.size(), "no payload lost or overwritten");
            assertEquals((long) count, countEntries(target), "no leftover temp files");
        } finally {
            deleteRecursively(root);
        }
    }

    private static void testConcurrentProcesses(Path scriptPath) throws Exception {
        Path root = makeTempDir("processes");
        try {
            int count = 6;
            Path target = root.resolve("apk");
            Path lock = root.resolve("save.lock");
            String javaBin = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java"
            ).toString();

            List<Process> processes = new ArrayList<>();
            Set<String> expectedPayloads = new HashSet<>();
            for (int i = 0; i < count; i++) {
                String payload = "process-payload-" + i + "-" + "x".repeat(i * 17);
                expectedPayloads.add(payload);
                Path src = writeDummyApk(root.resolve("src"), "p" + i + ".apk", payload);
                ProcessBuilder pb = new ProcessBuilder(
                    javaBin,
                    scriptPath.toString(),
                    "--source", src.toString(),
                    "--target-dir", target.toString(),
                    "--lock-file", lock.toString()
                );
                pb.redirectErrorStream(true);
                processes.add(pb.start());
            }

            for (int i = 0; i < processes.size(); i++) {
                Process p = processes.get(i);
                String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                boolean finished = p.waitFor(45, TimeUnit.SECONDS);
                assertTrue(finished, "process " + i + " timed out: " + out);
                assertEquals(0, p.exitValue(), "process " + i + " failed: " + out);
            }

            Set<String> actualPayloads = new HashSet<>();
            for (int i = 1; i <= count; i++) {
                Path file = target.resolve("version " + i + ".apk");
                assertTrue(Files.isRegularFile(file), "missing " + file);
                actualPayloads.add(Files.readString(file));
            }
            assertEquals(expectedPayloads, actualPayloads, "every process payload preserved uniquely");
            assertEquals((long) count, countEntries(target), "no leftover temp files");
        } finally {
            deleteRecursively(root);
        }
    }

    private static long countEntries(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.count();
        }
    }

    private static void expectThrows(TestBody body, String message) {
        try {
            body.run();
        } catch (Exception expected) {
            return;
        }
        throw new AssertionError("Expected exception: " + message);
    }
}
