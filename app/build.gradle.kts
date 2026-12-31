plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.qoder.climbcar"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.qoder.climbcar"
        minSdk = 21
        targetSdk = 34
        versionCode = 12
        versionName = "12.0.0-rebuild"
        resourceConfigurations += listOf("fa", "en")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Upgrade-in-place debug-signed release: installable without external keys.
            signingConfig = signingConfigs.getByName("debug")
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

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty(
                "ridge.screenshot.dir",
                rootProject.file("docs/rebuild/screenshots").absolutePath
            )
            System.getProperty("ridge.native.lib")?.let { lib ->
                it.systemProperty("ridge.native.lib", lib)
            }
            it.testLogging {
                showStandardStreams = true
            }
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.12.2")
}
