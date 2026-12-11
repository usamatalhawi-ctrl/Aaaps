plugins {
    id("com.android.application")
}

android {
    namespace = "com.example.documentrenewal"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.documentrenewal"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    implementation("androidx.core:core:1.15.0")
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    implementation("com.github.msarhan:ummalqura-calendar:2.0.2")
}
