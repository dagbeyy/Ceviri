plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ekrancevirmen"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ekrancevirmen.app"
        minSdk = 26
        targetSdk = 35
        // GitHub her derlemede sürüm numarasını artırır, güncellemeler sorunsuz kurulur
        val surumNo = (project.findProperty("surumNo") as String?)?.toIntOrNull() ?: 1
        versionCode = surumNo
        versionName = "1.$surumNo"
        // Sadece telefon işlemcileri: APK boyutunu küçültür
        // Sadece 64 bit: son yıllardaki bütün telefonlar. (32 bit eklemek APK'yı ~12 MB büyütüyor.)
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    // Sabit imza: GitHub'daki IMZA_ANAHTARI sırrı varsa derleme onunla imzalanır,
    // böylece her yeni sürüm eskisinin üstüne kurulabilir.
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
            // Kullanılmayan kodu at (APK ~7 MB küçülür)
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release {
            isMinifyEnabled = false
            // Kendi imzanla imzalamak istersen burayı değiştir; şimdilik debug imzası
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.all {
            it.testLogging {
                events("failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}

dependencies {
    // Yazı tanıma (cihaz üzerinde, internetsiz). Modeller APK'ya gömülü DEĞİL: Google Play
    // Hizmetleri bir kez indirir, tüm uygulamalar paylaşır. Böylece APK ~50 MB küçülür ve
    // her güncelleme birkaç MB olur.
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition-japanese:16.0.1")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition-korean:16.0.1")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition-chinese:16.0.1")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition-devanagari:16.0.1")
    // Güncelleme APK'sını kurucuya vermek için (FileProvider)
    implementation("androidx.core:core:1.13.1")
    // Çeviri (dil paketi bir kez indirilir, sonra internetsiz çalışır)
    implementation("com.google.mlkit:translate:17.0.3")

    testImplementation("junit:junit:4.13.2")
}
