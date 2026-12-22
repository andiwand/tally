plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.spotless)
}

spotless {
    kotlin {
        target("src/*/kotlin/**/*.kt")
        ktfmt(libs.versions.ktfmt.get()).kotlinlangStyle()
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktfmt(libs.versions.ktfmt.get()).kotlinlangStyle()
    }
}

// The version comes from the release tag (android-vX.Y.Z, through TALLY_VERSION).
val appVersion =
    providers
        .gradleProperty("tally.version")
        .orElse(providers.environmentVariable("TALLY_VERSION"))
        .filter { it.isNotEmpty() }
        .map { it.removePrefix("android-v").removePrefix("v") }
        .getOrElse("0.1.0")
val appVersionCode =
    appVersion
        .split(".")
        .map { it.toInt() }
        .let { (major, minor, patch) ->
            require(minor < 100 && patch < 100) { "every part of the version must be below 100" }
            major * 10000 + minor * 100 + patch
        }

android {
    namespace = "at.stefl.tally"
    compileSdk = 37

    defaultConfig {
        applicationId = "at.stefl.tally"
        minSdk = 28
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersion
    }

    // The upload key of Google Play, from the environment (android-release.yml). Without it, a
    // release build is unsigned.
    val keystoreFile = providers.environmentVariable("TALLY_KEYSTORE_FILE").orNull
    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = providers.environmentVariable("TALLY_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("TALLY_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("TALLY_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            if (keystoreFile != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // The list of languages for the settings of Android.
    androidResources { generateLocaleConfig = true }

    testOptions { unitTests.isReturnDefaultValues = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        warningsAsErrors = true
        // A newer dependency or Gradle is not a defect of this code.
        disable += "GradleDependency"
        disable += "NewerVersionAvailable"
        disable += "AndroidGradlePluginVersion"
        // A guess: "3 left out" is the same for one.
        disable += "PluralsCandidate"
    }
}

// The lists and the endings of sites that both apps share.
abstract class CopySpec : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val files: ConfigurableFileCollection

    @get:OutputDirectory abstract val folder: DirectoryProperty

    @get:Inject abstract val system: FileSystemOperations

    @TaskAction
    fun copy() {
        system.sync {
            from(files)
            into(folder)
        }
    }
}

val copySpec =
    tasks.register<CopySpec>("copySpec") {
        files.from("../../spec/tables.json", "../../spec/public-suffixes.txt")
    }

androidComponents {
    onVariants { variant ->
        variant.sources.resources?.addGeneratedSourceDirectory(copySpec, CopySpec::folder)
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.androidx.core)

    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    // Reads the codes.
    implementation(libs.zxing.cpp)
    // Draws them again, which zxing-cpp for Android can't.
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    // The one of Android is empty in unit tests.
    testImplementation(libs.json)
}
