plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// two-sec TV: a small companion app for Android TV / Google TV. It reads the TV's own usage log
// (which apps were on screen, and for how long) and shows daily totals. Sideload only for now.
android {
    namespace = "app.twosec.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.twosec.tv"
        // Android 8.0. Sony Bravia Android TVs from 2018 on run Android 8 or later.
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        // Same fixed sideload key as the phone app, so new TV builds install over old ones.
        create("sideload") {
            storeFile = rootProject.file("app/sideload.keystore")
            storePassword = "twosec-sideload"
            keyAlias = "twosec"
            keyPassword = "twosec-sideload"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("sideload")
        }
        release {
            signingConfig = signingConfigs.getByName("sideload")
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
