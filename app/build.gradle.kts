plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.tgpe.extractor"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.tgpe.extractor"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
}
