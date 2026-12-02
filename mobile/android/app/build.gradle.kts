plugins {
    id("com.android.application")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

import java.util.Properties
import java.io.File
import java.io.FileInputStream

// Clé de signature : lue depuis key.properties (sur ton PC, jamais sur GitHub)
// ou depuis des variables d'environnement (builds automatiques / secrets).
// Ordre de recherche : mobile/android/key.properties, puis .local-secrets/android-signing/key.properties
// (dossier ignoré par Git à la racine du projet : la clé y reste même après un git pull).
val keystoreProperties = Properties()
val keystorePropertiesFile = listOf(
    rootProject.file("key.properties"),
    rootProject.file("../../.local-secrets/android-signing/key.properties"),
).firstOrNull { it.exists() }
if (keystorePropertiesFile != null) {
    keystoreProperties.load(FileInputStream(keystorePropertiesFile))
    // storeFile relatif = relatif au dossier du key.properties (sauf l'ancien emplacement, relatif à app/)
    val store = keystoreProperties["storeFile"] as String?
    if (store != null && keystorePropertiesFile.parentFile.name == "android-signing" && !File(store).isAbsolute) {
        keystoreProperties["storeFile"] = File(keystorePropertiesFile.parentFile, store).absolutePath
    }
} else {
    System.getenv("GAMELLE_STORE_FILE")?.let { keystoreProperties["storeFile"] = it }
    System.getenv("GAMELLE_STORE_PASSWORD")?.let { keystoreProperties["storePassword"] = it }
    System.getenv("GAMELLE_KEY_ALIAS")?.let { keystoreProperties["keyAlias"] = it }
    System.getenv("GAMELLE_KEY_PASSWORD")?.let { keystoreProperties["keyPassword"] = it }
}
val hasReleaseKey = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .all { !(keystoreProperties[it] as String?).isNullOrBlank() }

android {
    namespace = "com.gamelle.gamelle_chat"
    compileSdk = flutter.compileSdkVersion
    // node_flutter docs: 27.0.12077973. SDK local = 28.2.13676358 (Flutter 3.47).
    ndkVersion = "28.2.13676358"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        // Keep the same id as previous tablet installs so OTA updates the existing app.
        applicationId = "com.gamelle.gamelle_chat"
        minSdk = flutter.minSdkVersion
        targetSdk = flutter.targetSdkVersion
        versionCode = flutter.versionCode
        versionName = flutter.versionName
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }

    packaging {
        jniLibs {
            pickFirsts += "**/libc++_shared.so"
            useLegacyPackaging = true
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseKey) {
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (hasReleaseKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
}

// Sans la vraie clé, on refuse de fabriquer l'APK release : signé avec une autre clé,
// la tablette refuserait la mise à jour. (Le mode debug / flutter run marche toujours.)
tasks.matching { it.name.startsWith("package") && it.name.endsWith("Release") }.configureEach {
    doFirst {
        if (!hasReleaseKey) {
            throw GradleException(
                "Clé de signature introuvable. Mets key.properties + le fichier .jks dans .local-secrets/android-signing/ " +
                "à la racine du projet (ils ne sont plus sur GitHub), ou définis GAMELLE_STORE_FILE, GAMELLE_STORE_PASSWORD, " +
                "GAMELLE_KEY_ALIAS et GAMELLE_KEY_PASSWORD."
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

flutter {
    source = "../.."
}
