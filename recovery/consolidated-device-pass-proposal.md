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
