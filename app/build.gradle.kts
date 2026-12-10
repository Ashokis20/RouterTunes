plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.ashok.routertunes"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.ashok.routertunes"
        minSdk = 26
        targetSdk = 35
        versionCode = 40
        versionName = "1.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }
    buildFeatures { compose = true }
    signingConfigs {
        create("release") {
            storeFile = file(providers.gradleProperty("ROUTERTUNES_STORE_FILE").get())
            storePassword = providers.gradleProperty("ROUTERTUNES_STORE_PASSWORD").get()
            keyAlias = providers.gradleProperty("ROUTERTUNES_KEY_ALIAS").get()
            keyPassword = providers.gradleProperty("ROUTERTUNES_KEY_PASSWORD").get()
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isDebuggable = false
            isMinifyEnabled = false
        }
    }

    // Package JNI libraries uncompressed with 16 KB ZIP alignment.
    // Upstream ELF binaries must independently be 16 KB aligned.
    packaging {
        resources {
            // Exclude a duplicate multi-release manifest resource not needed at Android runtime.
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
        jniLibs {
            useLegacyPackaging = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation-core")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Updated native VLC binaries.
    implementation("org.videolan.android:libvlc-all:3.7.7")

    // Current stable AndroidX native graphics-path runtime.
    implementation("androidx.graphics:graphics-path:1.1.0")
    implementation("androidx.media:media:1.7.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
    implementation("commons-net:commons-net:3.11.1")
    implementation("org.nanohttpd:nanohttpd:2.3.1")
}
