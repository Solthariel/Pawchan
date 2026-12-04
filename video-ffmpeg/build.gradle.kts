import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
}

/** Reject damaged, incomplete or unpinned bundled player libraries before any Android build. */
abstract class VerifyMpvLibraries : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val libraries: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val checksums: RegularFileProperty

    @TaskAction
    fun verify() {
        val expected =
            checksums.get().asFile.readLines().filter { it.isNotBlank() }.associate { line ->
                val parts = line.split("  ", limit = 2)
                check(parts.size == 2 && parts[0].matches(Regex("[0-9a-f]{64}"))) { "Invalid mpv checksum line" }
                check(parts[1].matches(Regex("[a-z0-9-]+/lib[a-zA-Z0-9_+]+\\.so"))) { "Invalid mpv library name" }
                parts[1] to parts[0]
            }
        val abis = expected.keys.map { it.substringBefore('/') }.toSet()
        check(abis == setOf("arm64-v8a") || abis == setOf("arm64-v8a", "armeabi-v7a")) { "Unsupported mpv ABI set: $abis" }
        val required = abis.flatMap { abi -> bundle(abi).map { "$abi/lib$it.so" } }.toSet()
        check(expected.keys == required) { "Incomplete mpv checksum manifest" }
        val root = libraries.get().asFile
        val files = root.walk().filter { it.extension == "so" }
        val present = files.map { it.relativeTo(root).invariantSeparatorsPath }.toSet()
        check(present == required) {
            "Bundled mpv libraries differ from the manifest: missing ${required - present}, unpinned ${present - required}"
        }
        required.forEach { name ->
            val bytes = root.resolve(name).readBytes()
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            check(hash == expected.getValue(name)) { "Incorrect mpv library checksum: $name" }
        }
    }

    /** arm64-v8a FFmpeg objects carry the historical mpv_ prefix; armeabi-v7a keeps the upstream names. */
    private fun bundle(abi: String): List<String> {
        val prefix = if (abi == "arm64-v8a") "mpv_" else ""
        val ffmpeg = listOf("avcodec", "avdevice", "avfilter", "avformat", "avutil", "swresample", "swscale")
        return listOf("c++_shared", "mpv", "mpvkt_jni") + ffmpeg.map { prefix + it }
    }
}

val verifyMpvLibraries =
    tasks.register<VerifyMpvLibraries>("verifyMpvLibraries") {
        libraries.set(layout.projectDirectory.dir("src/main/jniLibs"))
        checksums.set(layout.projectDirectory.file("mpv-libraries.sha256"))
    }
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(verifyMpvLibraries) }

// Resolved once in the root build script from the checksum manifest and -Ppawchan.videoAbis.
val playerAbis = (rootProject.extra["playerAbis"] as List<*>).map { it as String }

// The player is Kotlin-only now; it follows the same strict compiler policy as the other Android modules.
kotlin {
    compilerOptions {
        allWarningsAsErrors = true
        progressiveMode = true
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

android {
    namespace = "com.solthariel.pawchan.ffmpeg"
    compileSdk = 37
    defaultConfig {
        minSdk = 30
        ndk {
            abiFilters.addAll(playerAbis)
        }
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = true
        warningsAsErrors = true
    }
}

dependencies {
    implementation(libs.okhttp)
    testImplementation(libs.junit4)
}
