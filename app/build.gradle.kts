plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python")
}

val ciRun = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.imshad.pyrun"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.imshad.pyrun"
        minSdk = 24
        targetSdk = 35
        versionCode = ciRun
        versionName = "1.0.$ciRun"
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        create("dev") {
            // Public sideload key so every build installs over the previous one.
            storeFile = file("pyrun-dev.keystore")
            storePassword = "pyrundev"
            keyAlias = "pyrun"
            keyPassword = "pyrundev"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("dev")
        }
        debug {
            signingConfig = signingConfigs.getByName("dev")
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
        viewBinding = true
        buildConfig = true
    }
    packaging {
        resources.excludes += listOf("META-INF/*.kotlin_module", "META-INF/DEPENDENCIES")
    }
    androidResources {
        noCompress += listOf("whl")
    }
}

chaquopy {
    defaultConfig {
        version = "3.13"
        System.getenv("PYRUN_BUILD_PYTHON")?.let { buildPython(it) }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("io.github.Rosemoe.sora-editor:editor:0.23.7")
    implementation("io.github.Rosemoe.sora-editor:language-textmate:0.23.7")
}
