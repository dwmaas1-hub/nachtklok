plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "nl.nachtklok"
    compileSdk = 35

    defaultConfig {
        applicationId = "nl.nachtklok"
        minSdk = 26
        targetSdk = 35
        // Elke GitHub-build krijgt een hoger nummer, zodat updates gewoon over de oude heen installeren
        versionCode = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1
        versionName = "1." + ((project.findProperty("buildNumber") as String?) ?: "0")
    }

    // Vaste sleutel: zo kun je een nieuwe versie installeren zonder de oude eerst te verwijderen
    signingConfigs {
        create("vast") {
            storeFile = file("nachtklok.keystore")
            storePassword = "nachtklok"
            keyAlias = "nachtklok"
            keyPassword = "nachtklok"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("vast")
        }
        debug {
            signingConfig = signingConfigs.getByName("vast")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
