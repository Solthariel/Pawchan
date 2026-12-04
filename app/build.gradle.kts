import com.android.build.api.artifact.SingleArtifact
import groovy.json.JsonSlurper
import java.net.URI
import java.util.ArrayDeque
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

/**
 * Fails the build when the APK lacks the video player's native libraries (otherwise video silently breaks).
 * `libraries` are the pinned ones of the packaged ABIs, as `abi/libname.so` rows of the checksum manifest.
 */
abstract class VerifyApkNativeLibraries : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apkDirectory: DirectoryProperty

    @get:Input
    abstract val libraries: org.gradle.api.provider.ListProperty<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val apks =
            apkDirectory
                .get()
                .asFile
                .walk()
                .filter { it.isFile && it.extension == "apk" }
                .toList()
        check(apks.isNotEmpty()) { "No APK found in ${apkDirectory.get().asFile}" }
        val required = libraries.get().map { "lib/$it" }
        val abis = libraries.get().map { it.substringBefore('/') }.toSet()
        // Leftovers of another player bundle or of the other FFmpeg naming scheme are an error.
        val ffmpeg = listOf("avutil", "swresample", "swscale", "avcodec", "avformat", "avfilter", "avdevice")
        val names = listOf("player", "pawplayback", "dav1d") + ffmpeg + ffmpeg.map { "mpv_$it" }
        val obsolete = abis.flatMap { abi -> names.map { "lib/$abi/lib$it.so" } } - required.toSet()
        apks.forEach { apk ->
            val entries =
                ZipFile(apk).use { zip ->
                    zip
                        .entries()
                        .asSequence()
                        .map { it.name }
                        .toSet()
                }
            val natives = entries.filter { it.startsWith("lib/") && it.endsWith(".so") }
            val packaged = natives.map { it.split('/')[1] }.toSet()
            check(packaged == abis) { "${apk.name} packages native ABIs $packaged instead of $abis" }
            val unexpected = obsolete.filter(entries::contains)
            check(unexpected.isEmpty()) { "${apk.name} contains obsolete player libraries: $unexpected" }
            val missing = required.filterNot(entries::contains)
            check(missing.isEmpty()) { "${apk.name} is missing native libraries: $missing" }
        }
        report.get().asFile.writeText(apks.joinToString("\n") { it.name })
    }
}

/** Refuses device installation unless both merged manifests target only the isolated debug package. */
abstract class VerifyDebugPackageIsolation : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val testManifest: RegularFileProperty

    @TaskAction
    fun verify() {
        val app = readManifest(appManifest.get().asFile)
        val test = readManifest(testManifest.get().asFile)
        val debugPackage = "com.solthariel.pawchan.debug"
        val androidNamespace = "http://schemas.android.com/apk/res/android"
        check(app.documentElement.getAttribute("package") == debugPackage) { "Unsafe debug application package" }
        check(test.documentElement.getAttribute("package") == "$debugPackage.test") { "Unsafe test package" }
        val runners = test.getElementsByTagName("instrumentation")
        check(runners.length == 1) { "Expected exactly one instrumentation runner" }
        val runner = runners.item(0) as org.w3c.dom.Element
        check(runner.getAttributeNS(androidNamespace, "targetPackage") == debugPackage) {
            "Unsafe instrumentation target"
        }
        val providers = app.getElementsByTagName("provider")
        val authorities =
            (0 until providers.length).map { index ->
                (providers.item(index) as org.w3c.dom.Element).getAttributeNS(androidNamespace, "authorities")
            }
        check("$debugPackage.media" in authorities && "$debugPackage.androidx-startup" in authorities) {
            "Debug providers must use isolated authorities"
        }
        val releaseAuthorities = setOf("com.solthariel.pawchan.media", "com.solthariel.pawchan.androidx-startup")
        check(authorities.none(releaseAuthorities::contains)) {
            "Debug providers collide with the release application"
        }
        logger.lifecycle("DEBUG PACKAGE ISOLATION: PASS ($debugPackage; $debugPackage.test)")
    }

    private fun readManifest(file: java.io.File): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        return factory.newDocumentBuilder().parse(file)
    }
}

/** Bundles history from the existing publication sources, without maintaining a second copy by hand. */
abstract class PrepareChangelogHistory : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val metadataFile: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val notesDirectory: DirectoryProperty

    @get:Input
    abstract val installedCode: Property<Int>

    @get:OutputDirectory
    abstract val assetsDirectory: DirectoryProperty

    @TaskAction
    fun prepare() {
        val metadata = JsonSlurper().parse(metadataFile.get().asFile) as Map<*, *>
        val versions = metadata["versions"] as? List<*> ?: error("Missing release history")
        val codes =
            versions.map { raw ->
                val version = raw as? Map<*, *> ?: error("Invalid release history entry")
                (version["code"] as? Number)?.toInt() ?: error("Missing release code")
            }
        check(codes.all { it > 0 } && codes.distinct().size == codes.size) { "Invalid release codes" }
        check(installedCode.get() in codes) { "Installed release is missing from history" }
        val notes =
            codes.filter { it <= installedCode.get() }.associateWith { code ->
                notesDirectory.get().file("$code.txt").asFile.readText().also {
                    check(it.isNotBlank()) { "Empty release notes: $code" }
                }
            }
        val output = assetsDirectory.get().asFile
        check(!output.exists() || output.deleteRecursively()) { "Cannot clear generated changelog assets" }
        val history = output.resolve("changelog-history").apply { mkdirs() }
        metadataFile.get().asFile.copyTo(history.resolve("versions.json"))
        val notesOutput = history.resolve("changelogs/ru").apply { mkdirs() }
        notes.forEach { (code, text) -> notesOutput.resolve("$code.txt").writeText(text) }
    }
}

val releaseKeystorePath = providers.environmentVariable("PAWCHAN_KEYSTORE").orNull
val releaseKeyAlias = providers.environmentVariable("PAWCHAN_KEY_ALIAS").orNull
val releaseStorePassword = providers.environmentVariable("PAWCHAN_STORE_PASSWORD").orNull
val releaseKeyPassword = providers.environmentVariable("PAWCHAN_KEY_PASSWORD").orNull
val appVersionCode = rootProject.extra["appVersionCode"] as Int
val appVersionName = rootProject.extra["appVersionName"] as String
val playerAbis = (rootProject.extra["playerAbis"] as List<*>).map { it as String }
val playerLibraries = (rootProject.extra["playerLibraries"] as List<*>).map { it as String }
val updateManifestUrl =
    providers
        .gradleProperty("pawchan.updateManifestUrl")
        .orElse(providers.environmentVariable("PAWCHAN_UPDATE_MANIFEST_URL"))
        .orElse("https://raw.githubusercontent.com/Solthariel/Pawchan/master/update/feed/data-v1.json")
        .get()
        .also { raw ->
            val uri = URI(raw)
            require(
                uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null &&
                    uri.port in -1..65535 && uri.port != 0 && raw.all { it.code in 33..126 },
            ) {
                "Expected an absolute HTTPS update URL with a host"
            }
        }
val hasReleaseSigning =
    listOf(
        releaseKeystorePath,
        releaseKeyAlias,
        releaseStorePassword,
        releaseKeyPassword,
    ).all { !it.isNullOrBlank() }

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
        progressiveMode = true
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

android {
    namespace = "com.solthariel.pawchan"
    compileSdk = 37

    defaultConfig {
        val componentVersions =
            listOf(
                "Gradle ${gradle.gradleVersion}",
                "Android Gradle Plugin ${libs.versions.agp.get()}",
                "Kotlin ${libs.versions.kotlin.get()}",
                "Compose BOM ${libs.versions.compose.bom.get()}",
                "mpv-android 2026-09-17",
                "OkHttp ${libs.versions.okhttp.get()}",
                "Coil ${libs.versions.coil.get()}",
                "Google Play Services Cronet ${libs.versions.play.services.cronet.get()}",
                "Cronet API ${libs.versions.cronet.api.get()}",
            ).joinToString("\\n")
        buildConfigField("String", "COMPONENT_VERSIONS", "\"$componentVersions\"")
        applicationId = "com.solthariel.pawchan"
        minSdk = 30
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "UPDATE_MANIFEST_URL", "\"$updateManifestUrl\"")
    }

    // The in-app picker must work without a network, even if Android installs this app from an AAB.
    bundle {
        language {
            enableSplit = false
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(requireNotNull(releaseKeystorePath))
                keyAlias = releaseKeyAlias
                storePassword = releaseStorePassword
                keyPassword = releaseKeyPassword
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Public release uses the canonical applicationId from defaultConfig.
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            // Use the real release key when supplied by CI. For local
            // performance testing, fall back to the standard debug key so
            // `assembleRelease` immediately produces an installable APK.
            signingConfig =
                signingConfigs.findByName("release")
                    ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        warningsAsErrors = true
        checkReleaseBuilds = true
        disable +=
            setOf(
                "AndroidGradlePluginVersion",
                "GradleDependency",
                "NewerVersionAvailable",
            )
    }

    packaging {
        jniLibs {
            // Native libraries are owned by :video-ffmpeg. Every ABI it does not package is dropped here,
            // so transitive AAR libraries cannot leave a partial ABI in the APK.
            val droppedAbis = setOf("armeabi", "armeabi-v7a", "arm64-v8a", "x86", "x86_64", "riscv64") - playerAbis.toSet()
            excludes += droppedAbis.map { "**/$it/**" }
            keepDebugSymbols +=
                setOf(
                    "**/libandroidx.graphics.path.so",
                    "**/libdatastore_shared_counter.so",
                )
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

val prepareChangelogHistory =
    tasks.register<PrepareChangelogHistory>("prepareChangelogHistory") {
        metadataFile.set(rootProject.layout.projectDirectory.file("update/publishing/versions.json"))
        notesDirectory.set(rootProject.layout.projectDirectory.dir("update/publishing/changelogs/ru"))
        installedCode.set(appVersionCode)
        assetsDirectory.set(layout.buildDirectory.dir("generated/changelogAssets"))
    }

// README screenshots (scripts/readme-shots.ps1): release speed under its own package, so its data can be wiped
// without touching the installed app. Exists only when the script passes -Ppawchan.showcase=true.
if (providers.gradleProperty("pawchan.showcase").isPresent) {
    // Filming is an opt-in driver, not an ordinary device-smoke test.
    android.sourceSets.named("androidTest") {
        kotlin.directories.add("src/readmeShots/kotlin")
    }
    android.buildTypes.create("showcase") {
        initWith(android.buildTypes.getByName("release"))
        applicationIdSuffix = ".showcase"
        versionNameSuffix = "-showcase"
        signingConfig = android.signingConfigs.getByName("debug")
        matchingFallbacks += "release"
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(prepareChangelogHistory) { it.assetsDirectory }
        if (variant.buildType == "debug") {
            val test = checkNotNull(variant.androidTest) { "Debug instrumentation must be available" }
            val isolation =
                tasks.register<VerifyDebugPackageIsolation>("verifyDebugPackageIsolation") {
                    appManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                    testManifest.set(test.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                }
            tasks
                .matching {
                    it.name in setOf("connectedDebugAndroidTest", "installDebug", "installDebugAndroidTest")
                }.configureEach { dependsOn(isolation) }
        }
        val name = variant.name.replaceFirstChar(Char::uppercaseChar)
        val verify =
            tasks.register<VerifyApkNativeLibraries>("verify${name}ApkNativeLibraries") {
                apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
                libraries.set(playerLibraries)
                report.set(layout.buildDirectory.file("apkNativeLibraries/${variant.name}.txt"))
            }
        tasks.matching { it.name == "assemble$name" }.configureEach { dependsOn(verify) }
    }
}

/** Generates a single offline help asset from the versioned source document. */
abstract class PrepareAutohideHelp : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val document: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun prepare() {
        val directory = outputDirectory.get().asFile
        directory.mkdirs()
        document.get().asFile.copyTo(directory.resolve("AUTOHIDE.md"), overwrite = true)
    }
}

val autohideHelpAssets =
    tasks.register<PrepareAutohideHelp>("prepareAutohideHelp") {
        document.set(rootProject.layout.projectDirectory.file("docs/AUTOHIDE.md"))
        outputDirectory.set(layout.buildDirectory.dir("generated/autohideHelp"))
    }
androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(autohideHelpAssets) { it.outputDirectory }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":data:maintenance"))
    implementation(project(":feature:composer"))
    implementation(project(":feature:thread"))
    implementation(project(":feature:applock"))
    implementation(project(":core:media"))
    implementation(project(":core:ui"))
    implementation(project(":domain"))
    implementation(project(":data:drafts"))
    implementation(libs.androidx.exifinterface)
    implementation(project(":data:network"))
    implementation(project(":data:database"))
    implementation(project(":data:preferences"))
    implementation(project(":update"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.gif)
    implementation(project(":video-ffmpeg"))
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    implementation(libs.play.services.cronet) {
        exclude(group = "org.chromium.net", module = "cronet-api")
    }
    implementation(libs.cronet.api)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.material.color.utilities)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit4)
    testImplementation(libs.mockito.core)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.datastore.preferences)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}

/** Captures the resolved release graph, including transitives, without guessing versions from declarations. */
abstract class ExportReleaseDependencies : DefaultTask() {
    @get:Input
    abstract val coordinates: org.gradle.api.provider.ListProperty<String>

    @get:OutputFile
    abstract val inventory: RegularFileProperty

    @TaskAction
    fun export() {
        val output = inventory.get().asFile
        output.parentFile.mkdirs()
        output.writeText(
            coordinates
                .get()
                .distinct()
                .sorted()
                .joinToString("\n", postfix = "\n"),
        )
    }
}

fun releaseCoordinates(root: org.gradle.api.artifacts.result.ResolvedComponentResult): List<String> {
    val pending = ArrayDeque<org.gradle.api.artifacts.result.ResolvedComponentResult>()
    val visited = mutableSetOf<org.gradle.api.artifacts.component.ComponentIdentifier>()
    val result = mutableListOf<String>()
    pending.add(root)
    while (pending.isNotEmpty()) {
        val component = pending.removeFirst()
        if (!visited.add(component.id)) continue
        val id = component.id
        if (id is org.gradle.api.artifacts.component.ModuleComponentIdentifier) result.add("${id.group}:${id.module}:${id.version}")
        component.dependencies.forEach { dependency ->
            check(dependency is org.gradle.api.artifacts.result.ResolvedDependencyResult) { "Unresolved release dependency: $dependency" }
            pending.add(dependency.selected)
        }
    }
    return result
}

tasks.register<ExportReleaseDependencies>("exportReleaseDependencies") {
    coordinates.set(
        configurations
            .named("releaseRuntimeClasspath")
            .flatMap {
                it.incoming.resolutionResult.rootComponent
            }.map(::releaseCoordinates),
    )
    inventory.set(layout.buildDirectory.file("reports/licenses/release-coordinates.txt"))
}
