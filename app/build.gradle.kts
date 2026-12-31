import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val lrcRedContactEmail = providers.gradleProperty("lrcRedContactEmail")
    .orElse(providers.environmentVariable("LRC_RED_CONTACT_EMAIL"))
    .getOrElse("")
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

android {
    namespace = "com.kyotaah.dinozaki"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kyotaah.dinozaki"
        minSdk = 26
        targetSdk = 35
        versionCode = 59
        versionName = "1.7.4-dinozaki.6"
        buildConfigField("String", "LRC_RED_CONTACT_EMAIL", "\"$lrcRedContactEmail\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The release key is provided only to the tag-release CI job, never stored in source.
    // Local debug builds use the normal Android debug key.
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
        compose = true
        aidl = true
    }
}

dependencies {
    // Xposed API stubs: the framework supplies the real classes inside SystemUI, so they are never packaged.
    compileOnly(project(":xposed-stub"))
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    implementation(platform(libs.compose.bom))
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)

    testImplementation(libs.junit)
    testImplementation(libs.json)

    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.savedstate.ktx)
    implementation(libs.palette.ktx)

    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)

    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.hls)
    implementation(libs.media3.dash)
}
