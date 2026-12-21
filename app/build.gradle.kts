import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Play upload key, kept outside the repo. Path comes from TAPELESS_KEYSTORE or ~/.config/tapeless/keystore.properties.
val keystoreProps = file(System.getenv("TAPELESS_KEYSTORE") ?: "${System.getProperty("user.home")}/.config/tapeless/keystore.properties")
    .takeIf { it.exists() }
    ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }

// A Play bundle signed with the debug key is rejected at upload and can never update the Play build.
if (keystoreProps == null && gradle.startParameter.taskNames.any { "bundle" in it.lowercase() }) {
    throw GradleException("No upload key: put keystore.properties in ~/.config/tapeless or set TAPELESS_KEYSTORE")
}

android {
    namespace = "dev.abhibansal.tapeless"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.abhibansal.tapeless"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.2.0"
    }
    signingConfigs {
        if (keystoreProps != null) create("upload") {
            storeFile = file(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
    // Lets a JVM test draw OverlayView onto a recording Canvas; other android.jar calls return 0 or null there.
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation("com.google.ar:core:1.57.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("com.google.android.material:material:1.14.0")
    testImplementation("junit:junit:4.13.2")
}
