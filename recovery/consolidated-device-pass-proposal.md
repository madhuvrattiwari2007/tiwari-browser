# Consolidated functional device pass - concrete scope proposal (v439, for main authorization)

Status: PROPOSAL ONLY. No CI, no push, no run without main's explicit authorization and a fresh billing-gate read (Overview metered/gross + all 5 Budgets rows incl. Actions "Usage blocked"; push only if gross + conservative estimate < $12.30). Emulator API 36 / SWWR / test config (TIWARI_TEST_SECURE=1); results are test-config evidence, never shipped-default or hardware claims. Caps unchanged: 570s script / 600s outer / 16m step / 25m job, single bounded run, no parallel, no retries.

## Measured budget anchors (from consolidated-pages-run.md + run 45 actuals)
- Fixed overhead: 140s mean, 103-160s spread (11 archived runs).
- Per-page secure-serving identity chain (port_accepted + doc_reply + ready bound): ~18s (run 45: (498-140)/20).
- Screencap + pull: ~2s. One in-page action with state assertion (tap/a11y-verify): ~10-15s depending on page.

## Proposed scope: STAGES=F, one run, all 20 SECURE_OK pages, budget-ordered
Per page, in user-facing priority order (sensitive 4 -> private-data 12 -> tools 4):
1. Trimmed identity re-verify (port_accepted + doc_reply bytes match the exact app bytes under test; skip ready-bound re-measure): ~8s/page. The bytes tested must be recorded in the run log.
2. ONE functional action sample per page with an on-device state/result assertion, chosen from the host-qualified behaviors (v435-v438 classes): e.g. notes: create+listed; offline: save+listed; bookmarks: add+listed; history: row present after visit; read_later: add+listed; downloads: row remove keeps file; reminders/perms/blocked/homepage/privacy/browsing: page-specific safe toggle with pref readback; passgen: generate produces a value and clipboard-write op fires; tabs: open/close via bridge op; calc/linkclean/qrcode/startsites: one interaction each. ~12s/page average.
3. ONE G2 FLAG_SECURE screencap-black capture per page (app-region pixels all-black; identity from logs, never pixels): ~2s/page.

Estimated: 160s worst-case overhead + 20 x (8+12+2)s = 600s -> ~30-60s OVER the 570s script budget in the worst case. Mitigations, in order: (a) tools pages use cheaper samples (~6s, saves ~24s); (b) pages are ordered so any overrun lands on the tail, which reports honest per-page NOTRUN (established rule) rather than a false pass; (c) expected case is 140 + 20x22 = 580s, i.e. ~10-30s of trim via (a) brings the expected case inside budget with the NOTRUN tail as the safety valve.

## Explicitly deferred (does NOT fit this run honestly)
- G3 private-mode non-persistence readbacks per category: each needs a cold app restart (~20s) plus store readbacks. Proposed as a separate small pass (3 highest-risk categories: history, offline, notes; ~3 restarts + readbacks, ~250-300s) to be scoped after Run F lands.
- Dynamic row-family device samples (bm./hist./rl. row actions): host-qualified where done; device sampling can ride a later pass once Run F evidence exists.
- Production enablement, release rebuild, version bump to vc53/Beta 1.9.40: separate decisions for main; nothing in this run changes shipped defaults.

## Remaining blockers
None technical. Authorization + fresh billing gate are the only gates.
