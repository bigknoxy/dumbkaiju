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

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}
