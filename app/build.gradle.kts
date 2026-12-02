import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Play upload key. Kept out of git: put it in keystore.properties (see keystore.properties.example)
// or pass it as environment variables (the Play bundle workflow does this from repo secrets).
val uploadProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun uploadSetting(key: String, env: String): String? =
    uploadProps.getProperty(key)?.takeIf { it.isNotBlank() } ?: System.getenv(env)?.takeIf { it.isNotBlank() }
val uploadStoreFile = uploadSetting("storeFile", "TWOSEC_UPLOAD_STORE_FILE")

android {
    namespace = "app.twosec"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.twosec"
        minSdk = 26
        // Google Play requires new apps and updates to target Android 16 (API 36) from 31 Aug 2026.
        targetSdk = 36
        versionCode = 4
        versionName = "0.4.0"
    }

    signingConfigs {
        // A fixed key checked into the repo, so every sideload build (local or GitHub Actions)
        // has the same signature and a new APK installs over the old one. Never used for Play.
        create("sideload") {
            storeFile = file("sideload.keystore")
            storePassword = "twosec-sideload"
            keyAlias = "twosec"
            keyPassword = "twosec-sideload"
        }
        // Private upload key for Google Play. Play re-signs the app with its own app signing key.
        if (uploadStoreFile != null) {
            create("upload") {
                storeFile = rootProject.file(uploadStoreFile)
                storePassword = uploadSetting("storePassword", "TWOSEC_UPLOAD_STORE_PASSWORD")
                keyAlias = uploadSetting("keyAlias", "TWOSEC_UPLOAD_KEY_ALIAS")
                keyPassword = uploadSetting("keyPassword", "TWOSEC_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    // Two builds of the same app:
    //  - github: sideloaded APK from GitHub Releases, updates itself from there.
    //  - play:   App Bundle for Google Play. No self-update code, no network or install permissions.
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            signingConfig = signingConfigs.getByName("sideload")
        }
        create("play") {
            dimension = "store"
            // Unsigned when no upload key is configured; Play Console won't accept that.
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("sideload")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    // Background update checks; only the GitHub build updates itself.
    "githubImplementation"("androidx.work:work-runtime-ktx:2.10.0")
}
