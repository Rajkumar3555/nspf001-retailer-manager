plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.nspf001.retailermanager"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.nspf001.retailermanager"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}
