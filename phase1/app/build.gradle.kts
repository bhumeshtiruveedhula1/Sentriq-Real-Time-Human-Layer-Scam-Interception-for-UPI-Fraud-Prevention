// app/build.gradle.kts — Phase 1
//
// Key decisions documented inline:
//  - minSdk 26 (Android 8.0): Covers 95%+ of active UPI users in India
//  - Compose BOM 2024.05: Latest stable, avoids version conflict hell
//  - Vosk 0.3.75: Latest stable (matches reference repo)
//  - JNA 5.18.1: Matches Vosk native binding requirement
//  - NO internet permission (enforced at manifest level)
//  - NO Hilt yet: ViewModel + remember{} is sufficient for Stage 1-5

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.upiscamshield.phase1"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.upiscamshield.phase1"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        // Required for Vosk JNI: include only relevant ABIs
        // armeabi-v7a: older 32-bit ARM (still relevant in India)
        // arm64-v8a: modern 64-bit ARM (most devices today)
        // Skip x86/x86_64 for phase 1 (emulator only, adds APK size)
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false // Phase 1: keep readable for debugging
        }
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        // Must match Kotlin version. 1.9.23 → composeCompilerExtension 1.5.13
        kotlinCompilerExtensionVersion = "1.5.13"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    // Critical for Vosk: native .so files must not be compressed
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // ─── AndroidX Core ───────────────────────────────────────────────────────
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.0")

    // ─── Compose BOM (manages all compose version alignment) ─────────────────
    val composeBom = platform("androidx.compose:compose-bom:2024.05.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Debug tools
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // ─── Vosk ASR ─────────────────────────────────────────────────────────────
    // Source: repos/asr_vosk/app/build.gradle — exact same versions
    // JNA provides the JNI bridge to Vosk native library
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    implementation("com.alphacephei:vosk-android:0.3.75@aar")

    // ─── Coroutines ───────────────────────────────────────────────────────────
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // ─── Testing (minimal) ────────────────────────────────────────────────────
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
}
