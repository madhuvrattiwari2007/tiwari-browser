# Release acceptance inventory (2026-11-06, post-CUR10 + v497)
Scope rule: F3-nonpersistence debug closure (CUR10) is distinct from release/private-recents/API-spread
acceptance. The four structural NOTRUNs are never counted as passes.

## 1. Debug-tier status (current harness, test build)
- F stage: F1-F8 all have full-chain PASS on the current harness (F3 nonpersistence closed by CUR10
  run 42189393468; control/readback/refusal CUR9+CUR10; F1/F4 CUR6; F2/F5 CUR5; F6 CUR3; F7 x2; F8 owner-verified).
- Structural NOTRUNs (unchanged, never passes): check 7 (a11y reads secure text by platform design -
  documented behavior), check 3b hostile-sender (host-tested only), check 10 forced-crash artifact,
  shipped release default flags (host tests only).
- Other stages (R 6/7, W 9c, K 5, A2 5b, C 8, X 10, L lock): historical PASSes predate current bytes;
  the consolidated final run must re-qualify ALL stages on the FINAL bytes (MODE note in every focused run).

## 2. What a release-device run CAN establish (v497 guards applied)
- PASS-capable: build identity from APK badging + offline signer pin (13/13 verify-release-apk.sh);
  install/launch/ready-gate; check 12 F3 control (site.log + rendered marker + tab identity - all
  harness/UI-side); F3 readback via histui_rel; FM samples whose verdicts are purely UI/menu-driven;
  F8 capture facts (screenshots for owner pixel inspection, never a pixel PASS from the script).
- NOTRUN on release bytes (by design, v497 records them explicitly, never FAIL/PASS):
  every TIWARI_EVIDENCE-line check (35 badt sites); refusal legs (private context + submitted-navigation
  + tied-fresh-outcome cannot all be established without evidence lines; the app's PrivateRefused path
  has NO user-visible outcome signal, source MainActivity.kt:3556); F3 nonpersistence fresh-ready gate;
  store corroboration (run-as impossible on release -> UNKNOWN, never "empty").
- Open design item: histui_rel is stub-qualified only; first release run qualifies it on device.

## 3. Remaining acceptance work, in order
 a. Consolidated ALL-stage re-qualification on final bytes (debug tier): F+FM ~= 825s > 570s cap ->
    needs the split shape (pending main decision): e.g. two runs (F / FM) or three (F / FM-a / FM-b).
 b. Release-device run(s) on the signed release APK (vc53, sha256 93400feb405f...): scope (2).
 c. API-spread Android 8-17 (not started; matrix + image availability research pending).
 d. Private-recents acceptance (check 6/7 class) on release bytes: screenshot capture works, the
    secure_flag evidence half stays NOTRUN.
 e. Release-gate: user-verbatim rule - APK only when ALL tests pass; NOTRUN is not a pass. Whether the
    release-tier structural NOTRUNs block delivery is MAIN's adjudication, not this agent's.

## 4. Bounded run scope/cost for (b) - proposal, authorization is main's
- Workflow: emulator-secure.yml on a release-APK input (APK_PATH to the signed release artifact);
  STAGES=F / EXT_ONLY=1 / FMSUB absent; EMU_BUDGET 570; estimated cost $0.10 (bounded by the same cap);
  billing gate: gross + $2 headroom + $0.10 < $12.30, re-read fresh at push time; all 5 budgets verified
  Usage-blocked at launch. One bounded run per authorization; no automatic second run.
