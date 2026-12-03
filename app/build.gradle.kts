import java.security.KeyStore

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// One version for the app: version.txt at the repository root, which release-please bumps
val revlogVersion: String =
    providers
        .fileContents(rootProject.layout.projectDirectory.file("version.txt"))
        .asText
        .get()
        .trim()
val revlogVersionCode: Int =
    Regex("""(\d+)\.(\d+)\.(\d+)""")
        .matchEntire(revlogVersion)
        .let { requireNotNull(it) { "version.txt holds no major.minor.patch version: $revlogVersion" } }
        .destructured
        .let { (major, minor, patch) ->
            val (ma, mi, pa) = listOf(major, minor, patch).map(String::toInt)
            // Two digits each for minor and patch, and the code stays within Android's limit
            require(mi < 100 && pa < 100 && ma <= 2099) { "version $revlogVersion does not fit the versionCode" }
            (ma * 10_000 + mi * 100 + pa).also { require(it > 0) { "version $revlogVersion gives versionCode 0" } }
        }

// Release key: named by four Gradle properties kept outside the repository (~/.gradle/gradle.properties
// or ORG_GRADLE_PROJECT_<name> environment variables). With none set the release build signs with the
// debug key; with only some set, or a key that does not open, it fails before it signs
// (checkReleaseKey). Debug builds and tests never check it.
val releaseKeyProperties =
    listOf("revlog.keystore", "revlog.keystore.password", "revlog.key.alias", "revlog.key.password")
        .associateWith { providers.gradleProperty(it).orNull?.takeIf(String::isNotEmpty) }
val releaseKeySet = releaseKeyProperties.values.all { it != null }

android {
    namespace = "de.revlog.app"
    // Keep compileSdk and buildToolsVersion in sync with nix/android.nix
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "de.revlog.app"
        minSdk = 33
        targetSdk = 37
        versionCode = revlogVersionCode
        versionName = revlogVersion
    }

    signingConfigs {
        if (releaseKeySet) {
            create("release") {
                storeFile = file(releaseKeyProperties.getValue("revlog.keystore")!!)
                storePassword = releaseKeyProperties.getValue("revlog.keystore.password")
                keyAlias = releaseKeyProperties.getValue("revlog.key.alias")
                keyPassword = releaseKeyProperties.getValue("revlog.key.password")
            }
        }
    }

    buildTypes {
        release {
            // Not minified for now
            signingConfig = signingConfigs.getByName(if (releaseKeySet) "release" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // BuildConfig.DEBUG keeps the automatic ride simulation out of release builds
        buildConfig = true
    }

    lint {
        warningsAsErrors = true
        // Version checks depend on the day the build runs, not on the code
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

// Fails a release build whose key is set only in part or does not open, before AGP's own checks, whose
// messages would name the keystore's path and the alias
val checkReleaseKey by tasks.registering {
    val anySet = releaseKeyProperties.values.any { it != null }
    val missing = releaseKeyProperties.filterValues { it == null }.keys.joinToString()
    val keystore = releaseKeyProperties.getValue("revlog.keystore")?.let(::file)
    val storePassword = releaseKeyProperties.getValue("revlog.keystore.password")
    val alias = releaseKeyProperties.getValue("revlog.key.alias")
    val keyPassword = releaseKeyProperties.getValue("revlog.key.password")
    doLast {
        if (!anySet) return@doLast
        if (missing.isNotEmpty()) {
            throw GradleException("Release key: set all four properties or none; missing: $missing")
        }
        if (!keystore!!.isFile) throw GradleException("Release key: revlog.keystore names no file")
        val store =
            runCatching { KeyStore.getInstance(keystore, storePassword!!.toCharArray()) }.getOrNull()
                ?: throw GradleException("Release key: the keystore does not open with revlog.keystore.password")
        runCatching { store.getKey(alias, keyPassword!!.toCharArray()) }.getOrNull()
            ?: throw GradleException(
                "Release key: revlog.key.alias with revlog.key.password names no key in the keystore",
            )
    }
}

tasks
    .matching { it.name == "preReleaseBuild" || it.name == "validateSigningRelease" }
    .configureEach { dependsOn(checkReleaseKey) }

// Says which key signs the release APK, never its path or alias
val releaseKeyName = if (releaseKeySet) "release key" else "debug key"

tasks
    .matching { it.name == "packageRelease" }
    .configureEach {
        val line = "Release APK signed with the $releaseKeyName"
        doFirst { logger.lifecycle(line) }
    }

// What's new: WHATS-NEW.md at the repository root goes into the APK as the asset `whats-new.md`, generated at
// build time (no copy in the repository); the app shows its notes after an update and in Settings, About
abstract class WhatsNewAsset : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val notes: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun copy() {
        val dir = outputDirectory.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        notes.get().asFile.copyTo(dir.resolve("whats-new.md"))
    }
}

val whatsNewFile: RegularFile = rootProject.layout.projectDirectory.file("WHATS-NEW.md")
val whatsNewAsset = tasks.register<WhatsNewAsset>("whatsNewAsset") { notes.set(whatsNewFile) }

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(whatsNewAsset, WhatsNewAsset::outputDirectory)
    }
}

// The build's check of WHATS-NEW.md (WhatsNewTest): its rules, and a section for the app's version
tasks.withType<Test>().configureEach {
    inputs.file(whatsNewFile).withPathSensitivity(PathSensitivity.NONE)
    systemProperty("revlog.whatsNew", whatsNewFile.asFile.absolutePath)
    systemProperty("revlog.version", revlogVersion)
}

room {
    // Exported schemas are checked in; every change ships a migration
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)

    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
}
