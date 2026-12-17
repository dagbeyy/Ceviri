plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ekrancevirmen.pptxpdf"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ekrancevirmen.pptxpdf"
        minSdk = 26
        targetSdk = 35
        val surumNo = (project.findProperty("surumNo") as String?)?.toIntOrNull() ?: 1
        versionCode = surumNo
        versionName = "1.$surumNo"
    }

    // Ekran Çevirmen ile aynı sabit imza (GitHub'daki IMZA_ANAHTARI sırrı)
    val imzaDosyasi = System.getenv("IMZA_DOSYASI")
    signingConfigs {
        if (imzaDosyasi != null) {
            create("sabit") {
                storeFile = file(imzaDosyasi)
                storePassword = "ekrancevirmen"
                keyAlias = "ekrancevirmen"
                keyPassword = "ekrancevirmen"
            }
        }
    }

    buildTypes {
        debug {
            if (imzaDosyasi != null) signingConfig = signingConfigs.getByName("sabit")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    // Yazı tipleri zaten sıkıştırılmış sayılır; APK içinde sıkıştırmadan saklamak açılışı hızlandırır
    androidResources { noCompress += listOf("ttf") }
}

dependencies {
    implementation(project(":pptxcekirdek"))
}
