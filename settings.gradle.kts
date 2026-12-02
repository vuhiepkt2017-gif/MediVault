pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            library("android-gradle-plugin", "com.android.tools.build:gradle:8.5.0")
            library("kotlin-gradle-plugin", "org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.21")
            
            // Core & Compose
            library("androidx-core-ktx", "androidx.core:core-ktx:1.12.0")
            library("androidx-lifecycle-runtime-ktx", "androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
            library("androidx-activity-compose", "androidx.activity:activity-compose:1.8.2")
            library("androidx-compose-bom", "androidx.compose:compose-bom:2023.10.01")
            library("androidx-compose-ui", "androidx.compose.ui:ui:1.5.4")
            library("androidx-compose-ui-graphics", "androidx.compose.ui:ui-graphics:1.5.4")
            library("androidx-compose-ui-tooling-preview", "androidx.compose.ui:ui-tooling-preview:1.5.4")
            library("androidx-compose-material3", "androidx.compose.material3:material3:1.1.2")
            library("androidx-navigation-compose", "androidx.navigation:navigation-compose:2.7.7")
            
            // Room
            library("androidx-room-runtime", "androidx.room:room-runtime:2.6.1")
            library("androidx-room-ktx", "androidx.room:room-ktx:2.6.1")
            library("androidx-room-compiler", "androidx.room:room-compiler:2.6.1")
            
            // CameraX
            library("androidx-camera-core", "androidx.camera:camera-core:1.3.1")
            library("androidx-camera-camera2", "androidx.camera:camera-camera2:1.3.1")
            library("androidx-camera-lifecycle", "androidx.camera:camera-lifecycle:1.3.1")
            library("androidx-camera-view", "androidx.camera:camera-view:1.3.1")
            
            // ML Kit Text Recognition
            library("play-services-mlkit-text-recognition", "com.google.android.gms:play-services-mlkit-text-recognition:19.0.0")

            // Coil for Image Loading
            library("coil-compose", "io.coil-kt:coil-compose:2.5.0")
            library("androidx-material-icons-extended", "androidx.compose.material:material-icons-extended:1.5.4")

            // Firebase & Google Auth
            library("firebase-bom", "com.google.firebase:firebase-bom:32.8.0")
            library("firebase-auth", "com.google.firebase:firebase-auth:22.3.1")
            library("play-services-auth", "com.google.android.gms:play-services-auth:21.0.0")
            library("firebase-firestore", "com.google.firebase:firebase-firestore:24.11.0")

            plugin("android-application", "com.android.application").version("8.5.0")
            plugin("kotlin-android", "org.jetbrains.kotlin.android").version("2.0.21")
            plugin("devtools-ksp", "com.google.devtools.ksp").version("2.0.21-1.0.26")
            plugin("kotlin-compose", "org.jetbrains.kotlin.plugin.compose").version("2.0.21")
            plugin("google-services", "com.google.gms.google-services").version("4.4.1")
        }
    }
}

rootProject.name = "MediVault"
include(":app")
