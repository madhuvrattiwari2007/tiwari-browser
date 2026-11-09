# Isolated test APK - run 42572151396 (Build APKs #55), 2026-11-09
- Branch: ci-unittest-v338 @ 14399aa (test-only branch; label fix e6c6c49 + fetch-retry 14399aa on top of b9ebe16; mainline app source unchanged at b444655+d8fc690)
- mode=apk, TIWARI_TEST_SECURE=1, arm64 debug APK, standard Android debug cert (V2)
- Artifact: id 13654150780, name browser-debug-testapk, file browser-debug.apk
- sha256: 749819083f8db5f4c3890f214f417fb88b35d28442b304cc3130dc7fe4ac2f92
- size: 113602353 bytes
- Badging: package com.tiwari.browser.one.diag, versionCode 53, versionName "Beta 1.9.40-test",
  application-label "Tiwari Browser", launcher label "Tiwari", debuggable, minSdk 26, targetSdk 36,
  FileProvider authority com.tiwari.browser.one.diag.files (distinct from release com.tiwari.browser.one.files)
- Isolation: separate applicationId = installs beside the user's existing browser, own data dir, no uninstall/overwrite of his app.
- Prior runs: #53 (42570064355) and #54 (42570555641) failed on transient vendor-host 504 in the OCR fetch (raw.githubusercontent.com); #55 with bounded retry succeeded. No code faults.
- Delivery: Drive upload blocked mechanically (tools upload cap 26214400 bytes; cloud-browser staging same cap; file is 113602353). Delivered as DRAFT release asset (owner-only, private repo): release id 438805226 tag v1.9.40-test-diag, asset id 726479240, round-trip sha256 verified identical.
  https://github.com/madhuvrattiwari2007/tiwari-browser/releases/download/untagged-242b6ee016b133704323/Tiwari-Browser-Beta-1.9.40-test-diag-vc53.apk
