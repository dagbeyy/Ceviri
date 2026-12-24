plugins {
    id("com.android.application")
}

android {
    namespace = "com.dagbeyy.kurt"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dagbeyy.kurt"
        minSdk = 26
        targetSdk = 35
        val surumNo = (project.findProperty("surumNo") as String?)?.toIntOrNull() ?: 1
        versionCode = surumNo
        versionName = "1.$surumNo"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    // Depodaki IMZA_ANAHTARI sırrı varsa her sürüm aynı imzayı taşır ve eskisinin üstüne kurulur.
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
        }
    }
    // Ses motorunu sıkıştırarak paketle: indirme küçülür
    packaging { jniLibs { useLegacyPackaging = true } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // "Hey Barkan" için internetsiz ses motoru (sherpa-onnx, Apache 2.0). Dosyaları ses_motoru.sh indirir.
    implementation(files("libs/sherpa-onnx.aar"))
    implementation("org.jetbrains.kotlin:kotlin-stdlib:2.0.21")
}
