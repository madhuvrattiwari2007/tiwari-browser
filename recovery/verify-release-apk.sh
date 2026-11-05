#!/bin/bash
# verify-release-apk.sh APK - final-artifact qualification for a signed TIWARI release APK.
# Runs ONLY against a locally built artifact; every line is a check, none is a device claim.
# Exits non-zero on the first failed check. Prints PASS/FAIL per item; no secrets, no content.
set -u
APK=${1:?usage: verify-release-apk.sh path/to.apk}
[ -f "$APK" ] || { echo "FAIL: APK not found: $APK"; exit 1; }
CERT_PIN=10fb7ada3eb7cee25e3b1e21e4245dd4a50328a218be9e266ea1b3fba293eea2
PKG=com.tiwari.browser
ok=0; bad=0
ck(){ if [ "$2" = 0 ]; then echo "PASS: $1"; ok=$((ok+1)); else echo "FAIL: $1"; bad=$((bad+1)); fi; }
# 1. signer certificate pinned
if command -v apksigner >/dev/null 2>&1; then
  GOT=$(apksigner verify --print-certs "$APK" 2>/dev/null | grep -oiE "SHA-256 digest of certificate: [0-9a-f]{64}" | grep -oiE "[0-9a-f]{64}" | head -1)
  [ "$GOT" = "$CERT_PIN" ]; ck "signer cert sha256 pinned ($CERT_PIN)" $?
else echo "NOTRUN: apksigner not on PATH (cert check)"; fi
# 2. package identity + versioning (aapt2 badging)
AAPT=$(command -v aapt2 || command -v aapt || true)
if [ -n "$AAPT" ]; then
  B=$($AAPT dump badging "$APK" 2>/dev/null)
  echo "$B" | grep -q "package: name='$PKG.one'"; ck "package id $PKG.one" $?
  VC=$(echo "$B" | grep -oE "versionCode='[0-9]+'" | grep -oE "[0-9]+"); [ -n "$VC" ]; ck "versionCode present ($VC)" $?
  MS=$(echo "$B" | grep -oE "(minSdkVersion|sdkVersion):'[0-9]+'" | grep -oE "[0-9]+" | head -1); [ -n "$MS" ] && [ "$MS" -ge 26 ]; ck "minSdk >= 26 (${MS:-unknown})" $?
  echo "$B" | grep -q "launchable-activity: name='$PKG.MainActivity'"; ck "launchable MainActivity" $?
  # 3. no autofill service wiring in the artifact manifest
  ! echo "$B" | grep -qi "autofill"; ck "no autofill service declaration" $?
  # 4. no test-only exported components
  ! echo "$B" | grep -qE "TEST_|TestEvidence"; ck "no TEST_* components in manifest" $?
else echo "NOTRUN: aapt/aapt2 not on PATH (badging checks)"; fi
# 5. contents: 3 ABIs + OCR assets present, no SAMPLE fixtures
L=$(unzip -l "$APK" 2>/dev/null)
for abi in arm64-v8a armeabi-v7a x86_64; do echo "$L" | grep -q "lib/$abi/"; ck "ABI $abi present" $?; done
echo "$L" | grep -q "tessdata/eng.traineddata" && echo "$L" | grep -q "tessdata/hin.traineddata"; ck "OCR traineddata eng+hin present" $?
! echo "$L" | grep -qi "SAMPLE-fixture"; ck "no SAMPLE fixtures in artifact" $?
# 6. BuildConfig must be release-shaped (dex string scan: TEST_SECURE flag must not be forced on)
if command -v strings >/dev/null 2>&1; then
  ! unzip -p "$APK" classes*.dex 2>/dev/null | strings | grep -q "TIWARI_TEST_SECURE=1"; ck "no forced test-secure marker in dex" $?
fi
echo "verify-release-apk: pass=$ok fail=$bad"
[ $bad = 0 ]
