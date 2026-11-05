# Run 41 (42016072519, sha 12c0dec, v428 harness, focused R/W/K/C/X/L)
11:05-11:18 UTC 2026-11-05. Conclusion "failure" = result file contains one genuine FAIL (script exit 1 by design when FAIL>0). pass=8 fail=1 notrun=5, elapsed 429s.
- R recents PASS (r10 black card, owner-inspected)
- W swipe-away PASS (variant-1 up-fling removed the task, TaskRecord-verified, w11 shows launcher, relaunch clean)
- K check 5 FAIL = APP DEFECT: tab pids 3711+3833 killed and death-verified; SAMPLE sentinel text re-appeared (a11y dump, 8-readback loop) with port_accepted 3->3 (no fresh accept) and no state_restore event. GeckoView session restore re-rendered secure text without the bridge.
- C clipboard NOTRUN (no Copy control responded across 0/txt/-178 variants, skips logged)
- X PASS (files/mozilla clean; 10 AccessibilityNodeInfoDumper lines excluded by provenance, reported in INFO line; raw logcat retained)
- L lock PASS (real pull/edit/push prefs, 0660, device readback lockPriv=true, BiometricPrompt on return, PIN unlocked back to the private tab)
NOTRUN standing: a11y/autofill, hostile-sender, actual-crash format, shipped-default flags.
Full step log in the Actions run; artifact 13410805428.
