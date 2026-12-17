// PPTX okuma ve çizim çekirdeği: Android'e bağlı değildir, böylece bilgisayarda test edilebilir.
plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    // Testler uygulamanın yazı tiplerini ve şekil tanımlarını kullanır
    systemProperty("varliklar", rootProject.file("pptxpdf/src/main/assets").absolutePath)
    // Görsel kontrol için: -PresimKlasoru=/yol verilirse slaytlar PNG olarak oraya çizilir
    (project.findProperty("resimKlasoru") as String?)?.let { systemProperty("resimKlasoru", it) }
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
