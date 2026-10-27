plugins { id("com.android.application") }
android {
    namespace = "com.tiwari.viewer"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.tiwari.viewer"
        minSdk = 26; targetSdk = 36
        versionCode = 1; versionName = "0.1"
        buildConfigField("String", "API_KEY", "\"${System.getenv("FIREBASE_API_KEY") ?: ""}\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":core"))
    implementation("androidx.appcompat:appcompat:1.7.0")
}
