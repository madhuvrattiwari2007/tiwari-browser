Run 42236197690 (v507 f27f052, release tier STAGES=F) - step 14 failure evidence.
SUMMARY pass=2 fail=1 notrun=10: ABORT capture channel unrecoverable.
Key facts: geometry gate PASS (expect 480x800@240 actual 480x800@240); release APK sha256 verified; install+launch PASS.
SystemUI ANR dialog at +83s (tapped Wait). screencap 0 bytes (+107-157s). uiautomator dumps SUCCEEDED at 14:46:39 and 14:47:56 (fetch 111/150ms in logcat), then HUNG 15s -> rc=2 at +178s (14:48:15) and +305s recovery probe.
Background adb logcat stream itself ENDS 14:48:06 (coverage gap over the failure window); logcat_tail.txt and forensic anr/gpu/top files are 0 bytes (guest shell reads empty at +472s: load= mem=).
Harness discards dump stderr (emu-secure.sh dump() >/dev/null 2>&1 || rc=2; rc=2 includes timeout-124 kills).
No "ANR in" trace lines in captured window; traces.txt not pulled (root WAS available).
