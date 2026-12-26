plugins {
    id("com.android.application") version "9.1.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.gms.google-services") version "4.4.4" apply false
}

// Standalone task: runs only when explicitly invoked (never on sync, test, or assembleDebug).
tasks.register<Exec>("saveDebugApk") {
    group = "build"
    description = "Builds the debug APK and saves a non-overwriting copy to apk/version N.apk."
    dependsOn(":app:assembleDebug")
    outputs.upToDateWhen { false }

    val javaBin = if (System.getProperty("os.name").lowercase().contains("win")) {
        "bin/java.exe"
    } else {
        "bin/java"
    }
    val javaExecutable = java.io.File(System.getProperty("java.home"), javaBin).absolutePath

    commandLine(
        javaExecutable,
        layout.projectDirectory.file("gradle/scripts/ApkVersionSaver.java").asFile.absolutePath,
        "--apk-dir", layout.projectDirectory.dir("app/build/outputs/apk/debug").asFile.absolutePath,
        "--target-dir", layout.projectDirectory.dir("apk").asFile.absolutePath,
        "--lock-file", layout.projectDirectory.file(".gradle/save-debug-apk.lock").asFile.absolutePath,
    )
}
