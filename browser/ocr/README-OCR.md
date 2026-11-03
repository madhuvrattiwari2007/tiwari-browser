# OCR bundle (not in the source zips; fetched by recovery/fetch-ocr.sh with checksums)
- Tesseract4Android 4.9.0 (Tesseract 5.5.1, Leptonica 1.85, Apache-2.0): AAR from https://jitpack.io/cz/adaptech/tesseract4android/tesseract4android/4.9.0/tesseract4android-4.9.0.aar
  AAR sha256 bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a . classes.jar and jni/arm64-v8a/*.so are taken from it unchanged.
- tessdata_fast tag 4.1.0 (Apache-2.0): eng.traineddata sha256 7d4322bd..., hin.traineddata sha256 4c73ffc5...
- The AAR has no INTERNET permission; the arm64 libraries link only libc, libm, libdl, liblog, libjnigraphics, libz and have no socket/connect/getaddrinfo imports.

## Extracted-file checksums (what the build packs; fetch-ocr.sh checks these too)
5466930812c64924a3bbe02dcc7dbfa4c4ba19eed86dd2ae5ec2a666301ad1a1  tesseract4android-classes.jar
0e751fcd26f2a60e8b87c2da274473c6c2a26352e5a9071033f1f88a93b39308  jni/arm64-v8a/libjpeg.so
00436d8562bc833a22111a1451cf46147f05aecf8a257751e127689a1ee6e3c4  jni/arm64-v8a/libleptonica.so
e70d48e405b56f1df06921c4ebbee0612140a8f2c7b0a2641fbbf6fea53eda4c  jni/arm64-v8a/libpngx.so
bce8dcca1544d9f8708ac126c1e920bfa92481509672d8472470e8c2eebcd43c  jni/arm64-v8a/libtesseract.so
