import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ciVersionCode = (project.findProperty("ciVersionCode") as String?)?.toIntOrNull() ?: 1
val ciVersionName = (project.findProperty("ciVersionName") as String?) ?: "1.0.$ciVersionCode"

android {
    namespace = "com.internal.nettally"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.internal.nettally"
        minSdk = 24
        targetSdk = 34
        versionCode = ciVersionCode
        versionName = ciVersionName
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("KEYSTORE_FILE").takeIf { !it.isNullOrBlank() } ?: "release.jks"
            val ksFile = File(projectDir, ksPath)
            if (ksFile.exists()) {
                storeFile = ksFile
                storePassword = System.getenv("KEYSTORE_PASSWORD").takeIf { !it.isNullOrBlank() } ?: "nettally123"
                keyAlias = System.getenv("KEY_ALIAS").takeIf { !it.isNullOrBlank() } ?: "nettally"
                keyPassword = System.getenv("KEY_PASSWORD").takeIf { !it.isNullOrBlank() } ?: "nettally123"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val ksPath = System.getenv("KEYSTORE_FILE").takeIf { !it.isNullOrBlank() } ?: "release.jks"
            val ksFile = File(projectDir, ksPath)
            if (ksFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
}
