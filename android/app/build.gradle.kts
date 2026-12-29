plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.carlauncher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.carlauncher"
        minSdk = 21          // head units are often old Android
        targetSdk = 35
        versionCode = 13
        versionName = "0.12"
        // -PnoHome builds a test copy (com.carlauncher.test) that is NOT a home app, to check whether a head unit blocks launchers
        val noHome = project.hasProperty("noHome")
        manifestPlaceholders["homeCategory"] = if (noHome) "android.intent.category.DEFAULT" else "android.intent.category.HOME"
        if (noHome) applicationIdSuffix = ".test"
    }

    buildTypes {
        release {
            isMinifyEnabled = true          // R8: smaller, faster code (Compose runs much faster in release than debug)
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    androidResources { noCompress += "sqlite" }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.google.zxing:core:3.5.3")   // QR codes (encoder only; R8 drops the rest)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
