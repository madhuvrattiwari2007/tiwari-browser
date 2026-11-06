# CUR7 - run 42176679068 - v492 harness (test-v338 @ 70f3a5d) - 2026-11-06 12:17-12:35 IST (~06:47-06:58 UTC)

## Verdict: SUMMARY pass=7 fail=0 notrun=5, elapsed=325s. Workflow conclusion: success.
APK: browser-debug.apk sha256=7d14ded387d3f8c3de64491e72f26a0515e401cc67642ba6854e35c509ff5899 (TEST_BUILD debug, API36 SWWR). Scope executed exactly as approved: STAGES=F, EXT_ONLY=1, FMSUB unset ("FILTERED to: F"; zero "requested via FMSUB" lines; zero "produced NO begin" lines). logcat FATAL/ANR count 0.
pass=7: install, launch, build identity, ext, F3 control, F3 readback, F refusal. notrun=5: F3 nonpersistence + standing check7/3b/10/release-flags.

## F3 legs - full causal chains (steps.txt)
1. F3 control PASS (+142s): fixture GET in site.log; addr=fixture URL; private_indicator=no; body_marker=1 (PRIVMARK-SAMPLE in page CONTENT, not just urlBox).
2. F3 readback PASS (+172s): histui identity-guarded scroll found the control row at scroll 1; run-as corroboration AGREES (control in f_pre_history.json, read=ok).
3. F refusal PASS: private identity proven app-side (FRESH priv=true pagestops 0->2 across THIS intent); tiwari://history probe produced fresh secure_private_refused page=history with NO fresh ready (refusal measured on the cur.priv branch). navtyped read-back showed [Private tab] (native bar hidden by design) - refusal verdict rests on the event evidence, not the read-back; nv_fail.png/xml preserved.
4. F3 private fixture: rendered (marker present) with FRESH lineage (priv=true pagestops 3->4 across THIS load) at +249s - feeds the nonpersistence gate; no standalone verdict line by design.
5. F3 nonpersistence NOTRUN: TRUE cold restart (pid 2543 -> 4132); fresh normal tab opened; post-restart navtyped(tiwari://history) FAILED 3 attempts (addr read-back empty on the post-restart start page - harness navigation limitation, nv_fail.png + nv_fail_ui.xml preserved); no fresh ready (page_rendered=0); identity-guarded scroll STOPPED at swipe 0 (lostpage - correctly refused to scroll an unidentified page). STORE corroboration (read=ok): control present, private ABSENT, baseline_missing=0/0 - consistent with intended behavior, but UI absence is unproven by design, so NOTRUN, not PASS and NOT an app failure.

## F3 status after CUR7
Control/readback/refusal green on current bytes with strong chains; private-visit lineage proven; ONLY the
post-restart UI readback leg remains unreached (post-restart harness navigation could not land
tiwari://history in the fresh normal tab within 3 attempts). F3 is still not all-green. No app-defect
evidence anywhere in the chain; the one gap is a post-restart harness navigation limitation.
