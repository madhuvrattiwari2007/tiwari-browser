#!/bin/bash
# Re-creates ~/tb/browser/ocr from the pinned public sources and checks checksums. Run in the workspace box.
set -e; D=~/tb/browser/ocr; mkdir -p $D/jni/arm64-v8a $D/assets/tessdata /tmp/ocrf && cd /tmp/ocrf
curl -sSL -o t.aar https://jitpack.io/cz/adaptech/tesseract4android/tesseract4android/4.9.0/tesseract4android-4.9.0.aar
echo "bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a  t.aar" | sha256sum -c -
rm -rf x && mkdir x && cd x && unzip -oq ../t.aar && cp classes.jar $D/tesseract4android-classes.jar && cp jni/arm64-v8a/*.so $D/jni/arm64-v8a/ && cd ..
for l in eng hin; do curl -sSL -o $D/assets/tessdata/$l.traineddata https://github.com/tesseract-ocr/tessdata_fast/raw/4.1.0/$l.traineddata; done
echo "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2  $D/assets/tessdata/eng.traineddata" | sha256sum -c -
echo "4c73ffc59d497c186b19d1e90f5d721d678ea6b2e277b719bee4e2af12271825  $D/assets/tessdata/hin.traineddata" | sha256sum -c -
