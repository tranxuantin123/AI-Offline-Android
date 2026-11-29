plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.aioffline"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.aioffline"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "1.3"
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
    }

    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.4" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.04.00"))
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    testImplementation("junit:junit:4.13.2")
}
