plugins {
    id("com.android.application")
}

android {
    namespace = "dev.ntweaks.overlay.test"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "dev.ntweaks.overlay.test"
        minSdk = 36
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs["debug"]
        }
    }
}

// Resource-only APK: AGP 9's built-in Kotlin would otherwise pack the stdlib into a dex.
configurations.matching { it.name.endsWith("RuntimeClasspath") }.configureEach { exclude(group = "org.jetbrains.kotlin") }
