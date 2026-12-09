plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.shinvonreinhaver.keyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.shinvonreinhaver.keyboard"
        minSdk = 24
        targetSdk = 34
        versionCode = 5
        versionName = "0.5.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    implementation("com.google.mlkit:translate:17.0.3")
    testImplementation("junit:junit:4.13.2")
    // implementasi JVM org.json: android.jar di tes unit hanya berisi stub, padahal SettingsBackup memakai org.json
    testImplementation("org.json:json:20240303")
}
