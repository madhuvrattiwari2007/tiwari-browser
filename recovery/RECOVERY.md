# TIWARI build recovery notes (no secrets here)
Source: newest tb-source-vNN-*.zip on this branch (rebuild-1.0-source-backup). Unzip to ~/tb.
Toolchain (reinstall if the box is reset): JDK 17 (Adoptium latest 17), Gradle 9.8.2 (services.gradle.org), Android cmdline-tools 11076708, sdkmanager "build-tools;37.0.0" "platforms;android-37.2" after accepting licences; GeckoView 158.0.20261021001945 (arm64) comes from Maven through Gradle.
~/env.sh sets JAVA_HOME=~/bt/jdk17x ANDROID_HOME=~/bt/sdk PATH. local.properties: sdk.dir=$HOME/bt/sdk.
Build/test: run gradle in the foreground with `timeout -s KILL 112` (cold compile may need a second run); box has ~2 GB, one worker, -Xmx1100m.
  gradle :browser:testDebugUnitTest --no-daemon --max-workers=1 -Dorg.gradle.jvmargs=-Xmx1100m -Pkotlin.compiler.execution.strategy=in-process
Secrets stay in the vault only: GitHub token ("GitHub token tiwari-browser") and signing keystore ("tiwari-beta-1.0-signing-keystore", signer cert sha256 10fb7ada3eb7cee25e3b1e21e4245dd4a50328a218be9e266ea1b3fba293eea2). Copy into the sandbox with `tools vault write-file` (files appear under ~/.vault); never commit them.
Release: versionCode must increase (1.9.38 = vc50, next vc51/1.9.39). Delivered baseline: 1.9.37. Held candidate: 1.9.38 vc50 (draft release 430302329, sha256 f81f9203d6e5811585b18d81c8e633821cb73d8cb4e4088b6045bdf10b0f0355), source v129.

## Running tests on the 2 GB box (v170 note)
The single full test run OOMs (exit 137). Use: `python3 ~/tb-clone/recovery/discover-tests.py` (269 classes at v170), then run `bash ~/tb-clone/recovery/runbatch.sh K 4` for K=0,1,2,3, one per bash call (each ~35 s). All four green at v170. Never claim coverage from a name-prefix filter: some classes are named differently from their file.
