# Remaining gates before the release pipeline (updated at head v323 884d5c44)
Done (host tests / Chrome-headless fixtures only): 36 of 40 listed pages in-tab (derived from InternalPages.listed vs InternalDocs.DONE); secure builders for notes/offline/passgen/tabs host-tested but route OFF; real-builder renders EN/HI/dark at 320-360 for most pages; link-cleaner/auto-clean/reminders/download-rules host tests.
Open:
1. Secure route (SECURE_PAGES=false): needs device-side checks (moz-extension loadUri, session form data, FLAG_SECURE effect, Port in GeckoView 158, lock prompt, refresh delivery, clipboard). Until passed, 4 pages stay native; no "37 converted" claim.
2. Android 8-17 compatibility: no run (paid-CI billing unverified, no dispatch). A free deterministic smoke is not defined. Report only what was actually tested.
3. Host suite at v323: 310 classes (rebuilt from class declarations, not file names; the file-name list under-counted), 1044 tests, 0 failures/errors/skipped, plus FixtureDumpTest 4/4 separately. Ran as several Gradle JVMs, not one combined JVM. Host only, not device/Gecko. Combined-JVM leak fixed in v305 (test-side).
4. Release build: versionCode 52 / Beta 1.9.39 set at v323, universal ABI, signer 10fb7ada... from vault keystore, APK verification (size, signer, minSdk 26, ABIs, OCR present). Not started.
5. Visuals not covered: Gecko/phone rendering, completed/in-progress download rows, dark+320 for some pages, hi for populated sessions.
6. In-tab Secure DNS chooser added on the Privacy page (same options/default Off; status describes the app setting, not Android Private DNS; engine effect unverified). Password-leak check stays native-only.
7. Owner bio polish wording open (plain 5 lines shipped); photo relative path device-unverified.
8. 50-60 pages / 70 features: currently 40 listed; count is main's. More new tools only if real and distinct.
9. Diagnostics: design only (DESIGN-diagnostics-optin.md), not enabled.
10. Phone-model sharing (InstallInfo) is unavailable/inert in the candidate and in the delivered .38b: BuildConfig.API_KEY is empty (no AIza key in either APK's dex). Observed baseline only; intent not established; no key provisioned or activated. Excluded from finished feature counts.
11. Candidate APK vc52 (universal, signer 10fb7ada, minSdk 26, 3 ABIs, OCR) built and verified locally at v325; never installed or run; not delivered.

12. (v332) Typed-input and private-data pages are gated out of tabs (Cfg.IN_TAB_USER_INPUT=false): 12 open the phone screen, 4 show an explanation; 40 listed / 24 open in a tab / 20 working in-tab / 36 if the flag were on. The vc52 APK (built at v323) is STALE and must not be delivered. Secure route now also serves these pages (InternalDocs.secureServes), still OFF (Cfg.SECURE_PAGES=false); device checks in recovery/DEVICE-CHECKS-secure-transport.md, none run.
13. Host suite at v332 (recovery/SUITE-MANIFEST-v332.json): 311 classes by declaration, 1050 tests, 0 failures/errors/skipped, 16 separate Gradle invocations (not one JVM), Robolectric sdk 34; FixtureDumpTest run separately; helpers FakeHist, RefusalFlow excluded. Host only.

## Refresh at v346 (a5119db4 zip commit). Supersedes the stale head notes above where they differ.
Shipped in source vs test-only (no item is device-verified):
- App source (would ship in a release build; NOT in any delivered APK, NOT on test-v338 beyond d2f81d3a): PortPaging (62,000-byte cap, MAX_BLOCKS=40 blocks per page, key-numeric item grouping, split-group pieces share one item number), notes page one tappable row per note, FullscreenOrientation wiring, TestEvidence logging (test build only).
- Test-only: Cfg.SECURE_PAGES true only in a debug build with TIWARI_TEST_SECURE=1 (stays false in release/normal debug), tools/emu-secure.sh, stub tests, workflow emulator-secure.yml.
- Host suite at v346: 315 classes, 1073 tests, 0 failures/errors/skipped, 16 Gradle invocations, Robolectric sdk 34. Host only.
Open (unchanged by tests): secure route 10 device checks NOTRUN (run 2 invalid: wrong package id, all NOTRUN); rename dialog; DNS engine effect; clear-on-start lifecycle; Android 8-17 smoke; orientation on a device (NOT device-verified at all: run 1 failed in the build, run 2 never launched the app, so no runtime check ran. The emulator script EXPECTS the -1 initial orientation after exit; restoring a non-default prior state is host-tested only); paging past 62 KB and Port drop on device.
Paging correctness gaps: grouping is a numeric-key heuristic (not builder model); Rows have no key; tabs handles/gids, history, downloads, sessions, closed not tested through real builders; no real paged real-builder visual.
Builds: no release APK rebuilt after v323 vc52 (stale, never to deliver). Last delivered draft remains 1.9.38b (431255948). Counts of pages/features belong to main; 50-60/70 gap open.
Third emulator run needs a new user yes; not pushed.

## Refresh at v354 (f693bc9c zip commit). Supersedes the v346 paging lines above.
- Paging (app source, host-tested only): explicit builder markers B.Gs/B.Ge (no key guessing); counts are marked entries only, controls-only pages show "Page p of N"; 62,000-byte cap; MAX_BLOCKS=40 blocks per page (blocks, not items); oversized groups split with continuation item numbers; tab cards split, thumbnails dropped, giant text shortened, giant key gives an explicit notice.
- Real-builder host tests (synthetic): bookmarks 150, read_later 90, reminders 30, history 120, sessions (CORRECTED at v356: the earlier test collapsed to one session; now 20 distinct sessions at the cap = 1 page, expanded confirm stays with its session), notes 120, tabs 400, plus a tap on a page-2 bookmark entry. NOT covered: downloads, offline list, a sessions split across pages, other single-block lists.
- Host suite: 316 classes, 1079 tests, 0 failures/errors/skipped (+1 test at v354 run alone, full-suite not rerun). Clean-tree debug build of the v354 zip (CI-like env) succeeded; APK not installed or run.
- Orientation, the secure route (10 checks), rename dialog, DNS effect, clear-on-start, Android 8-17: NOT device-verified. Third emulator run not authorised or pushed.

## Refresh at v360 (final prepared revision for any future approved run)
- Clean-tree check of tb-source-v360-closed-test.zip (unzipped, fetch-ocr.sh OK, debug build with TIWARI_TEST_SECURE=1 EMU_HOST=10.0.2.2 -PgeckoAbi=x86_64): BUILD SUCCESSFUL. APK 120,644,354 bytes, sha256 789f6d999a320180..., package com.tiwari.browser.one, launchable com.tiwari.browser.MainActivity, versionCode 52, tessdata and x86_64 libs present, TIWARI_EVIDENCE present. Not installed or run.
- Host suite last full: 316 classes / 1084 tests, 0 failures. Host only.
- NOT device-verified: secure route, orientation, rename dialog, DNS effect, clear-on-start, Android 8-17 smoke. All NOTRUN.
- CI: blocked. test-v338 still holds old tree d2f81d3a. A push triggers a run; needs a new user yes naming the run. A new commit must also update the workflow comment.
- Feature/page goal (50-60 pages, 70 features) remains unmet; host-test completion does not change that.

## R1 release-tier run (2026-11-06 14:57 IST)
Authorization: main GO 2026-11-06 14:53 IST - ONE bounded run on the exact signed vc53 APK
(sha256 93400feb405f5a1c9d35790f507d7db46120dab3bf9a0d833a0acd321f768d45, asset 716308606,
bytes re-verified against the pinned value at 14:55 IST before wiring), scope STAGES=F / EXT_ONLY=1 /
FMSUB absent / EMU_BUDGET=570, est $0.10, no automatic second run, release test installation only
(no user delivery, no broader matrix).
Fresh gate read 14:55 IST (cloud browser, settings/billing): posted gross $6.17; 6.17 + 2.00 headroom
+ 0.10 estimate = 8.27 < 12.30 PASS; 5/5 budgets "$0.00 / $0.00 spent, Usage blocked".
Qualified package: v497 (backup c9f3cf5) + v498 (backups 5ab62f1, bbfdc48); battery green (12 scripts +
release-tier + 6 stub scenarios + render-wiring) immediately before this push; snapshot cmp MATCH on all
5 qualified files. The device installs the pinned release bytes (sha256-verified in-workflow, fail closed);
the harness also logs ARTIFACT sha256 at install time for run-side confirmation.
