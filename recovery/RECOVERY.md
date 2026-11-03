# Clean-checkout recovery (no secrets in the repo)
1. Clone the private repo, branch rebuild-1.0-source-backup (or unzip the latest tb-source-vNNN zip).
2. Run `recovery/fetch-ocr.sh` : downloads Tesseract4Android 4.9.0 AAR + tessdata_fast 4.1.0, checks the AAR sha256 and every extracted file against recovery/ocr.sha256 (arm64-v8a, armeabi-v7a, x86_64 libs).
3. Toolchain: JDK 17, Gradle 9.8.2, Android SDK platforms android-36/37.2, build-tools 36.0.0/37.0.0. Set sdk.dir in local.properties.
4. Engine: GeckoView omni 158.0.20261021001945 from maven.mozilla.org (default build is universal: arm64-v8a, armeabi-v7a, x86_64). `-PgeckoAbi=x86_64` builds one ABI.
5. Signing: keystore comes from the vault entry "tiwari-beta-1.0-signing-keystore" (env KS_FILE / KS_PASS_FILE at build time only). The signer cert sha256 must stay 10fb7ada3eb7cee25e3b1e21e4245dd4a50328a218be9e266ea1b3fba293eea2.
6. versionCode must be above the last delivered build (51 so far).

## Release build recipe (recreated at v324)
Vault item "tiwari-beta-1.0-signing-keystore" (login, password field) holds JSON {pass, alias, p12b64}. Run `tools vault write-file --key password --name tiwari-beta-1.0-signing-keystore --return-channel none` (tools box; the file shows up under ~/.vault in the workspace), decode p12b64 to /tmp/ks.p12 and pass to /tmp/ks.pass (mode 0600), delete the vault file afterwards, run recovery/relrun.sh (assembleRelease, universal, low-memory, ~2 min), then delete /tmp/ks.*. Verify with apksigner (cert 10fb7ada...), aapt2 badging (versionCode, minSdk 26), unzip -l (3 ABIs, tesseract libs, eng+hin traineddata). Never print the JSON.

## Where the source lives (read this before saying "head")
- The GitHub branch rebuild-1.0-source-backup holds, per version, one COMMIT that adds one source ZIP (tb-source-vNNN-name.zip). The branch's unzipped file tree is OLD and is not the current source. Current source = the newest ZIP (verify: shallow-clone the branch, unzip, diff). "Remote verified <sha>" means that commit is on the branch with its zip, not that the tree is current.
- A GitHub Actions run checks out the tree, so it needs the current source pushed as an unzipped tree on a separate private branch first.
- The signing keystore is only in the vault entry "tiwari-beta-1.0-signing-keystore" (recipe: recovery/relrun.sh). OCR binaries are excluded from the zips; recovery/fetch-ocr.sh rebuilds them.

## Runtime-validation run log
- 2026-11-03 run 41551871714 (workflow "Secure-route runtime validation (test build)", private branch test-v338, tree commit c3ebcea9 + trigger commit 056c06f0, push-triggered because the vault token cannot dispatch): FAILED at the Gradle build step after about 1m44s (job 00:18:15Z to 00:19:55Z). Cause: browser/ocr/tesseract4android-classes.jar missing (OCR vendor files are not in zips or the tree; recovery/fetch-ocr.sh restores them). Emulator never started; nothing was validated. Fix prepared in source (fetch-ocr step), NOT pushed. A second run needs a new user yes.
- User approval for the one run: WhatsApp message "Ha kr le" at 5:47 AM IST, wamid.HBgMOTE5NjQ5MzQ1NTMwFQIAEhggQUM0NzREMzNDNEJENTNGRTYxNDJENUQ3NkQ3QkM3MjEA, replying to the proposal (new private branch + one API 36 run, 30 min cap, about $0.18 included compute, no paid overage).
- Cleanup: the push trigger on test-v338 means any push to that branch starts a run. Do not push to it. Non-triggering cleanup options: delete the branch (deletes do not start runs; ask first), or leave it untouched.
