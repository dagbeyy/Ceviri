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
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
