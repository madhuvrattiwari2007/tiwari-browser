# Local build toolchain (reimage-proof recipe), verified twice 2026-11-06

Source: test-v338 @ 70f3a5d1cae45e48bfac7e57968c5cc731664083
Verifier: tools/verify-release-apk.sh WITH the apksigner regex fix
  ("SHA-256 digest: [0-9a-f]{64}"; the unfixed copy on test-v338 says
  "SHA-256 digest of certificate:" and false-FAILs the signer check;
  this recovery branch's copy has been fixed since 95522ca).

## Components (official distributions, $0)
- JDK: Temurin 17.0.21, https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse
- Gradle: 9.8.2 bin zip, https://services.gradle.org/distributions/gradle-9.8.2-bin.zip
- Android cmdline-tools: build 13114758, https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
- sdkmanager: build-tools;36.0.0 + platform-tools (licenses accepted non-interactively)
- compileSdk 37 platform: NOT an sdkmanager package on any channel (stable/beta/dev/canary
  verified); AGP 9.4.1 resolves release(37){minorApiLevel=2} from Maven automatically.
- OCR vendor files: recovery/fetch-ocr.sh (hash-verified)

## Build (signed release)
env: JAVA_HOME=<jdk> ANDROID_HOME=<sdk> ANDROID_SDK_ROOT=<sdk> PATH+=<gradle>/bin
     FIREBASE_API_KEY=<public value from .github/workflows/build.yml>
     KS_FILE=<p12> KS_PASS_FILE=<pass file>   # session-only, mode 600, vault-sourced, deleted after
     local.properties: sdk.dir=<sdk>
cmd: gradle :browser:assembleRelease -Dorg.gradle.workers.max=1 "-Dorg.gradle.jvmargs=-Xmx600m -XX:+UseSerialGC"
     (default -Xmx900m OOM-killed the daemon at mergeExtDexRelease on the 2GB sandbox)
Host suite: gradle :browser:testDebugUnitTest with the same JVM caps.

## Result 2026-11-06 (rebuild 2, after box reimage)
browser-release.apk 264090292 bytes, universal arm64-v8a/armeabi-v7a/x86_64,
vc53 "Beta 1.9.40", compileSdk 37, minSdk 26, no application-debuggable line.
sha256 = 93400feb405f5a1c9d35790f507d7db46120dab3bf9a0d833a0acd321f768d45
(supersedes lost 65687f3f... from rebuild 1; gradle is not bit-reproducible)
verify-release-apk.sh: 13/13 PASS. Signer continuity keytool-verified pre-build:
alias "beta", cert SHA-256 = pinned 10fb7ada...eea2.
Storage: DRAFT release "vc53-release-candidate" (id 436215460, draft, prerelease,
DO NOT PUBLISH), asset id 716308606, download_count 0 at verification.
Repo verified private=true at api.github.com; anonymous repo/asset/releases = 404.
