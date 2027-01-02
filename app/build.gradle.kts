plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.bigknoxy.dumbkaiju"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.bigknoxy.dumbkaiju"
        minSdk = 28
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
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.mwiede.jsch)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
