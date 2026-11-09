#!/bin/bash
# Restores browser/ocr (vendor files, not stored in git) and verifies every file against recovery/ocr.sha256.
# Usage: recovery/fetch-ocr.sh   (run from the repo root). Needs curl, unzip, sha256sum. No credentials.
set -euo pipefail
cd "$(dirname "$0")/.."; D=browser/ocr; T=$(mktemp -d)
AAR_SHA=bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a
# CI-BRANCH-ONLY (ci-unittest-v338): bounded retry-with-backoff - GitHub raw / jitpack intermittently 504 (2026-11-09). Integrity still enforced by the sha256 checks below.
rcurl() { local out=$1 url=$2 i; for i in 1 2 3 4 5; do curl -fsSL -o "$out" "$url" && return 0; echo "fetch attempt $i failed for $url; backing off"; sleep $((i*20)); done; return 1; }
rcurl $T/t4a.aar https://jitpack.io/cz/adaptech/tesseract4android/tesseract4android/4.9.0/tesseract4android-4.9.0.aar
echo "$AAR_SHA  $T/t4a.aar" | sha256sum -c -
mkdir -p $D/assets/tessdata
unzip -p $T/t4a.aar classes.jar > $D/tesseract4android-classes.jar
for a in arm64-v8a armeabi-v7a x86_64; do mkdir -p $D/jni/$a; for l in libjpeg libleptonica libpngx libtesseract; do unzip -p $T/t4a.aar jni/$a/$l.so > $D/jni/$a/$l.so; done; done
for l in eng hin; do rcurl $D/assets/tessdata/$l.traineddata https://github.com/tesseract-ocr/tessdata_fast/raw/4.1.0/$l.traineddata; done
(cd $D && sha256sum -c ../../recovery/ocr.sha256)
rm -rf $T; echo "OCR vendor files restored and verified"
