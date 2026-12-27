import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinCompose)
}

// Release signing is read from keystore.properties (never commit it).
val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply {
    if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) }
}

fun setting(name: String): String =
    providers.gradleProperty(name).orNull?.trim().orEmpty()

android {
    namespace = "com.nexusmusic.player"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.nexusmusic.player"
        minSdk = 26
        targetSdk = 37

        // Raise BOTH of these for every release.
        versionCode = 1
        versionName = "1.0"

        // Values come from gradle.properties.
        buildConfigField("String", "GITHUB_OWNER", "\"${setting("nexus.github.owner")}\"")
        buildConfigField("String", "GITHUB_REPO", "\"${setting("nexus.github.repo")}\"")
        buildConfigField(
            "boolean",
            "UPDATE_INCLUDE_PRERELEASES",
            setting("nexus.update.prereleases").toBoolean().toString()
        )

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {

    // Compose
    implementation(platform(libs.composeBom))
    implementation(libs.androidxActivityCompose)
    implementation(libs.composeMaterial3)
    implementation(libs.composeUi)
    implementation(libs.composeUiGraphics)
    implementation(libs.composeUiToolingPreview)


    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")

    // Android
    implementation(libs.androidxCoreKtx)

    // Lifecycle
    implementation(libs.lifecycleRuntimeKtx)
    implementation(libs.lifecycleRuntimeCompose)
    implementation(libs.lifecycleViewmodelKtx)

    // Coroutines
    implementation(libs.coroutinesAndroid)

    // Media3
    implementation(libs.media3Exoplayer)
    implementation(libs.media3Session)

    // Testing
    // JUnit 4 — Local unit testing
    testImplementation("junit:junit:4.13.2")

    androidTestImplementation(platform(libs.composeBom))
    androidTestImplementation(libs.composeUiTestJunit4)
    androidTestImplementation(libs.espressoCore)
    androidTestImplementation(libs.androidxJunit)

    // Debug
    debugImplementation(libs.composeUiTestManifest)
    debugImplementation(libs.composeUiTooling)
}
