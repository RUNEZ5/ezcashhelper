import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ru.cs2a.helper"
    compileSdk = 34

    // Номер сборки прокидывается из CI (-PappVersionCode=<github.run_number>), чтобы версия в
    // приложении всегда совпадала с номером GitHub Release, который проверяет автообновление.
    val releaseProperties = Properties().apply {
        rootProject.file("version.properties").inputStream().use { load(it) }
    }
    val ciVersionCode = (project.findProperty("appVersionCode") as String?)?.toIntOrNull()
        ?: releaseProperties.getProperty("versionCode").toInt()

    defaultConfig {
        applicationId = "ru.ezcash.helper"
        minSdk = 26
        targetSdk = 34
        versionCode = ciVersionCode
        versionName = "1.0.$ciVersionCode"
    }

    // Релизный APK разрешено подписывать только ключом из CI Secrets.
    signingConfigs {
        create("release") {
            val secretKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
                ?: throw GradleException("ANDROID_KEYSTORE_PATH is required for a release build")
            storeFile = file(secretKeystorePath)
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                ?: throw GradleException("ANDROID_KEYSTORE_PASSWORD is required for a release build")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                ?: throw GradleException("ANDROID_KEY_ALIAS is required for a release build")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
                ?: throw GradleException("ANDROID_KEY_PASSWORD is required for a release build")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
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
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.webkit:webkit:1.11.0")
}

