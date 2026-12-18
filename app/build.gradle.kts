// :app — the Android application: the Activity, Compose UI, and (from Milestone 3) Room,
// DataStore and the offline-first balance sync.
//
// AGP 9 compiles Kotlin by itself ("built-in Kotlin"), so there's no kotlin-android plugin here.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose) // the Compose compiler plugin
}

android {
    namespace = "com.clashvoid.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.clashvoid.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-m1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":engine"))

    // The BOM ("bill of materials") picks matching versions for every Compose library below.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
