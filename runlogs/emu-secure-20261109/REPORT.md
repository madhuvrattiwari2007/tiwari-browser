# Emulator secure-route run (2026-11-09, run 42564799962)

- Branch: test-v338 @ bdefaf7 (= b444655 app + d8fc690 test isolation + scope commit). Push-triggered, one bounded run (main GO 2026-11-09 10:26 under standing user grant; fresh billing gate 10:28 PASS).
- Tier: DEBUG test build (TIWARI_TEST_SECURE=1) from current source. NOT release bytes, NOT OneUI, NOT physical device.
- Runner: ubuntu-latest 2 vCPU 7GB, API 36 default x86_64 image (verified attempt 1), swiftshader, 25-min job cap.
- Verdict (out/result-secure.txt, verbatim SUMMARY): pass=4 fail=1 notrun=9, elapsed 417s.
  PASS: install; launch to foreground; build identity evidence (secure_pages=true, in_tab_input=false, session_permissions=false); check 1 built-in extension installed (ext_installed evidence).
  FAIL(ABORT): capture channel unrecoverable after ONE recovery probe -> checks 9c, 5, 5b, 6/7, 8(clipboard), 10, 8(lock), 11, 12 all NOTRUN. No verdict claimed for any of them.
- Wedge anatomy (steps.txt + diag files): app launched (pid +39s), vitals normal +66s (load 4.7/2 vCPU, guest mem 2GB avail); s01_launch screencap hung (exec-out rc=124, device-file retry 0 bytes); onboarding Skip taps WORKED (input channel alive); first uiautomator dump at +190s timed out ("null root node returned by UiTestAutomationBridge"); then EVERY adb shell command hung (logcat, anr ls, dumpsys window/activity/SurfaceFlinger all rc=124, 0 bytes). One permitted recovery probe (kill stale uiautomator clients) did not restore; cleanup logcat also rc=124; lifetime supervisor closed cleanly at 425s within the 570s budget.
- Interpretation (labeled hypothesis, consistent with the Nov6 series' documented pattern): guest graphics/system_server wedge under host software rasterization on 2 vCPUs (screencap/SurfaceFlinger hung FIRST, then UiTestAutomationBridge, then all shell). App process was alive and input-responsive before the wedge; app-vs-emulator causation unproven. Same chronic failure class as the Nov6 series - NOT a new distinct cause, so no automatic retry per standing constraint.
- Cost: ~23 min ubuntu-latest ~ $0.18 gross, included allowance, billed $0; month gross ~$7.06 est, $5 reserve intact.
- Still NOTRUN after this run: secure-route checks 2-10 (except check 1 PASS), rename dialog, DNS engine effect, clear-on-start, Android 8-17 matrix, orientation, OneUI 9 anything, release-tier bytes.
