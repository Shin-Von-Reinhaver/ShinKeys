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
        versionCode = 10
        versionName = "0.6.4"
    }

    // Keystore debug tetap (bukan rahasia): tanda tangan stabil agar tiap APK debug dari CI bisa memperbarui yang terpasang.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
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

    testOptions {
        unitTests {
            // Robolectric memerlukan sumber daya aplikasi untuk menjalankan tes alur pengaturan yang memakai Context asli
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation("com.google.mlkit:translate:17.0.3")
    testImplementation("junit:junit:4.13.2")
    // implementasi JVM org.json: android.jar di tes unit hanya berisi stub, padahal SettingsBackup memakai org.json
    testImplementation("org.json:json:20240303")
    // Menguji alur nyata SharedPreferences -> pemantau (realtime) dan cache latar dengan Context Android sungguhan
    testImplementation("org.robolectric:robolectric:4.14.1")
}
