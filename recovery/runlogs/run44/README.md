# Run 44 - 42033436283 (2026-11-05 13:10-13:20 UTC)

sha 83afba6 (test-v338), STAGES=C (LAST C-only run on this harness path), artifact 13418141789.
App bytes: FIRST device run including v432b (SecureBridge.secureWindowOn applied synchronously
in switchTo before setActive/setSession). Harness: v433 dialog-dismiss fix.
ARTIFACT apk sha256=cc08f70afae5c495557d337db23b5afdaa054ee5a4a16831bbf4bd41e20209b7 (debug test build).

RESULT: pass=5 fail=0 notrun=4, elapsed 227s, workflow success.
CHECK 8 (clipboard) PASS - decisive chain in steps.txt:
1. navtyped tiwari://password-generator landed (addr verified, try 1).
2. variant 0 tap 384,768: no op=act in 12s (mis-tap opened length-chooser dialog, as run 43).
3. variant txt tap 100,769: no op=act (modal still covering).
4. +217s modal dialog detected (alertTitle/parentPanel); BACK x1; +222s intended page nodes
   verified back (url node / WebView present) - v433 fix worked on device exactly as stubbed.
5. variant -178 tap 384,590 (dump-node centre shifted by measured a11y/drawn drift):
   op=act after ~2s -> clipboard_write sensitive=true chars=16 -> readback match=true.
ROOT CAUSE (now device-confirmed): a11y dump bounds sit ~178px below drawn position on this
config; drawn-position taps land on the length row and open the modal; -178 corrected tap hits Copy.
c10_passgen.png: app window region fully black (rows 0-1200 max pixel 0); only system nav strip
(1200-1280) faint (max 102) - FLAG_SECURE blacking corroborated on v432b bytes. Corroboration,
not a verdict. API 36 SWWR test config; not shipped-default or hardware proof.
NOTRUN (4) unchanged in nature: a11y/autofill (documented platform behavior), 3b hostile sender
(host-tested only), real crash (none forced), shipped release flags (host tests only).
Est. gross cost ~$0.05-0.08 (227s ubuntu + emulator minutes); next billing gate re-reads gross.
