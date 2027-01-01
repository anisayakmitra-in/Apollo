plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinAndroid)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "com.apollo.music.wear"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.apollo.music.wear"
        minSdk = 30
        targetSdk = 35
        versionCode = 10
        versionName = "0.0.10"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("androidApp/apollo-debug.jks")
            storePassword = "apollo-dev"
            keyAlias = "apollo"
            keyPassword = "apollo-dev"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":shared:core"))
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.media3.exoplayer)
}
