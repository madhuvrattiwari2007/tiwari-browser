# Third-party notices (TIWARI BROWSER, package com.tiwari.browser.one)

Not legal advice. Prepared from build metadata checked on 2026-10-28.

## GeckoView (Mozilla Public License 2.0)
- Artifact: org.mozilla.geckoview:geckoview-arm64-v8a 158.0.20261021001945, used unmodified as published on maven.mozilla.org.
- Maven POM license: Mozilla Public License, v. 2.0 (http://mozilla.org/MPL/2.0/).
- Source: the POM scm tag is hg.mozilla.org/releases/mozilla-release rev e4ce606692cd81e6898547e2edd7c552fefcbb04
  (https://hg.mozilla.org/releases/mozilla-release/rev/e4ce606692cd81e6898547e2edd7c552fefcbb04, hg tags FIREFOX-ANDROID_158_0_2_BUILD1 / _RELEASE).
- MPL file-level obligations: keep notices, and make source of any modified MPL files available to recipients. We modify none.

## uBlock Origin (GNU GPL v3 only)
- Version 1.75.0, downloaded at runtime from addons.mozilla.org (file 5034826) and not bundled in the APK. AMO lists its license as GPL-3.0-only.
- Source: https://github.com/gorhill/uBlock . License: https://raw.githubusercontent.com/gorhill/uBlock/master/LICENSE.txt

## Libraries in the app (from Maven POM metadata)
- AndroidX (appcompat, core, fragment, lifecycle, media3, swiperefreshlayout and others), Guava, Kotlin stdlib, kotlinx, JetBrains annotations, JSpecify: Apache License 2.0.
- Google Play Services (base, basement, fido, tasks): POM lists the Android Software Development Kit License.
- Full texts: https://www.apache.org/licenses/LICENSE-2.0 , https://www.mozilla.org/en-US/MPL/2.0/ , https://www.gnu.org/licenses/gpl-3.0.txt

## Not yet done
- Full license texts are linked, not bundled in the app.
- uBlock xpi not compared byte-for-byte with the GitHub release.

## Full texts shipped inside the app (Settings > open-source licenses row; files in browser/src/main/assets/licenses/)
- MPL-2.0.txt (https://www.mozilla.org/media/MPL/2.0/index.815ca599c9df.txt), Apache-2.0.txt (https://www.apache.org/licenses/LICENSE-2.0.txt).
- Android-SDK-License.txt: copy of https://developer.android.com/studio/terms. The four Google Play Services POMs name this license.
  Play Services arrives only through GeckoView (play-services-fido 21.3.1, used for WebAuthn, pulls base, basement, tasks).
  UNRESOLVED: I did not decide whether its redistribution clauses apply to these runtime libraries. Needs a human/legal read before any distribution.
- Google-Play-Services-third-party-notices.txt: the third_party_licenses.txt that ships inside the play-services-fido AAR (the AAR's own notices).
- NOTICE.txt: this file.
- GPL v3 text is not bundled because uBlock Origin is not part of the APK. Link: https://www.gnu.org/licenses/gpl-3.0.txt

## Text from this screen (on-device OCR) - added in v211
- Tesseract4Android 4.9.0 (Apache License 2.0), AAR from https://jitpack.io/cz/adaptech/tesseract4android/tesseract4android/4.9.0/ , sha256 bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a . Only its classes.jar and the arm64-v8a libraries are used, unmodified.
- It bundles (per its README): Tesseract OCR 5.5.1 (Apache-2.0), Leptonica 1.85.0 (https://github.com/DanBloomberg/leptonica , its own license), libjpeg v9f (IJG, http://libjpeg.sourceforge.net/), libpng 1.6.48 (libpng license, http://www.libpng.org/pub/png/libpng.html).
- Models: tessdata_fast tag 4.1.0, eng.traineddata and hin.traineddata (Apache-2.0), https://github.com/tesseract-ocr/tessdata_fast/tree/4.1.0 .
- License texts shipped in the app (Settings > open-source licenses): Leptonica-license.txt (byte-identical to the LICENSE of the Leptonica 1.85.0 tag), libpng-LICENSE.txt (LICENSE of the libpng v1.6.48 tag, https://raw.githubusercontent.com/pnggroup/libpng/v1.6.48/LICENSE), IJG-libjpeg-9f-README.txt (README of jpegsrc.v9f.tar.gz from https://www.ijg.org/files/). Apache-2.0.txt covers Tesseract4Android, Tesseract and the models. Not a legal review.
- This software is based in part on the work of the Independent JPEG Group.
- Texts were compared with the versions named in the AAR README by a reviewer. No legal read was done; this is not legal advice.
