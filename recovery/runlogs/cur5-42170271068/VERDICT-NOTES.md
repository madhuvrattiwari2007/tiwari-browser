# CUR5 - run 42170271068 - v490 harness (test-v338 @ c41530c) - 2026-11-06 11:15-11:29 IST (05:44-05:59 UTC)

## Verdict: BOTH confirm legs CLOSED. SUMMARY pass=6 fail=0 notrun=9. Workflow conclusion: success.
APK: browser-debug.apk sha256=8a074c76dcde02d3aa3cbb769506f8798680c73127b183fe1390371c51ca4516 (result-secure.txt ARTIFACT line). TEST_BUILD debug config, API 36 emulator, SWWR.

## F5 PASS (offline delete confirm) - positive evidence chain
- Save stored real page text (marker_files=2); store readbacks 2 -> 2 -> 0.
- Ask tap ack: geo=16,404,368,455 ev=192,430 sr=1 (IDENTICAL to CUR3/CUR4 ask identity).
- Confirm: full-label exact selector "=Delete this offline copy? The original page and Read later are not affected." grounded at 384,978; the exact text node is present in tapact_Deletethisofflinecopy..._act.xml; confirm ack geo=16,363,368,455 ev=192,398 sr=1.
- Ask removed NOTHING (store stayed 2); confirm deleted it (0).

## F2 PASS (note delete confirm) - positive evidence chain
- Row dispatch ack geo=16,444,368,513 ev=192,460 sr=1 (IDENTICAL to CUR3/CUR4 row identity); editor identity confirmed (f2_edit_1..3.xml).
- Ask ack geo=16,250,368,301 ev=192,277 sr=1; store unchanged after ask.
- Confirm: full-label exact "=Delete this note?" grounded at 384,465; exact text node present in tapact_Deletethisnote_notes_act.xml; confirm ack geo=16,118,368,187 ev=192,144 sr=1.
- List absence: scrolfind EXHAUSTED at swipe 2 (top+bottom stable, all rows visited) + store empty.

## Harness behavior notes
- v490 full-label exact selectors worked on device; zero-length *_why.txt = grounded first attempt (why files record only retries/failures).
- All 7 tapact acks sr=1; no FAIL lines; logcat FATAL/ANR count 0.
- CUR4's "confirm row ABSENT" false-fail class (partial exact label + stub masking) is fixed and did not recur.

## Scope/caveats
- FMSUB=F5,F2 exact; F1/F4/F6/F7/F8 keep prior verdicts (NOT re-qualified this run). check 7 (a11y/autofill), 3b, crash-format, release-default flags NOTRUN as documented.
- Host suite (340 classes/1243 tests) and shell harness counts remain SEPARATE.
- Gate at push: gross $5.74 metered, $0.00 net billed, all 5 budgets $0.00/$0.00 Usage blocked. Cost = included allowance only; final billed cost posts later.

## F8 owner pixel inspection (owner agent, 2026-11-06 11:33 IST) - VERDICT: PASS (FLAG_SECURE confirmed)
Pixel-inspected 4 sensitive-page captures: f_notes_page.png + f_offline_page.png (CUR5, sha c41530c, current bytes) and f_passgen_page.png + f_tabs_page.png (run53, sha 8a1f872, stale app bytes).
Method: direct visual inspection of the CUR5 notes capture (fully black except the system navigation bar: back/home/recents glyphs) + pixel statistics for all four: 768x1280, per-channel extrema (0,102), exactly 2454/983040 non-black(>8) pixels each (0.25%) - identical stats across all four, consistent with nav-bar-only nonblack content. No page text, controls, or WebView content visible in any capture.
Caveat: passgen/tabs captures are on stale app bytes (8a1f872); re-capture all four on the final consolidated run.
