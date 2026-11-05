# Run 41 (42016072519, sha 12c0dec, v428 harness, focused R/W/K/C/X/L)
11:05-11:18 UTC 2026-11-05. Conclusion "failure" = the script exits 1 when the result file holds a FAIL. pass=8 fail=1 notrun=5, elapsed 429s.

## CORRECTION (2026-11-05, same-day full-log review): the K FAIL was a harness mis-target, NOT an app defect
The first reading ("GeckoView session restore re-rendered secure text without a fresh Port accept") is RETRACTED. The full-log evidence (TIWARI_EVIDENCE in logcat_secure.txt) proves the secure notes page never died:
- 11:16:22.630 UTC: notes Port accepted; ready; doc_reply 702 bytes (notes list incl. fixture sentinel).
- ~11:16:36 UTC: harness killed the only two :tab processes (3711, 3833) and verified death.
- 11:16:49.374 UTC: the notes page itself sent op=leave (pagehide) over that same pre-kill port, 13 s after the kill; port_disconnect_wiped and the passgen accept followed only when the next stage navigated the tab.
A page whose process died cannot send a port message 13 s later; a port whose page-end died disconnects immediately. So the notes page survived the kill, its text legitimately stayed on screen, and "SEEN=1 with port_accepted 3->3" says nothing about session-state restore. No restore happened (no state_restore event, no reconnect, no new accept).
STRONG INFERENCE, NOT YET CONFIRMED BY TARGETED INSTRUMENTATION: the secure extension page does not run in either :tab process; the complete process list at kill time (3607 main, crashhelper, gpu, tab37, tab27) plus the page's survival point to it being hosted in the main app process (non-remote WebExtension). To be confirmed on a future device run (per-process kill/disconnect correlation).
UNTESTED, NOT ESTABLISHED EITHER WAY: whether the app's saved GeckoSession.SessionState for a secure page can contain rendered page text. Run 41 gives no evidence about it. Code reading suggests the secure URL carries only the page name (?p=notes, never data) and that any real page re-run must re-handshake the Port, but SessionState serialization contents are Gecko-internal and unverified here; do not cite this README as proof of what SessionState can or cannot hold.
Harness consequence (fixed in v429): check 5 must prove the secure page actually died (port_disconnect_wiped tied to the kill, or app-process death) before any restore verdict; without that proof the stage is NOTRUN.

## Stage outcomes (corrected reading)
- R recents PASS (r10_recents.png TIWARI card fully black, owner+main pixel inspection).
- W swipe-away PASS (up-fling variant 1 removed the task, TaskRecord-verified; w11_removed.png shows the launcher; relaunch showed no secure text/address and no Port re-accept; no force-stop used).
- K check 5: NO VERDICT (harness killed processes that did not host the secure page; see correction above). The reported FAIL line is superseded by this README.
- C clipboard NOTRUN (no Copy control responded across 0/txt/-178 tap variants; skips logged; c10_passgen.png all-black under FLAG_SECURE as designed).
- X PASS (files/mozilla clean; 10 sentinel logcat lines excluded by AccessibilityNodeInfoDumper provenance, disclosed in an INFO line; raw logcat retained unfiltered).
- L lock PASS on provenance-bound evidence: pull/edit-locally/push prefs with 0660, device readback "lockPriv value=true", BiometricPrompt window focus on return, unlock_title=1, post-PIN privmark present again. l10_lock.png (all black) corroborates unreadability under FLAG_SECURE but is not by itself prompt/unlock proof.
Standing NOTRUN: a11y/autofill (platform design), hostile-sender (host-only), actual-crash format (no crash forced), shipped-default flags (host-only).
Full step log in the Actions run; artifact 13410805428. Raw logs preserved unmodified alongside this corrected interpretation.
