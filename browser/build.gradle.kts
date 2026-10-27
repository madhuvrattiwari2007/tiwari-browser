plugins { id("com.android.application") }
val abi = (project.findProperty("geckoAbi") as String?) ?: "arm64-v8a"
android {
    namespace = "com.tiwari.browser"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.tiwari.browser"
        // -PidSuffix=.diag builds a separate-ID copy that installs NEXT TO the existing app (own data, nothing transferred)
        val idSuffix = project.findProperty("idSuffix") as String?
        if (idSuffix != null) applicationIdSuffix = idSuffix
        manifestPlaceholders["appLabel"] = if (idSuffix != null) "TIWARI diag" else "TIWARI"
        minSdk = 26; targetSdk = 36
        buildConfigField("boolean", "UBLOCK", "${(System.getenv("UBLOCK") ?: "1") != "0"}")
        buildConfigField("String", "EMU_HOST", "\"${System.getenv("EMU_HOST") ?: ""}\"")
        manifestPlaceholders["cleartext"] = if ((System.getenv("EMU_HOST") ?: "").isNotEmpty()) "true" else "false"
        versionCode = 1; versionName = "0.1"
        ndk { abiFilters += listOf(abi) }
        buildConfigField("String", "API_KEY", "\"${System.getenv("FIREBASE_API_KEY") ?: ""}\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":core"))
    implementation("org.mozilla.geckoview:geckoview-${abi.replace("-","_").let { if (it=="arm64_v8a") "arm64-v8a" else it }}:158.0.20261021001945")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
