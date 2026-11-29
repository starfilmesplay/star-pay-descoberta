plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ao.starfilmes.paydescoberta"
    compileSdk = 34

    defaultConfig {
        applicationId = "ao.starfilmes.paydescoberta"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1-descoberta"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
// Sem dependências externas: só Android + Kotlin.
