plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

import java.util.Properties

val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) load(f.inputStream())
}

android {
    namespace = "su.SkrinVex.SkriCode"
    compileSdk = 36

    defaultConfig {
        applicationId = "su.SkrinVex.SkriCode"
        minSdk = 24
        targetSdk = 36
        versionCode = 23
        versionName = "2.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val storePath = keystoreProps.getProperty("storeFile")
        if (!storePath.isNullOrBlank()) {
            val keyFile = rootProject.file(storePath).takeIf { it.exists() }
                ?: file(storePath).takeIf { it.exists() }
            if (keyFile != null && keyFile.exists()) {
                create("release") {
                    storeFile = keyFile
                    storePassword = keystoreProps.getProperty("storePassword") ?: ""
                    keyAlias = keystoreProps.getProperty("keyAlias") ?: ""
                    keyPassword = keystoreProps.getProperty("keyPassword") ?: ""
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let {
                signingConfig = it
            }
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
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":core-engine"))
    implementation(files("libs/apksig.jar"))
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons)
    implementation(libs.gson)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.test.manifest)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.tooling)
}

// Автоматически собираем и копируем свежий runtime.apk в assets перед сборкой основного приложения
tasks.named("preBuild") {
    dependsOn(":app-runtime:copyRuntimeApk")
}
