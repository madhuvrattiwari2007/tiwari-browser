# Release-tier per-check-site NOTRUN sweep (inventory + guard design, 2026-11-06)

SCOPE: stage F of tools/emu-secure.sh on RELEASE bytes (DIAG=0, badging-derived). Rule (standing):
absent diagnostics never become PASS and never false-FAIL; silence in a diagnostic-enabled build stays a fault.
DIAG=0 means TIWARI_EVIDENCE silent BY BUILD DESIGN (Cfg.TEST_BUILD = DEBUG && TEST_SECURE), so every
ev()/evp()/evlast()/waitev read returns empty/zero and every waitev times out.

METHOD: two static scans over stage F (lines 264-995) on the v496 tree (backup commit 23ef4b8):
 A) block scan: bad() verdicts dominated by an evidence-consuming if/elif condition -> 26 sites, ALL OPEN
    (no DIAG guard anywhere except the prelims branch at :257-263 and the histui_rel branch at :956).
 B) one-liner scan: verdict lines that themselves consume evidence (&& ok || bad shapes the block scan
    cannot see) -> 20 sites (overlapping set; includes check 1 ext_installed at :264, check 3/4, 9a,
    pixel A/B, seed gates).
 C) false-PASS scan: ok() sites reachable when all counts are zero -> 2 sites, both equality-to-baseline
    (0==0 true on release):
    - L440 check 3b (stale session): ok requires ev port_accepted == $AC0 AND ev msg_ok == $MO0.
    - L454 check 3b (private tab):  ok requires ev port_accepted == $AC1 AND no moz-extension in dump.
    Both are currently UNREACHABLE on release bytes because their dominating waitev("port_refused" /
    "secure_private_refused") cannot succeed with evidence silent - but that safety is incidental, not
    structural; the guards below make it explicit.

UNIQUE CHECKS AFFECTED (by name): check 1 (ext_installed), check 3/4 (port ready), check 3b stale,
check 3b private, check 9a (leave/wipe), port drop/reconnect, check 11 (fbind chain), check 6/7 recents
secure_flag, fullscreen enter/restore, clipboard write, bytecap, paging, F3 refusal (secure_private_refused
page=history at :987), notes/tabs ready-gated UI blocks (:507-520, :541, :559-599), pixel A/B seed/banner
(PIXEL=1 only), stage-F3 refusal refusal chain.

GUARD DESIGN (to implement as v497, local-first):
1. badt(): tier-aware verdict fn - DIAG=0 records nr("<msg> [release tier: diagnostic evidence unavailable
   by build design]"), DIAG=1 records bad(<msg>). Applied at every scan-A/B bad() site.
2. Baseline-equality ok sites (L440/L454): precondition the whole 3b block on DIAG=1 for the evidence
   verdicts; on DIAG=0 record nr for the evidence legs AND run the UI-only refusal verdict (see 3).
3. UI-ONLY RELEASE DEGRADATION (candidate, needs its own qualification): check 3b private and the F3
   refusal leg keep a release-runnable verdict WITHOUT evidence lines: after typing the secure address in a
   private tab, a FRESH dump's native address read-back must NOT show the secure address and no
   moz-extension URL may appear (CUR9 refusal leg read addr=[Private tab] from the native bar - that path
   is a11y-based, not evidence-based, and works on release bytes). Absence-only verdicts stay banned: the
   read-back is the positive signal. The app's refusal path logs secure_private_refused and shows NO toast
   (MainActivity.kt:3556, source-verified) - the earlier toast-capture idea is dropped for this route.
4. Blocks gated by navtyped && waitev(ready) (:507, :515, :559, :580): on DIAG=0 the waitev half is
   skipped and the block gates on navtyped success + a FRESH-dump positive marker of the target page
   (history/tabs pages render natively; their markers exist in preserved dumps). Each such degradation is
   listed in the implementation diff; no silent skips - every skipped evidence leg records nr.
5. histui vs histui_rel call-site branching (:956 pattern) extends to the remaining evidence-gated history
   readbacks.
6. stagef-stub gains a release-world scenario (DIAG=0): asserts zero bad() from evidence-silent conditions,
   nr recorded for every degraded check, and NO ok from any evidence-dependent condition.

STATUS: inventory complete; implementation NOT started. No device claims here; static analysis of the
harness only. F3 nonpersistence remains NOTRUN (CUR10 in flight on the v496 tree).
