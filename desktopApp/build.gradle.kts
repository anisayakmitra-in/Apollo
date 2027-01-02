import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared:core"))
    implementation(project(":shared:data"))
    implementation(project(":shared:ui"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.mp3spi)
    implementation(libs.jflac.codec)
    implementation(libs.jaudiotagger)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}

compose.desktop {
    application {
        mainClass = "com.apollo.music.desktop.MainKt"
        nativeDistributions {
            // Strictly Windows & Linux — no macOS/iOS
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb, TargetFormat.AppImage)
            packageName = "Apollo"
            // jpackage (.msi/.deb) requires major version >= 1
            packageVersion = "1.0.16"
            description = "Apollo — Zero-tradeoff Music Player for Android, Wear OS, Windows, and Linux"
            linux {
                menuGroup = "AudioVideo"
                iconFile.set(project.file("src/main/resources/apollo_icon.png"))
            }
            windows {
                menuGroup = "Apollo"
                upgradeUuid = "8d3f2a14-7c90-4a8e-9b22-1c4f5d6e7a8b"
                iconFile.set(project.file("src/main/resources/apollo_icon.ico"))
            }
        }
    }
}
