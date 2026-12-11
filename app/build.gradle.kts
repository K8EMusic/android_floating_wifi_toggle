plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.floatingwifi"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.floatingwifi"
        minSdk = 26
        // IMPORTANT: must stay at 28. Android 10+ only lets apps that target
        // API 28 or lower turn Wi-Fi on/off directly (WifiManager.setWifiEnabled).
        // This means the app can't go on the Play Store, which is fine for sideloading.
        targetSdk = 28
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Sign with the debug key so the release APK installs without extra setup.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        // The old targetSdk is deliberate (see above).
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }
}
