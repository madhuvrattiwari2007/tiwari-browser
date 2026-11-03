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
