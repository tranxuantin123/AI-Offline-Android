plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// A05.15 native build; legacy A05.14 remains available without NDK.
val a05Native = (providers.gradleProperty("a05Native").orNull
    ?: providers.gradleProperty("a06Native").orNull) == "true"
val llamaSource = rootProject.file(".deps/llama.cpp").absolutePath

android {
    namespace = "com.example.aioffline"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.aioffline"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "1.3"
        if (a05Native) {
            ndk { abiFilters += "arm64-v8a" }
            externalNativeBuild {
                cmake {
                    arguments += listOf("-DA06_LLAMA_DIR=$llamaSource", "-DANDROID_STL=c++_static", "-DCMAKE_BUILD_TYPE=Release")
                    targets += "axt_qwen"
                }
            }
        }
    }

    if (a05Native) {
        ndkVersion = "28.2.13676358"
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
        sourceSets.getByName("main").assets.srcDir(rootProject.file(".deps/llama-license"))
    }

    // Isolated install for A01 acceptance testing; the normal debug/release IDs stay unchanged.
    buildTypes {
        create("pilot") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".a01test"
            matchingFallbacks += listOf("debug")
        }
        create("memoryTest") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".a02test"
            matchingFallbacks += listOf("debug")
        }
        create("smartTest") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".a03test"
            matchingFallbacks += listOf("debug")
        }
        // Side-by-side A03 Live build; existing A03 memory remains untouched.
        create("liveTest") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".a03live"
            matchingFallbacks += listOf("debug")
        }
        // A05: ChatGPT-style UI, installs beside A01-A03 Live with its own data.
        create("uiTest") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".a05ui"
            versionNameSuffix = if (a05Native) "-a05.17" else "-a05.17-lite"
            matchingFallbacks += listOf("debug")
        }
    }

    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.4" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            if (project.hasProperty("screenshots")) test.systemProperty("screenshot.dir", "${project.rootDir}/build/screenshots")
            else test.exclude("**/ScreenshotTest*")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.04.00"))
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    // Text in photos, offline (model bundled in the APK; Latin script incl. Vietnamese).
    implementation("com.google.mlkit:text-recognition:16.0.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
    // UI screenshots on the JVM (Robolectric native graphics); test-only, not packaged in the APK.
    testImplementation(platform("androidx.compose:compose-bom:2024.04.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.12.2")
}

