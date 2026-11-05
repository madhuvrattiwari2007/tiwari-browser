# Bounded functional + nonpersistence device pass - revised scope (v442, for main authorization)

Status: PROPOSAL ONLY. No CI/push/run without main's authorization and a fresh billing-gate read (Overview metered/gross + all 5 Budgets rows incl. Actions "Usage blocked"; push only if gross + conservative estimate < $12.30). Emulator API 36 / SWWR / test config (TIWARI_TEST_SECURE=1). Caps unchanged: 570s script / 600s outer / 16m step / 25m job; one bounded run; no parallel; no retries.

Supersedes the v439 all-20-pages design. Run 45 already established serving of all 20 SECURE_OK pages on the exact app bytes (v432b, unchanged since); this pass does NOT re-serve pages for completeness. Each sample below is bound to its page on the exact bytes by the trimmed identity chain (port_accepted + doc_reply byte match, ~4s/page) immediately before the action - that is what proves the action hit the intended page, not a re-run of the serving suite.

## Samples (8, spanning the behavior/privacy categories, all host-qualified in v435-v441)
| # | Category | Page | Action | Verifiable state outcome |
|---|----------|------|--------|--------------------------|
| 1 | Persistence + row identity | bookmarks | add bookmark in-page, rebuild | new entry listed; store readback matches |
| 2 | Destructive confirm gate | notes | create note; del ask | note still present after ask |
|   |   |   | del ok | note gone from list + store |
| 3 | Non-persistence (decisive G3) | history | private tab: visit page; cold restart app | history store readback EMPTY for the private URL |
| 4 | Sensitive native page | passgen | generate + copy | clipboard-write op in log; non-empty value of chosen length |
| 5 | Private-data page | offline | save page; delete ask/ok | listed after save; gone only after ok |
| 6 | Tools page | linkclean | enter URL with tracking params | cleaned URL shown without the trackers |
| 7 | Store boundary | read_later | add; move-to-bookmarks | read-later empty; bookmarks gained the entry |
| 8 | G2 FLAG_SECURE sample | 4 sensitive pages | screencap each | app-region pixels all-black (identity from logs, never pixels) |

## Conservative budget (measured anchors: overhead 140s mean/160s worst; identity trim ~4s/page; screencap ~2s; in-page action with a11y/state verify ~10-15s; cold restart ~25s)
- Fixed overhead (worst): 160s
- Identity binding: 7 pages x 4s = 28s
- Samples 1,2,5,6,7 (5 x ~15s): 75s
- Sample 4: 10s
- Sample 3 (navigate + cold restart + readback): 40s
- Sample 8 (4 x 2s): 8s
- Total: ~321s conservative; expected ~280s. Comfortably inside 570s with >200s margin; the honest NOTRUN tail covers any residual overrun.

## Explicitly out of scope
No production enablement, no release rebuild, no vc53 bump, no shipped-default or hardware claims, no pixel-based identity. Private-tab navigation in sample 3 uses the harness's existing verified private-open op; refusal/landing judged on fresh gate evidence tied to the attempt.

## Blockers
None technical. Authorization + fresh billing gate only.

## v443 amendment (stage F implemented, main-authorized 2026-11-05 ~20:46 IST)
Corrections and final sample design, now implemented as tools/emu-secure.sh stage F (check 12) + tools/site/flink.html:
- "Sensitive native" relabelled: SENSITIVE={notes,offline,passgen,tabs} are inside SECURE_OK and served by the SAME secure in-tab route; native screens appear only when Cfg.SECURE_PAGES is off (TEST_BUILD-gated, shipped default unchanged). Samples 1-7 all exercise the secure in-tab route; passgen is in-tab too.
- Actual save routes (verified in source): bookmark = native page menu "Add bookmark" (MainActivity:2265, the bookmarks PAGE has no add form); offline = native page menu "Save offline" (2312, offered for any http(s) non-private page); read-later = link long-press menu "Save link for later" (677). The proposal table's "in-page" wording for samples 1/5/7 is corrected accordingly; assertions are unchanged (page listing + store readback).
- G3 strengthened per main: normal-control visit proven in the store PRE-restart; private state MEASURED via the secure_private_refused branch (logged only when cur.priv), which is also the authorized private-history refusal assertion; cold restart verified by pid change; assertions are deltas vs a stage-start baseline (pre-existing entries must survive; only fixture URLs are asserted).
- F6 note: the linkclean input field retains the typed original by design; the assertion targets only the cleaned output node's text.
- Budget: per-sample need() reserves total ~420s + ~160s worst overhead; expected ~455s inside 570s with an honest NOTRUN tail (the earlier 336s was an estimate, as main flagged).
- Local greening for new paths: bash -n clean; ev() regexes verified against run45 archived logcat (doc_reply/msg_ok/clipboard_readback formats); awk prefs extraction and history "u" extraction dry-run on synthetic files; per-sample NOTRUN paths carry exact evidence; no synthetic substitutes.
- Still open: perm.<i> host fixture (bounded fromJson investigation continues); device run awaits push after a fresh billing gate.

## v444 amendment (stub qualification + budget fix, pre-launch)
- Budget corrected: per-sample need() reserves trimmed to 322s total + 160s worst overhead = 482s, inside 570s with ~88s margin. Hard partial-run boundary: chk()/fatal() abort at the 570s script budget with an explicit NOTRUN inventory, and each sample's need() reserve degrades it to its own NOTRUN line first. F7 (store boundary, most fragile: link long-press) and F8 (tabs capture) are the designated optional trim-first samples and run last.
- Entry points are validated as the actual user routes, not described as in-tab forms: the harness taps the native menu ("Add bookmark"/"Save offline") and long-presses the fixture link ("Save link for later"); a missing entrypoint is a FAIL/NOTRUN with dump evidence, never assumed.
- New-path local qualification (tools/test/stagef-stub.sh): the REAL stage F block extracted from emu-secure.sh runs against a stubbed adb/UI world; the stub world implements store/pid/clipboard/page state so the script's own decision logic is exercised end to end. Five scenarios:
  * happy: 9 PASS + INFO(F8), 0 FAIL/NOTRUN.
  * nowrite (control history write never landed): F3 readback NOTRUN + F3 nonpersistence NOTRUN - no false PASS (a URL that never landed is never asserted absent).
  * norefuse (no fresh secure_private_refused): refusal FAIL "cur.priv unproven", F3 nonpersistence NOTRUN.
  * samepid (pid unchanged across restart): F3 nonpersistence FAIL with pid evidence.
  * cleanbad (output node still carries trackers): F6 FAIL.
- Stub limits: this qualifies the HARNESS logic only; device behavior is proven by the authorized run itself. One stub-side bug was found and fixed during qualification (stub's own cleaner, not the harness).

## v445 amendment (run 46 outcome + fixes)
Run 46 (42054777040, d51040c, bytes v432b unchanged): pass=6 fail=2 notrun=11 in 573s. Both FAILs are harness design gaps, not app defects: (a) tapact waits for msg_ok op=act, which only secure in-page controls emit - native menu rows can never satisfy it (fixed: tapsheet verifies by row disappearance, verdict deferred to store readback); (b) "Save offline" sits below the menu sheet's fold and uiautomator only captures visible nodes (fixed: bounded in-sheet scroll while a PopupWindow holds focus). Cascade lesson: a left-open sheet blocked every later navtyped (correct fail-closed refusals); samples now close the sheet on the failure path. F3's guard worked as designed: the control write never landed within ~12s, so NO nonpersistence verdict was emitted. Post-restart the restored current tab can be the private one (its menu lacks the normal-only rows): the harness now opens a fresh normal tab via SHORTCUT_NEW_TAB before menu-routed samples. New: run-as probe gates every readback-dependent sample; reserves 337s + measured overhead ~210s = ~547s worst (<570). Stub qualification: 5/5 scenarios green (happy / failed control write / wrong private state / unchanged pid / wrong output node). OPEN question for the next authorized run: whether the F3 control write lands with polling (up to 24s) - if not, history recording itself is the investigation, not the sample.
