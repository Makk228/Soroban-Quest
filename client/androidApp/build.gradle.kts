plugins {
    id("com.android.application")
    kotlin("plugin.compose")
}

android {
    namespace = "com.sorobanquest.android"
    buildToolsVersion = "37.0.0"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "com.sorobanquest.android"
        minSdk = 26
        // Keep local HTTP development available without an Android 17 LAN permission prompt.
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
    packaging.resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
}

dependencies {
    implementation(project(":mobile"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
}
