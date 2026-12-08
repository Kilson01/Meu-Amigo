
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.grandemeuamigo.agente"

    compileSdk = 35

    defaultConfig {
        applicationId = "com.grandemeuamigo.agente"

        // Manter compatibilidade com Android 5 até Android 9
        minSdk = 21

        targetSdk = 28

        versionCode = 4
        versionName = "1.3.1-legacy"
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

    implementation("androidx.core:core-ktx:1.13.1")

    implementation("androidx.appcompat:appcompat:1.7.0")

    implementation("androidx.activity:activity-ktx:1.7.2")

    implementation("androidx.work:work-runtime-ktx:2.7.1")

    // Firebase compatível com Android 5 (API 21)
    implementation(platform("com.google.firebase:firebase-bom:32.7.1"))

    implementation("com.google.firebase:firebase-auth")

    implementation("com.google.firebase:firebase-database")

    implementation("com.google.firebase:firebase-storage")

    implementation(
        "org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1"
    )
}
