plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.bigknoxy.dumbkaiju.watchface"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.bigknoxy.dumbkaiju.watchface"
        minSdk = 34
        targetSdk = 35
        versionCode = project.findProperty("DUMBKAIJU_VERSION_CODE")?.toString()?.toInt() ?: 1
        versionName = project.findProperty("DUMBKAIJU_VERSION_NAME")?.toString() ?: "1.0.0"
    }

    signingConfigs {
        getByName("debug") {
            val ksPath = System.getenv("DUMBKAIJU_KEYSTORE_PATH")
                ?.takeIf { it.isNotBlank() }
                ?: "${System.getProperty("user.home")}/.android/debug.keystore"
            val ksFile = file(ksPath)
            if (ksFile.exists()) {
                storeFile = ksFile
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}
