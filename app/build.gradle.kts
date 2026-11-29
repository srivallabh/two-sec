plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.twosec"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.twosec"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.3.0"
    }

    // A fixed key checked into the repo, so every build (local or GitHub Actions) has the same
    // signature and a new APK installs over the old one. Fine for sideloading only; use a
    // private key if this ever goes to the Play Store.
    signingConfigs {
        create("sideload") {
            storeFile = file("sideload.keystore")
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
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("sideload")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
}
