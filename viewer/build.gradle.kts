plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.tiwari.viewer"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.tiwari.viewer"
        minSdk = 26; targetSdk = 35
        versionCode = 1; versionName = "0.1"
        buildConfigField("String", "API_KEY", "\"${System.getenv("FIREBASE_API_KEY") ?: ""}\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":core"))
    implementation("androidx.appcompat:appcompat:1.7.0")
}
