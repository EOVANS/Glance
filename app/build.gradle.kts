plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20"
}

// The default APK uses COUI. -PlegacyUi keeps an Android 8–11 build available.
val legacyUi = providers.gradleProperty("legacyUi").isPresent
android {
    namespace = "dev.standplay"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "dev.standplay.preview"
        minSdk = if (legacyUi) 26 else 31
        targetSdk = 37
        versionCode = 7
        versionName = "1.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug {
            // Keep automated gesture tests and their preferences off the user's install.
            if (providers.gradleProperty("isolatedTest").isPresent) applicationIdSuffix = ".uitest"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Public APKs are signed after R8 by scripts/sign-release.ps1.
            if (providers.gradleProperty("testSigning").isPresent) {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets["main"].kotlin.directories.add(if (legacyUi) "src/legacy/java" else "src/coui/java")
    sourceSets["main"].kotlin.directories.add("../third-party/android-liquid-glass/src")
}
dependencies {
    if (!legacyUi) implementation("io.github.itoseo:coui:17.0.2")
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    constraints {
        implementation("androidx.navigationevent:navigationevent:1.1.1")
        implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")
    }
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
