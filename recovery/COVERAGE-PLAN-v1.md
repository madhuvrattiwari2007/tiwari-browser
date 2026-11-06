# Coverage plan v1 (2026-11-06) - bounded slices, reuse-by-identity, release NOTRUN disposition, API spread

## A. Recommended bounded split (each slice tied to uncovered behavior)
- D1 (debug v497 tree, EXT stages R/W/K/A2/C/X/L, EXT_ONLY=0 baseline mode, est ~450s / $0.10):
  recents 6/7, swipe-away 9c, kill 5, app-kill 5b, clipboard 8, storage/log scan 10, lock 8. These have
  NO results on the v49x harness generation (v491-v497 rewrote navigation/readback); historical runs are
  NOT reusable by source/test identity. F excluded here (just re-qualified).
- D2 (debug v497 tree, STAGES=F,FM with FMSUB=all-7 + F chain, F and FM as ONE run EXCEEDS the cap
  (479+500s) -> D2 is FM-only, est ~500s / $0.10): F1/F4 (CUR6 bytes), F2/F5 (CUR5), F6 (CUR3), F7/F8 all
  predate v491-v497 harness changes -> rerun on the current harness.
- F-stage debug reuse question: CUR10 ran v496. v497 touches DIAG=1 behavior only via (a) badt==bad
  identity, (b) waitev unchanged on DIAG=1, (c) navtyped hint-mode (stub-verified equivalent for the
  start-page fixture: same single EditText hit). RECOMMEND not claiming reuse-by-identity anyway:
  D2's FM run is cheap insurance and the harness changed; F itself needs no rerun if main accepts the
  no-op argument, otherwise fold F into D2 as a third run (est $0.10).
- R1 (release signed bytes vc53 sha256 93400feb..., STAGES=F / EXT_ONLY=1, 570s, $0.10): establishes the
  release PASS-capable set (B below) and qualifies histui_rel on device for the first time.
- R2 (release signed bytes, STAGES=F,FM FMSUB=all, ~500s, $0.10): release FM samples after R1 qualifies
  the release navigation/readback base.
- M4 (API spread, after R1): F-scope at API 26 / 29 / 33 (36 is the CUR baseline), one run each, $0.10
  each. Each level exercises source-verified divergent branches (D below).

## B. Release-tier NOTRUN disposition (debug-only instrumentation vs behavior not established)
1. Evidence-line checks (35 badt sites): DEBUG-ONLY instrumentation. On release they are inapplicable;
   the underlying behaviors are covered where an independent path exists: refusal (see 3), wipe/recents
   (screenshot capture + UI), port lifecycle (host tests: BridgeGateTest + 1243-test suite), clipboard
   write (readback is evidence-only -> NO independent path: release clipboard verdict = F4 UI activation
   + NOTRUN readback).
2. Store corroboration (run-as): INAPPLICABLE on release (not debuggable). No independent path. Verdict
   chains already record UNKNOWN, never empty-store proof.
3. Refusal legs (3b private, F refusal): behavior NOT YET ESTABLISHED on release. Main's 3-leg rule
   (identified private context + proven submission + tied fresh outcome) cannot be met: private-context
   a11y identity is disproven (run49/50), and the PrivateRefused path has no user-visible outcome signal
   (MainActivity.kt:3556). FEASIBLE independent path: none on current bytes. A future TEST_BUILD-free
   minimal signal (e.g. a release-safe generic "page not opened" UI state) would be an APP change and is
   out of harness scope. Stays NOTRUN.
4. F3 nonpersistence on release: behavior ESTABLISHABLE - see C.
5. F8 capture: screenshots establish capture FACTS; the all-black verdict remains owner pixel inspection.

## C. Nonpersistence-on-release reconciliation (no fixed delay, no generic absence)
The fresh-ready gate (waitev msg_ok ready page=history) is debug-only. Release readiness =
POSITIVE RENDERED IDENTITY: a fresh dump showing the history page's own chrome (the tiwari://history
address + page controls) AFTER the post-restart navigation, followed by the existing identity-guarded
bounded scroll with stability-exhaustion. This is the same standard histui_rel already uses for the
readback (address-acknowledged page + per-scroll identity re-check + md5-stability exhaustion); readiness
is proven by rendered identity and scroll stability, never by a timer. Implementation (v498, local-first):
in the F3 nonpersistence chain, DIAG-branch the HR gate: DIAG=1 keeps waitev(fresh ready); DIAG=0 sets
HR=1 only from a fresh dump positively matching the history-page identity, else HR=0 -> nr. The verdict
chain then runs on CPU/CNU (UI) with store UNKNOWN. Stub: relworld gains a nonpersistence-PASS variant
(assert the release path can PASS with positive UI evidence) and a no-identity variant (assert nr).

## D. API spread - source-backed targets and hard gaps
Source: minSdk 26, targetSdk 36, compileSdk 37 (browser/build.gradle.kts:5,14). VERSION_CODES branches in
app code: >=26 PiP floor (MainActivity:1526); <29 legacy storage permission (:532); >=29 storage/download
paths (:3608, :3639); >=33 typed parcelable (:161), recents TaskDescription (:208), notification-permission
ask (:1261), clipboard IS_SENSITIVE (:3373 - the F4 clipboard behavior). No branches at 27/28/30/31/32/34/35.
- Targets with distinct coverage: 26 (min edge: legacy storage permission, no IS_SENSITIVE, PiP floor),
  29 (storage-path threshold), 33 (notif ask + IS_SENSITIVE + recents label), 36 (current baseline).
- Hard gaps: API <26 cannot install (minSdk 26) - "Android 8-17" below 8.0 is untestable by definition;
  Android 17/API 37: compileSdk is build-time only. VERIFIED INVENTORY (Google sys-img catalogs fetched 2026-11-06 14:49 IST): google_apis x86_64 images exist for API 21-26 and 28-36 (26/29/33/36 all present); NO API 37 image appears in either the google_apis or the default-target catalog. That is an inventory finding, not a proof that no image exists anywhere (vendor images, previews or future releases are outside it). Android 8-16 runtime compatibility = testable scope (26..36); Android 17 stays UNVERIFIED - no Android 8-17 claim while 37 has no qualified run. API 27/28/30/31/32/34/35
  add no app-code branch coverage (framework-behavior differences only; optional second-tier).
- Feasibility: android-emulator-runner's action.yml places no enumerated restriction on api-level (any
  Google-published x86_64 system image); the workflow already boots 36. Residual risk: API 26 image boot
  with SWWR + GeckoView is UNQUALIFIED until the first matrix slice runs.

## E. Totals/caps
D1+D2+R1+R2 = 4 bounded runs, each <=570s, est $0.10 each = $0.40. M4 adds $0.30. Grand total est $0.70
across 7 runs. Every push re-reads the billing gate fresh (gross + $2 + $0.10 < $12.30) and re-verifies
the 5 Usage-blocked budgets. One bounded run per authorization, no automatic second runs.
