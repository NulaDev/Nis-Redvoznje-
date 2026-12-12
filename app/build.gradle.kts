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
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nisredvoznje.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 365
        versionName = "4.28.0"
        // Walk alerts may adapt to where you are (needs location "all the time"); off in the Play version
        buildConfigField("boolean", "BACKGROUND_LOCATION", "true")
        // Updates itself from GitHub; off in the Play version (Google Play updates it)
        buildConfigField("boolean", "SELF_UPDATE", "true")
        // "Share link" + "QR code" in Help and about (they point to the GitHub download); off in the Play version
        buildConfigField("boolean", "SHARE_APP", "true")
        // Premium extras (app icons…): free in the GitHub and Beta apps; bought with Google Play Billing in the Play app
        buildConfigField("boolean", "PREMIUM_FREE", "true")
    }

    // One permanent signing key for every build (your PC, GitHub, any computer),
    // so new versions always install as updates and pinned lines / settings are kept.
    // The key is NOT in the repository. Locally: app/release.keystore + app/keystore.properties
    // (git-ignored). On GitHub: restored from repository secrets.
    // Keep a backup: losing the key means the next version can't update the installed app.
    // Without the key, release builds are unsigned and debug builds use the normal debug key.
    val keystoreProps = Properties().apply {
        val f = file("keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    val hasKey = !keystoreProps.isEmpty
    signingConfigs {
        if (hasKey) create("release") {
            storeFile = file(keystoreProps.getProperty("storeFile", "release.keystore"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasKey) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            if (hasKey) signingConfig = signingConfigs.getByName("release")
        }
    }

    // Smaller downloads: one APK per processor type instead of one with the map engine four times.
    // arm64-v8a = every phone the app supports (old 32-bit phones are no longer built).
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a")
            isUniversalApk = false
        }
    }

    // pub = for everyone; master = the owner's test app (installs next to it, can approve releases).
    flavorDimensions += "channel"
    productFlavors {
        create("pub") { dimension = "channel" }
        // play = the Google Play version: the pub app (same id) without background location (src/play).
        // Built as an .aab for uploading to Play (build-apk.yml).
        create("play") {
            dimension = "channel"
            buildConfigField("boolean", "BACKGROUND_LOCATION", "false")
            buildConfigField("boolean", "SELF_UPDATE", "false")
            buildConfigField("boolean", "SHARE_APP", "false")
            buildConfigField("boolean", "PREMIUM_FREE", "false")
        }
        create("master") {
            dimension = "channel"
            applicationIdSuffix = ".master"
        }
        // preview = Master code from a preview/* branch, installed as its own app ("Master Preview") to try
        // a change before it goes to main. Only built with -Ppreview (see build-apk.yml).
        create("preview") {
            dimension = "channel"
            applicationIdSuffix = ".preview"
        }
    }
    sourceSets {
        // The Play version uses the public app's own code (no Beta tools)
        getByName("play") { java.srcDir("src/pub/java") }
        getByName("preview") {
            java.srcDir("src/master/java")
            res.srcDir("src/master/res")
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
        buildConfig = true
    }
}

// The preview app is built only when asked for (preview/* branches), so normal builds stay as fast as before
androidComponents {
    beforeVariants { v ->
        if (v.productFlavors.any { it.second == "preview" } && !project.hasProperty("preview")) v.enable = false
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    // Google Play Billing: only in the Play app (the Supporter pack); GitHub/Beta builds don't include it
    "playImplementation"("com.android.billingclient:billing:8.3.0")

    val composeBom = platform("androidx.compose:compose-bom:2025.05.00")
    implementation(composeBom)

    // Material 3 Expressive APIs (MaterialExpressiveTheme, MotionScheme, LoadingIndicator)
    implementation("androidx.compose.material3:material3:1.4.0-alpha14")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    // Start screen with the app icon, the same on every Android version
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.navigation:navigation-compose:2.9.0")
    // Baseline profile: installs src/main/baseline-prof.txt (and the Compose libraries' own profiles)
    // so Android precompiles the app on install: smoother start and first scrolls, also for sideloaded APKs
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.19.1")
    // QR code for "Share the app" (makes the code only; drawing is ours)
    implementation("com.google.zxing:core:3.5.3")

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
