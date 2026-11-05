# Run 45 - 42039449706 (2026-11-05 13:51-14:01 UTC) - CONSOLIDATED 20-PAGE CHECK 11

sha 6d3cd60 (test-v338), STAGES=P, artifact 13422925106. v434 harness; app bytes IDENTICAL
to run 44 (v432b; zero app-file diff in the push; APK sha256 eb95ef7c... differs from run
44's cc08f70a... only by debug-build nondeterminism, not source).
RESULT: pass=24 fail=0 notrun=4, elapsed 498s of 570 (budget held; no NOTRUN tail).
ALL 20 SECURE_OK PAGES SERVED over the Port on device (API 36, SWWR test config, TEST BUILD):
- sensitive: notes, offline, passgen, tabs
- private-data: history, bookmarks, read_later, closed, sessions, downloads, reminders,
  perms, blocked, homepage, privacy, browsing
- tools: calc, linkclean, qrcode, startsites
Each page: typed tiwari://<address> navigation -> FRESH port_accepted (count 0->19 in order)
-> doc_reply page=<resolved name> (197-5543 bytes, far under the 62,000 budget) -> op=ready
for the same resolved name, bound to that navigation. No wrong-name ready, no missing
doc_reply, leave chain fired on every transition (zero "no leave evidence" notes).
Per-page cycle ~14-15s (measured, better than the 21s model); stage start +183s.
SCOPE LIMITS (unchanged): serving is not 192-action functionality; TEST-BUILD transport
evidence only, not production enablement, not release acceptance. Standing NOTRUNs:
a11y/autofill (documented platform behavior), hostile sender (host-only), real crash
(none forced), shipped release flags (host tests). Est. gross ~$0.15.
