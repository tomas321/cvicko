plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "sk.cvicko.android"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "sk.cvicko"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // set from the tag by the release workflow (RELEASE.md)
        versionCode = (findProperty("cvicko.versionCode") as String?)?.toInt() ?: 1020001
        versionName = (findProperty("cvicko.versionName") as String?) ?: "1.2.0-rc1"
    }

    // release signing key from environment variables (GitHub secrets)
    val keystore = System.getenv("CVICKO_KEYSTORE")
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("CVICKO_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CVICKO_KEY_ALIAS")
                keyPassword = System.getenv("CVICKO_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystore != null) signingConfig = signingConfigs.getByName("release")
        }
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
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.compose.runtime)
    implementation(libs.compose.ui)
}
