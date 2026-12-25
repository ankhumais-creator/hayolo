import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Kunci rilis dipakai bersama Kakas dan tidak pernah masuk repo ini.
val berkasKunci = listOf("keystore.properties", "../kodok/android/keystore.properties")
    .map { rootProject.file(it) }.firstOrNull { it.exists() }
val kunci = Properties().apply { berkasKunci?.inputStream()?.use(::load) }

android {
    namespace = "com.kodokapp.hayolo"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.kodokapp.hayolo"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        // Satu APK untuk semua HP: penjual cukup buka satu tautan.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (berkasKunci != null) create("rilis") {
            storeFile = berkasKunci.parentFile.resolve(kunci.getProperty("storeFile"))
            storePassword = kunci.getProperty("storePassword")
            keyAlias = kunci.getProperty("keyAlias")
            keyPassword = kunci.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            // Emulator di PC memakai x86_64.
            ndk { abiFilters += "x86_64" }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("rilis")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
            )
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // ADB nirkabel, versi yang sudah terbukti di Kakas.
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.81")
    implementation("org.bouncycastle:bcprov-jdk15to18:1.81")

    testImplementation("junit:junit:4.13.2")
}
