import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    // These two native libraries come already stripped; don't try again (removes the
    // "Unable to strip the following libraries…" message).
    packaging {
        jniLibs {
            keepDebugSymbols += setOf("**/libmaplibre.so", "**/libandroidx.graphics.path.so")
        }
    }
    namespace = "com.nisredvoznje.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nisredvoznje.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 93
        versionName = "3.0.0"
    }

    // One permanent signing key for every build (your PC, GitHub, any computer),
    // so new versions always install as updates and pinned lines / settings are kept.
    // Keep app/release.keystore + app/keystore.properties safe: losing them means
    // the next version can't update the installed app.
    val keystoreProps = Properties().apply {
        val f = file("keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    signingConfigs {
        create("release") {
            storeFile = file(keystoreProps.getProperty("storeFile", "release.keystore"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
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
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.00")
    implementation(composeBom)

    // Material 3 Expressive APIs (MaterialExpressiveTheme, MotionScheme, LoadingIndicator)
    implementation("androidx.compose.material3:material3:1.4.0-alpha14")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.navigation:navigation-compose:2.9.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.19.1")

    // Weekly background check for timetable changes
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    // Drag and drop to reorder pinned lines
    implementation("sh.calvin.reorderable:reorderable:2.4.3")

    // Home screen widget (Jetpack Glance, Material 3 colors)
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    // Vector map (MapLibre) with free OpenFreeMap tiles — no API key needed
    implementation("org.maplibre.gl:android-sdk:13.6.1")
}
