plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

// Release builds are signed in CI only (see .github/workflows/release.yml and
// RELEASING.md). The keystore and its passwords come from environment variables
// backed by GitHub secrets; they are never in the repo. Without them,
// assembleRelease still works and signs with the debug key, for testing only.
val releaseKeystore = providers.environmentVariable("WAIN_KEYSTORE_PATH").orNull

android {
    namespace = "com.wainhattayta.app"
    // Compile against Android 37.1 (a minor SDK release): Compose 1.13+ requires it.
    // Only the APIs we can call change; targetSdk (runtime behaviour) and minSdk stay put.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.wainhattayta.app"
        minSdk = 26          // ML Kit GenAI Prompt API requires API 26+
        targetSdk = 37
        // Set from the git tag by the release workflow (v1.2.3 -> "1.2.3", 1002003).
        versionCode = providers.environmentVariable("WAIN_VERSION_CODE").orNull?.toInt() ?: 1
        versionName = providers.environmentVariable("WAIN_VERSION_NAME").orNull ?: "0.1.0-dev"

        // On-device tests in src/androidTest (run in CI on the emulator).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = providers.environmentVariable("WAIN_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("WAIN_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("WAIN_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Real releases: the release key (CI only). Everywhere else: the debug key, so
            // the R8-shrunk build can still be installed and tested. Such APKs have a
            // different signature, and release.yml refuses to publish anything that
            // isn't signed with the real release certificate.
            signingConfig = signingConfigs.getByName(if (releaseKeystore != null) "release" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Lists the app's languages (from values-*/ folders) for Android 13+'s
    // per-app language setting, so the app can be Arabic on any phone.
    androidResources {
        generateLocaleConfig = true
    }
}

// Room writes a JSON snapshot of every schema version here. Commit these files:
// they're what migrations are validated (and auto-migrations generated) against.
// Room 3 always generates Kotlin, so the old room.generateKotlin KSP arg is gone.
room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose + Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Lifecycle / ViewModel scoped to Navigation 3 entries
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    // Navigation 3
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    // Room 3 (KMP-first, suspend/Flow-only) with the bundled SQLite driver
    implementation(libs.androidx.room3.runtime)
    // App lock: the system's fingerprint / face / screen-lock prompt
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.sqlite.bundled)
    ksp(libs.androidx.room3.compiler)

    // CameraX with the Compose-native viewfinder
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)

    // Images
    implementation(libs.coil.compose)
    implementation(libs.androidx.exifinterface) // reads photo orientation before AI tagging

    // Coroutines / serialization
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)

    // On-device AI: Gemini Nano via ML Kit GenAI Prompt API, with ML Kit labeling as fallback
    implementation(libs.mlkit.genai.prompt)
    implementation(libs.mlkit.image.labeling)

    testImplementation(libs.junit)

    // On-device tests only; nothing here goes into the app.
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // Database migration tests against the exported schemas in app/schemas/.
    androidTestImplementation(libs.androidx.room3.testing)
    // Compose UI tests (layout checks); versions come from the Compose BOM.
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // Adds an empty test activity to the *debug* manifest only; release builds are unaffected.
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
