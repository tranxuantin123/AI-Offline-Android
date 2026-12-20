plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// A05.15 native build; legacy A05.14 remains available without NDK.
val a05Native = (providers.gradleProperty("a05Native").orNull
    ?: providers.gradleProperty("a06Native").orNull) == "true"
val llamaSource = rootProject.file(".deps/llama.cpp").absolutePath

// Which commit and branch this APK comes from, for the in-app update check (A05.18).
fun git(vararg args: String): String = runCatching {
    providers.exec { commandLine("git", *args); isIgnoreExitValue = true }.standardOutput.asText.get().trim()
}.getOrDefault("")
val gitCommit = (providers.environmentVariable("GITHUB_SHA").orNull ?: git("rev-parse", "HEAD")).takeIf { it.matches(Regex("[0-9a-f]{40}")) } ?: ""
val gitTime = git("log", "-1", "--format=%ct", gitCommit.ifEmpty { "HEAD" }).toLongOrNull() ?: 0L
val gitBranch = providers.environmentVariable("GITHUB_REF_NAME").orNull ?: git("rev-parse", "--abbrev-ref", "HEAD")
// CI passes the A05 key explicitly (A05_KEYSTORE = path); locally the default debug keystore is the same key.
val a05Keystore = providers.environmentVariable("A05_KEYSTORE").orNull?.takeIf { file(it).isFile }
val safeBranch = if (gitBranch == "HEAD") "" else gitBranch.filter { it.isLetterOrDigit() || it in "/._-" }
val updateTag = if (safeBranch.isEmpty()) "" else "apk-" + safeBranch.replace('/', '-')

android {
    namespace = "com.example.aioffline"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.aioffline"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "1.3"
        buildConfigField("String", "GIT_COMMIT", "\"$gitCommit\"")
        buildConfigField("long", "GIT_TIME", "${gitTime}L")
        buildConfigField("String", "UPDATE_TAG", "\"\"")
        buildConfigField("String", "GIT_BRANCH", "\"$safeBranch\"")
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

    signingConfigs {
        if (a05Keystore != null) create("a05") {
            storeFile = file(a05Keystore)
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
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
            versionNameSuffix = if (a05Native) "-a05.48" else "-a05.48-lite"
            // Only this build carries the installer permission and FileProvider (src/uiTest/AndroidManifest.xml).
            buildConfigField("String", "UPDATE_TAG", "\"$updateTag\"")
            if (a05Keystore != null) signingConfig = signingConfigs.getByName("a05")
            matchingFallbacks += listOf("debug")
        }
    }

    buildFeatures { compose = true; buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.4" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // Robolectric downloads android-all itself; Maven Central answers GitHub runners with 429, so use Google's mirror (same as .github/ci).
            test.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
            test.systemProperty("robolectric.dependency.repo.id", "google-maven-central")
            // A05.47: a failing test shows its message and stack in the CI log (the reports cannot be fetched from here).
            test.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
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
    implementation("org.jsoup:jsoup:1.21.2")
    // Text in photos, offline (model bundled in the APK; Latin script incl. Vietnamese).
    implementation("com.google.mlkit:text-recognition:16.0.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
    // UI screenshots on the JVM (Robolectric native graphics); test-only, not packaged in the APK.
    testImplementation(platform("androidx.compose:compose-bom:2024.04.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.12.2")
}

