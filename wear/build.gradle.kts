plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val wearSdkEnabled = !gradle.startParameter.isOffline

android {
    namespace = "com.geist.commandcenter.wearapp"
    compileSdk = 35

    defaultConfig {
        // Isolated Watch package ID so downloading or tapping the Watch APK on a phone NEVER overwrites the phone app
        applicationId = "com.geist.commandcenter.watch"
        minSdk = 30
        targetSdk = 35
        versionCode = 231
        versionName = "2.3.1"
        buildConfigField("Boolean", "WEAR_SDK_ENABLED", wearSdkEnabled.toString())
    }

    sourceSets {
        getByName("main") {
            if (wearSdkEnabled) {
                java.srcDir("src/wearSdk/java")
                manifest.srcFile("src/wearSdk/AndroidManifest.xml")
            } else {
                java.srcDir("src/offline/java")
            }
        }
    }

    val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH") ?: ""
    val keystoreFile = if (keystorePath.isNotBlank()) file(keystorePath) else file("nonexistent.jks")
    val keystorePass = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: ""
    val keyAliasVal = System.getenv("ANDROID_KEY_ALIAS") ?: "geist-key"

    signingConfigs {
        create("release") {
            if (keystoreFile.exists()) {
                storeFile = keystoreFile
                storePassword = keystorePass
                keyAlias = keyAliasVal
                keyPassword = keystorePass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (keystoreFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("org.jetbrains.kotlin:kotlin-stdlib:2.0.21")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.9.20")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk7:1.9.20")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    if (wearSdkEnabled) {
        // Wear OS Bluetooth Data Layer (pairs directly with Pixel phone)
        implementation("com.google.android.gms:play-services-wearable:18.2.0")
        // Pixel Watch 4 Carousel Tile
        implementation("androidx.wear.tiles:tiles:1.4.0")
        implementation("androidx.wear.protolayout:protolayout:1.2.0")
        implementation("androidx.wear.protolayout:protolayout-expression:1.2.0")
        implementation("com.google.guava:guava:32.1.3-android")
        // Pixel Watch 4 Watch-Face Complications (SHORT_TEXT, LONG_TEXT, RANGED_VALUE)
        implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.2.1")
        // Pixel Watch 4 Watch-Face Ongoing Shift Timer Indicator
        implementation("androidx.wear:wear-ongoing:1.0.0")
    }

    testImplementation("junit:junit:4.13.2")
}
