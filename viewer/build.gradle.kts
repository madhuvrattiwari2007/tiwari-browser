plugins { id("com.android.application") }
android {
    namespace = "com.tiwari.viewer"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.tiwari.viewer"
        // -PidSuffix=.diag builds a separate-ID copy that installs NEXT TO the existing app (own data, nothing transferred)
        val idSuffix = project.findProperty("idSuffix") as String?
        if (idSuffix != null) applicationIdSuffix = idSuffix
        manifestPlaceholders["appLabel"] = if (idSuffix != null) "TIWARI History diag" else "TIWARI History"
        minSdk = 26; targetSdk = 36
        buildConfigField("String", "EMU_HOST", "\"${System.getenv("EMU_HOST") ?: ""}\"")
        manifestPlaceholders["cleartext"] = if ((System.getenv("EMU_HOST") ?: "").isNotEmpty()) "true" else "false"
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
