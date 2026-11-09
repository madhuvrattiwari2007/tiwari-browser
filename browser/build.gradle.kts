plugins { id("com.android.application") }
val abi = (project.findProperty("geckoAbi") as String?) ?: "universal"   // universal = arm64-v8a + armeabi-v7a + x86_64 (GeckoView omni has no 32-bit x86); -PgeckoAbi=<one abi> builds a single-ABI test copy
android {
    namespace = "com.tiwari.browser"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.tiwari.browser.one"
        // -PidSuffix=.diag builds a separate-ID copy that installs NEXT TO the existing app (own data, nothing transferred)
        val idSuffix = project.findProperty("idSuffix") as String?
        if (idSuffix != null) applicationIdSuffix = idSuffix
        resValue("string", "shortcut_pkg", "com.tiwari.browser.one" + (idSuffix ?: ""))   // static app shortcuts must name the installed package
        // CI-BRANCH-ONLY (ci-unittest-v338): user instruction 2026-11-09 11:29 - the isolated test app must show the REAL name ("name Tiwari Browser hi de"). Mainline keeps the diag labels.
        manifestPlaceholders["appLabel"] = "Tiwari Browser"
        manifestPlaceholders["launcherLabel"] = "Tiwari"
        minSdk = 26; targetSdk = 36
        buildConfigField("String", "API_KEY", "\"${System.getenv("FIREBASE_API_KEY") ?: ""}\"")
        // Runtime-validation test builds only: TIWARI_TEST_SECURE=1 turns the secure pages on in a DEBUG build. Release builds ignore it (see Cfg).
        buildConfigField("boolean", "TEST_SECURE", "${System.getenv("TIWARI_TEST_SECURE") == "1"}")
        // DIAGNOSTIC pixel test only: TIWARI_TEST_FLAGOFF=1 (with TIWARI_TEST_SECURE=1, DEBUG build) leaves FLAG_SECURE off on secure pages so a synthetic screenshot can be inspected. Refused for any release task below.
        buildConfigField("boolean", "TEST_FLAGOFF", "${System.getenv("TIWARI_TEST_FLAGOFF") == "1"}")
        buildConfigField("boolean", "UBLOCK", "${(System.getenv("UBLOCK") ?: "1") != "0"}")
        manifestPlaceholders["cleartext"] = if ((System.getenv("EMU_HOST") ?: "").isNotEmpty()) "true" else "false"
        versionCode = 53; versionName = "Beta 1.9.40-test"   // CI-BRANCH-ONLY: App-info identification of the test build (mainline release keeps Beta 1.9.40)
        ndk { abiFilters += if (abi == "universal") listOf("arm64-v8a", "armeabi-v7a", "x86_64") else listOf(abi) }
    }
    // Signing: only when KS_FILE/KS_PASS_FILE are set in the build environment (never stored in the repo).
    val ksFile = System.getenv("KS_FILE")
    if (!ksFile.isNullOrEmpty()) {
        signingConfigs { create("beta") {
            storeFile = file(ksFile); storePassword = file(System.getenv("KS_PASS_FILE")).readText().trim()
            keyAlias = "beta"; keyPassword = file(System.getenv("KS_PASS_FILE")).readText().trim() } }
        buildTypes { getByName("debug") { signingConfig = signingConfigs.getByName("beta") }; getByName("release") { signingConfig = signingConfigs.getByName("beta") } }
    }
    // OCR bundle (Tesseract4Android 4.9.0 arm64 libs + English/Hindi tessdata_fast): see ocr/README-OCR.md; fetched by recovery/fetch-ocr.sh
    sourceSets { getByName("main") { jniLibs.srcDir("ocr/jni"); assets.srcDir("ocr/assets") } }
    // Release build type: NOT debuggable, no code shrinking or renaming (nothing can break by being renamed). Same package and same signer as before.
    buildTypes { getByName("release") { isDebuggable = false; isMinifyEnabled = false; isShrinkResources = false } }
    lint { checkReleaseBuilds = false; abortOnError = false }
    buildFeatures { buildConfig = true; resValues = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
    // Compress native libs inside the APK: smaller download file; installed size is unchanged or slightly larger.
    packaging { jniLibs { useLegacyPackaging = true } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation("org.mozilla.geckoview:geckoview-${if (abi == "universal") "omni" else abi}:158.0.20261021001945")
    implementation(files("ocr/tesseract4android-classes.jar"))   // OCR (Apache-2.0), no network code
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.google.zxing:core:3.5.3")   // tests only: decodes our QR codes to prove they scan; not shipped
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.json:json:20240303")
}

// TEST-ONLY knob (local validation 2026-11-08, not a shipping change): TIWARI_TEST_HEAP overrides the unit-test JVM heap for resource-bounded chunked runs; unset = original 512m.
tasks.withType<Test> { maxHeapSize = System.getenv("TIWARI_TEST_HEAP") ?: "512m" }

// Fail closed: a release build can never be made while the diagnostic flag-off switch is set in the environment.
if (System.getenv("TIWARI_TEST_FLAGOFF") == "1" && gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) || it.contains("bundle", ignoreCase = true) }) {
    throw GradleException("TIWARI_TEST_FLAGOFF=1 is set: the diagnostic flag-off switch must never be present for a release build")
}
