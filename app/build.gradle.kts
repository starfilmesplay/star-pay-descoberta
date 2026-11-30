plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ao.starfilmes.paydescoberta"
    compileSdk = 34

    defaultConfig {
        applicationId = "ao.starfilmes.starpay"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        val ks = file("starpay.p12")
        getByName("debug") {
            if (ks.exists()) {
                storeFile = ks
                storePassword = System.getenv("SP_KEY_PASS")
                keyAlias = "starpay"
                keyPassword = System.getenv("SP_KEY_PASS")
                storeType = "pkcs12"
            }
        }
        create("release") {
            if (ks.exists()) {
                storeFile = ks
                storePassword = System.getenv("SP_KEY_PASS")
                keyAlias = "starpay"
                keyPassword = System.getenv("SP_KEY_PASS")
                storeType = "pkcs12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
// Sem dependências externas: só Android + Kotlin.
