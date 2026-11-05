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

## v446 amendment (run 46 readback-blindness root cause + SMALL DECISIVE SCOPE)
Archive analysis of run 46: f_base_tiwari.xml AND f_base_history.json are BOTH 0 bytes at +206s - a launched app
writes prefs, so the run-as readback path was blind for the whole run (fread swallows stderr with 2>/dev/null, which is
why the archive cannot by itself prove it). The "control write never landed" NOTRUN is therefore indistinguishable from
blind readback. Second live hypothesis from source: the control URL passes add()'s scheme gate, but FailGuard.allowAdd
suppresses a URL the engine reported as failed within 15s (FailGuard.kt:14-17; the addr read-back PASS only proves the
urlBox text, not a successful load). site.log was never archived (now it is: cleanup copies it into out/). Bookmark
persistence is UNRESOLVABLE from the run-46 archive: no post-F1 prefs capture exists; only the sheet dismissal is
evidence the tap landed.

v446 changes (all stub-qualified):
- History readback is UI-PRIMARY: the history page renders full entry URLs (InternalDocs.kt:499 secondary text), so the
  harness opens tiwari://history in a normal tab and greps the dump for the fixture marker. run-as fread is now
  corroboration-only and its probe records a real read (prefs byte count), not just an echo.
- Post-restart: SHORTCUT_NEW_TAB (fresh normal tab) BEFORE any readback, then the history page. Verdict: private fixture
  rendered => FAIL (leak); control rendered pre-restart but absent post => FAIL (persistence loss); store file
  corroboration + baseline-entry diff when run-as works; explicit note when skipped.
- Menu-routed samples (F1/F5/F6/F2/F4/F7/F8) now run ONLY under STAGES=FM. tapsheet returns 2 (row absent after bounded
  scrolls => candidate defect FAIL) vs 1 (tap unconfirmed => route not exercised NOTRUN); F2 gained the FRUNAS gate its
  confirm-gate readbacks need (a blind fread previously produced a FALSE FAIL - found by the new runasfail scenario).
- Stub requalification, 10/10 scenarios with the exact expected verdict matrix: happy, control-write-never-lands,
  refusal-missing, pid-unchanged, wrong-clean-output, run-as-unavailable, native-tap-unconfirmed, offscreen-row,
  row-absent, restored-private-tab.

PROPOSED NEXT RUN SCOPE (STAGES=F only, no FM): control visit 30s + F3 UI readback 35s + refusal+private 50s +
restart+readback 60s = 175s reserves + measured overhead ~206s = ~381s worst, ~189s margin under the 570s budget.
Decisive questions it answers: (1) does the normal-history control write land and render (UI proof, run-as corroborated
when available); (2) is the private visit absent while the earlier control renders; (3) does a true cold restart
preserve normal history and baseline entries. If (1) fails again WITH a working UI readback and corroborating probe,
history recording itself becomes the investigation (FailGuard suppression vs async write vs store path).

## v448 amendment (run 47 outcome + adb quoting root cause)
Run 47 (42061489375, a17c4d3): pass=5 fail=1 notrun=6 in 333s. The body-marker/tab-identity/site.log evidence chain
worked: control visit proven loaded (GET 200 + marker + normal tab). The F3 private FAIL was a harness stale-dump read
(no dump between SHORTCUT_PRIVATE_TAB and addrtext) - fixed. ROOT CAUSE of the multi-run "run-as blind" state: adb
space-joins arguments, so every `A shell run-as $PKG sh -c "<payload>"` reached the device as `sh -c cat files/x` (or
`sh -c echo probe`), running the first word with no arguments = empty output. Never a device/run-as limitation. v448
routes all run-as calls through frun() (remote command as ONE adb arg), including stage X's crash-file scans. Baselines
now skip explicitly when run-as is blind. Stub: 11/11 scenarios green on the new plumbing.
ESSENTIAL NEXT GAP: run 47's UI-primary readback showed the control URL ABSENT from the rendered history page (ready-
gated, ~40s) while the store corroboration was blind. The next small run with fixed frun settles it: store+UI both
absent => real app-side recording gap (then investigate FailGuard timing / gen guard / io write with a proposed
TEST_BUILD-only diagnostic log); store present + UI absent => Gecko a11y readback gap, UI path replaced by store+page
dual evidence. No further CI authorized; awaiting main's decision.

## v449 amendment (adb-transport qualification, claim invalidation, real-gate host proof)
1. TRUE-TRANSPORT STUB: stagef-stub.sh's A() now models adb faithfully - every arg after "shell" is space-joined into
   one command line, then tokenized with real sh quoting semantics. The oldstyle scenario PROVES the run 46/47 bug on
   this emulator (multi-arg readback = 0 bytes; frun single-arg = 44 bytes) and all 11 scenario matrices stay green on
   it. The emulator immediately caught a SECOND latent transport bug: `A shell input text "https://x/?a=1&b=2"` reached
   the device as `input text https://x/?a=1` (& = shell background operator; the rest ran as junk commands). Every
   typing path now uses type_in() (remote-single-quoted payload). Affected on-device behavior: F6's linkclean URL has
   two & and would have been typed truncated; navtyped URLs never carried & (query fixture used f= only).
2. INVALIDATED CLAIMS (durable correction): run 41 and run 42 "check 10 PASS (run-as content scan of files/mozilla)" -
   the content-scan clause is INVALID: the space-join bug ran `sh -c grep` = grep with no args = empty output, so
   "holds no SAMPLE text and no tiwari:// addresses" was never actually scanned. INDEPENDENTLY PRESERVED: the same bug
   ran `find` with no args = a FULL app-filesDir tree listing, archived in each run's crashfiles.txt (20 lines); both
   contain ZERO crash/dump/.extra/minidump entries, so "no crash/dump files existed" holds on that independent
   evidence. No other PASS verdict in runlogs 33-47 relied on the helper; F-stage readbacks in runs 46/47 were already
   NOTRUN. Run 42's check 5b PASS is Port-accept-count evidence, not run-as - stands.
3. REAL-GATE HOST PROOF: MainActivity's actual recording gate extracted verbatim to internal recordVisit(tab, url, now)
   (pure refactor, one call-site substitution). RecordVisitTest 5/5: fixture-shaped URL in a normal tab lands in the
   REAL store file via the real FailGuard+LocalHistory path; private tab / tiwari-search handoff / data: URL record
   nothing; engine-error suppression works (15s window INCLUSIVE at the boundary - test initially mis-specified the
   boundary, the gate was right); a just-added entry is dropped by the real onLoadError path; an error for a different
   URL does not suppress. Host suite now 100 tests. CONCLUSION: the recording gate + in-process store round-trip are
   sound; run 47's on-device absence (LocationChange fired, no loaderror, body rendered, entries absent from the
   rendered page) therefore needs the store-file corroboration the quoting bug blinded - not more gate logic.
4. CORRECTED SMALLEST DECISIVE SCOPE (unchanged budget): STAGES=F, no FM - control 30s + UI readback 35s +
   refusal+private 50s + restart+readback 60s = 175s reserves + ~206s overhead = ~381s worst. Now with WORKING store
   corroboration (probe-verified frun, sentinel read states) + fresh-dump private identity + body-load proofs. Verdict
   tree: store+UI both absent => real recording gap (then propose a TEST_BUILD-only hist_add diagnostic log: marker
   host, allow value, gen, post-write file bytes - no content); store present + UI absent => Gecko a11y readback gap,
   UI path downgraded to secondary evidence. No CI/enablement/release authorized by this note.

## v450 CORRECTION + DOM-bytes evidence
CORRECTION to the v449 invalidation note: the run 41/42 crashfiles.txt listings are head -20 TRUNCATED (20 lines, all
under ./cache, alphabetical) - they never reached ./files or ./shared_prefs. The "no crash/dump files existed" clause is
therefore NOT established by them either: run 41 and run 42 check 10 PASS are BOTH FULLY UNPROVEN and are rescinded as
verdicts (both clauses). No independent complete listing exists for those runs. (Self-caught while re-checking the
"complete listing" condition before the next push.)
v450: histui and the post-restart readback now log the served history page's doc_reply bytes per poll - the DOM-side
signal distinguishing "store has entries but the page HTML was built empty" (real page-build/rendering gap) from
"entries baked into HTML but not a11y-exposed" (dump-exposure gap). Per main: store-present+UI-absent is reported as a
REAL user-visible rendering gap, not auto-labeled a11y; FLAG_SECURE blocks our pixel capture by design, so DOM bytes +
store content + dump are the evidence trio.
