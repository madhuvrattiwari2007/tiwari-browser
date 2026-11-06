# v496 - identified-screen navigation (CUR7/CUR9 blind-tap class removed)

Root cause chain (CUR9 run 42185719495, evidence recovery/runlogs/cur9-42185719495):
post-restart navtyped found no id/url node, the v493 tray branch's single `dump || true` + grep did not
see the tray (stale/failed dump is the LEADING HYPOTHESIS, unproven - the old branch logged nothing
per-attempt), and the flow fell through to the blind start-page percentage tap on an unverified screen.

Source-grounded facts (MainActivity.updateChrome :1312): on the start page R.id.urlFrame is INVISIBLE
(home or empty url) and plusBtn GONE; invisible subtrees are excluded from uiautomator dumps, so the
start page legitimately has NO id/url node. home.html's search input carries placeholder
"Search or type address" (distinct from the native urlBox hint "Search or enter address", run48 dump).
CUR2's link-cleaner dump proved gecko page content reaches the a11y tree.

v496 changes:
1. navtyped tray branch: 3 bounded dump attempts (rc logged per attempt, nap 2 between), per-try dump
   preserved as out/navtray_tryN_ui.xml, FAIL CLOSED (no tap, next try) when no fresh dump verifies.
2. Blind percentage-coordinate tap REMOVED on every path. The start-page tap fires only when ui.py
   positively finds the start-page search control ("search or type address", field mode) in a FRESH
   dump that has no tray marker and no url node; otherwise UNIDENTIFIED -> no tap, fail closed.
3. ui.py matches hint= attributes in addition to text/content-desc/resource-id (all three code paths).
4. navtyped AW initialized (set -u safety on the fail-closed continue path; found by the stub).
5. navtyped-tray.sh: 5 scenarios - tray, stuck, startpage (asserts tap at dump node bounds + positive-ID
   log), unident (asserts ZERO taps + rc=1 + per-try dumps preserved), delaytray (2 dump failures then
   tray -> recovery). Fixture placeholder corrected to the real home.html wording.

Residual unknown (flagged hypothesis): which a11y attribute gecko assigns the home.html placeholder
(text vs hint vs content-desc). If ui.py misses it on the next authorized run, start-page navigations
fail closed and preserve the real start-page dump (navtray_tryN_ui.xml), grounding the exact identifier.
tabsUrls prefs REJECTED as an identifier: saveTabs is not called on load()/onPause (source-verified),
so prefs can mis-attest the current page.

Local qualification on the v496 tree (this snapshot): navtyped-tray 5/5, stage-filter-audit 0,
release-tier 0, release-tier-f3 0, ready-gate 4/4, stagef-stub 5/5 (happy/nowrite/norefuse/samepid/cleanbad),
stagef-scroll/replay/pr 0, f7-store-count 0, rowflow-glue 0, tapact-glue 0, ui-map ok.
Harness-only claims; no device run yet. F3 nonpersistence remains NOTRUN.
