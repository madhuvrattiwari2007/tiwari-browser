plugins { id("com.android.application") }
android {
    namespace = "com.tiwari.browser"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.tiwari.browser"
        minSdk = 26; targetSdk = 36
        versionCode = 1; versionName = "0.1"
        ndk { abiFilters += listOf("arm64-v8a") }
        buildConfigField("String", "API_KEY", "\"${System.getenv("FIREBASE_API_KEY") ?: ""}\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":core"))
    implementation("org.mozilla.geckoview:geckoview-arm64-v8a:158.0.20261021001945")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
