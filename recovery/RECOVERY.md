# Clean-checkout recovery (no secrets in the repo)
1. Clone the private repo, branch rebuild-1.0-source-backup (or unzip the latest tb-source-vNNN zip).
2. Run `recovery/fetch-ocr.sh` : downloads Tesseract4Android 4.9.0 AAR + tessdata_fast 4.1.0, checks the AAR sha256 and every extracted file against recovery/ocr.sha256 (arm64-v8a, armeabi-v7a, x86_64 libs).
3. Toolchain: JDK 17, Gradle 9.8.2, Android SDK platforms android-36/37.2, build-tools 36.0.0/37.0.0. Set sdk.dir in local.properties.
4. Engine: GeckoView omni 158.0.20261021001945 from maven.mozilla.org (default build is universal: arm64-v8a, armeabi-v7a, x86_64). `-PgeckoAbi=x86_64` builds one ABI.
5. Signing: keystore comes from the vault entry "tiwari-beta-1.0-signing-keystore" (env KS_FILE / KS_PASS_FILE at build time only). The signer cert sha256 must stay 10fb7ada3eb7cee25e3b1e21e4245dd4a50328a218be9e266ea1b3fba293eea2.
6. versionCode must be above the last delivered build (51 so far).

## Release build recipe (recreated at v324)
Vault item "tiwari-beta-1.0-signing-keystore" (login, password field) holds JSON {pass, alias, p12b64}. Run `tools vault write-file --key password --name tiwari-beta-1.0-signing-keystore --return-channel none` (tools box; the file shows up under ~/.vault in the workspace), decode p12b64 to /tmp/ks.p12 and pass to /tmp/ks.pass (mode 0600), delete the vault file afterwards, run recovery/relrun.sh (assembleRelease, universal, low-memory, ~2 min), then delete /tmp/ks.*. Verify with apksigner (cert 10fb7ada...), aapt2 badging (versionCode, minSdk 26), unzip -l (3 ABIs, tesseract libs, eng+hin traineddata). Never print the JSON.

## Where the source lives (read this before saying "head")
- The GitHub branch rebuild-1.0-source-backup holds, per version, one COMMIT that adds one source ZIP (tb-source-vNNN-name.zip). The branch's unzipped file tree is OLD and is not the current source. Current source = the newest ZIP (verify: shallow-clone the branch, unzip, diff). "Remote verified <sha>" means that commit is on the branch with its zip, not that the tree is current.
- A GitHub Actions run checks out the tree, so it needs the current source pushed as an unzipped tree on a separate private branch first.
- The signing keystore is only in the vault entry "tiwari-beta-1.0-signing-keystore" (recipe: recovery/relrun.sh). OCR binaries are excluded from the zips; recovery/fetch-ocr.sh rebuilds them.

## Runtime-validation run log
- 2026-11-03 run 41551871714 (workflow "Secure-route runtime validation (test build)", private branch test-v338, tree commit c3ebcea9 + trigger commit 056c06f0, push-triggered because the vault token cannot dispatch): FAILED at the Gradle build step after about 1m44s (job 00:18:15Z to 00:19:55Z). Cause: browser/ocr/tesseract4android-classes.jar missing (OCR vendor files are not in zips or the tree; recovery/fetch-ocr.sh restores them). Emulator never started; nothing was validated. Fix prepared in source (fetch-ocr step), NOT pushed. A second run needs a new user yes.
- User approval for the one run: WhatsApp message "Ha kr le" at 5:47 AM IST, wamid.HBgMOTE5NjQ5MzQ1NTMwFQIAEhggQUM0NzREMzNDNEJENTNGRTYxNDJENUQ3NkQ3QkM3MjEA, replying to the proposal (new private branch + one API 36 run, 30 min cap, about $0.18 included compute, no paid overage).
- Cleanup: the push trigger on test-v338 means any push to that branch starts a run. Do not push to it. Non-triggering cleanup options: delete the branch (deletes do not start runs; ask first), or leave it untouched.
- Run 2: 41553001035 (branch test-v338, commit d2f81d3a, approval wamid.HBgMOTE5NjQ5MzQ1NTMwFQIAEhggQUNDOTdGQjZFQUJENEFFOUNDNzhFQ0E5ODIwODg5NjIA "Chala le" 5:54 AM IST). OCR step + build passed (build 00:28:36-00:31:52Z). Emulator step (API 36, Android 16) started 00:31:52Z, was CANCELLED at the 30-minute job cap 00:57:46Z; artifact secure-evidence-api36 still uploaded (result-secure.txt: pass=5 fail=7 notrun=3). The result is INVALID: my script used package com.tiwari.browser but the app id is com.tiwari.browser.one (activity class stays com.tiwari.browser.MainActivity), so `am start` returned -92 and the app never launched; the 3 PASS checks 2/9b were vacuous. No TIWARI_EVIDENCE lines exist. Script fixed (package ids, launch guard, positive address check) but NOT run. A third run needs new user approval.

## Run 2 reconciliation and script hardening (v341)
- Run 2 (41553001035) timeline UTC: step start 00:31:53, boot done 00:35:11, script 00:35:12-00:40:17 (about 5 min, 900 s timeout not the limiter), then step hung with no output until job cancel 00:57:46. Hang was after the script. Cause unproven (hypothesis: background children holding step pipes).
- tools/emu-secure.sh rewritten: package/activity read from APK via aapt; aborts on boot timeout, launch failure, absent evidence, budget; UI unreadable gives FAIL; PASS needs evidence; exit 1 on any FAIL; setsid/nohup + EXIT trap.
- tools/test-emu-secure.sh with stub adb/aapt: 17 scenarios, all behave as expected. These prove shell control flow only, not runtime.
- Workflow: job timeout 25 min, emulator step 16 min, boot timeout 300 s, script under timeout -k 10 600, upload if always(). Not pushed. Not proven on a runner.

## v343 visual/fixture notes
- Notes page (InternalDocs.kt ~line 689-690): for each note the builder adds a B.Row (title + preview + date, non-interactive) AND a button note.edit.<id> titled with the same title that opens the editor. So one note shows as two blocks by design. It is not a duplicate note. It is redundant UI text that could be tightened (design decision, not changed).
- FixtureDumpTest.dumpPaged{English,Hindi}: real PortPaging output for a 900-row synthetic doc (pages 1 and 2, light and dark), saved as recovery/fx/p_P_paged*. Rendered in Chrome-headless at 320 px: page 2 dark Hindi shows "Page 2 / 2 (items 557 to 900, total 900)", Previous button and rows, no horizontal overflow. Chrome-headless only, not Gecko and not the phone.

## v344 (app source changed: PortPaging item bound, notes single block)
- PortPaging.MAX_BLOCKS = 40: a page holds at most 40 blocks (byte cap 62,000 still applies). 900-row doc now 23 pages with Previous/Next and counts at the top and bottom.
- Notes page: the non-interactive Row plus same-title button is now ONE button row (title, preview+date as sub). The info text already says to tap a note to edit. Keys and delete flow unchanged.
- Tests: SecurePagingStateTest.theRealNotesBuilderPages... (120 notes through the real builder and SecureDocs: every note once, Next near top, no Row blocks). SecureNotesTest passgen test now resets userInputInTab (order dependence found when run in the same JVM as FixtureDumpTest).
- Host suite after change: 314 classes, 1069 tests, 0 failures/errors/skipped (16 batches). Host only.
- Render: Chrome-headless 320 px dark Hindi notes, one row, no overflow. Not Gecko, not device.

## v345 item grouping in PortPaging
- Pages hold whole logical items. Consecutive control blocks (Bt/Tg/Ch/Ta/Fm/In) whose keys share a numeric id segment (rl.open.3, rl.tab.3, note.edit.<id>, note.save.<id>) form one item and are kept on one page when they fit. A group over MAX_BLOCKS (40 blocks) or over the byte budget is split block by block and each piece counts as an item. Other blocks are single items.
- MAX_BLOCKS counts BLOCKS per page, not items. Counts shown ("items a to b of N") now count logical items. Heuristic limit: items whose keys carry no shared number (e.g. hex ids) are single-block, and a Row followed by actions without numeric keys is not grouped. Not every builder was individually checked.
- Tests: PortPagingTest (100 x 5-control items, oversized group), SecurePagingStateTest (expanded note at a page boundary). Host suite: 314 classes, 1072 tests, 0 failures/errors/skipped. Host only.

## v346 split-group counts and real-builder paging test
- PortPaging: pieces of an oversized group keep the SAME item number in counts (continuations, not new items). Test: 120 controls in one group = total 1 item, 3+ pages.
- RealBuilderPagingTest: real bookmarks (150), read_later (90) and reminders (30, the cap) builders through SecureDocs; per namespace and numeric index, all controls sit on one page. Host only.
- Host suite: 315 classes, 1073 tests, 0 failures/errors/skipped.
- OPEN correctness gaps (not settled): grouping is still a key-numeric heuristic, not the builder model. Rows carry no key. Numeric indices can collide across sections of one page (bookmark folders vs bookmarks, bm.fr.i vs bm.rm.i), which can only merge groups. Tabs use handles and gids not audited. Not tested through real builders: history, downloads, tabs, sessions, closed. No visual of a paged real-builder page. A model-level item marker is the proper fix and is not done.

## v350 explicit item markers (replaces the numeric-key heuristic)
- InternalDoc.B.Gs / B.Ge: builders wrap one logical item (label + its controls) with an `item { }` helper in InternalDocs.kt. Markers carry no content and InternalDoc.json skips them. Wrapped: sessions, read-later, downloads, bookmark folders, bookmarks, notes, reminders, history entries (the day header and day controls stay outside the entry item). Single-block pages and items are unmarked and count as one item each.
- PortPaging uses only the markers. Unmarked blocks are single items, even if their keys share a number (test). No key guessing. A marked group over 40 blocks or the byte budget is split block by block; the pieces keep one item number in the counts.
- Not marked / not covered: tabs (cards are one B.Tc block; an oversized one becomes a "too large" notice - open gap), closed tabs (single block per item), offline list, perms, blocked, other lists (single block per item). Marker placement is by source, brace-matched by script; tests below check the effect.
- RealBuilderPagingTest through SecureDocs (host, synthetic): bookmarks 150, read_later 90, reminders 30, history 120 all page and keep each item's controls together; sessions (40 requested) fit on ONE page, so a cross-page sessions split is not exercised. Downloads need DownloadManager states and are not tested through the real builder.
- Host suite: 315 classes, 1074 tests, 0 failures/errors/skipped. Host only. No paged real-builder visual yet.

## v351 real-builder paged visual
- FixtureDumpTest.dumpRealPaged{English,Hindi}: real bookmarks builder (150 synthetic entries) through SecureDocs, pages 1 and 2 (fixtures recovery/fx/p_R_realpaged*). Chrome-headless at 320 px dark EN: "Page 1 of 8 (items 1 to 24 of 158)", "Next page" at the top, then the page's toolbar controls (share, copy, import, export, open all, search, sort), then the bookmark rows. No horizontal overflow. Chrome-headless only, not Gecko/phone.
- Display issue found: "158 items" counts the 8 toolbar controls (each an unmarked single-block item) with the 150 bookmarks, and every page repeats nothing but page 1 shows the toolbar. So "items 1 to 24" is 8 controls + 16 bookmarks. Counts are exact for the blocks as grouped but not "bookmarks". Not fixed.

## v352 entry-only counts, controls-only pages, oversized tab cards
- PortPaging counts only builder-marked entries when a doc has markers (bookmarks 150 = "of 150", toolbar controls not counted). A page with no entries shows "Page p of N" (new string sf_pp_page, en and hi) with no invented range. Docs with no markers still count every block. Later pages report contiguous entry ranges (tested: ranges chain 1..150, each entry once). Light Hindi page 2 render (Chrome-headless 320 px): "पेज 2 / 8 (आइटम 17 से 36, कुल 150)".
- B.Tc (tab cards) over the byte budget is split into several card blocks; a card whose thumbnail alone exceeds the budget loses only the thumbnail (title, host, key stay). Before: the whole tab list became a "too large" notice. Test: 80 cards + one 90 KB-thumb card, 81 cards once each, every reply <= 62,000 bytes. Host only; the real tabs builder was not driven with many tabs.
- Host suite: 315 classes, 1077 tests, 0 failures/errors/skipped.

## v353 real tabs paging and giant card text
- RealTabsPagingTest: the REAL tabs builder (TabsHost fake, 400 synthetic tabs, half with 3 KB thumbnails) through SecureDocs. Multiple pages, every card once (400), every reply under the 62,000-byte cap, no "too large" notice. Host only.
- PortPaging B.Tc fit order for a card over the budget: drop the thumbnail; then shorten title/host/group name to a length with an ellipsis (card and key stay); if still too big (giant key) an explicit warn notice replaces that card, never silent. Test: giant title/host/group name card kept, giant-key card gives one notice.
- Host suite: 316 classes, 1079 tests, 0 failures/errors/skipped. Not tested: real downloads builder, sessions across pages, offline list, any device or Gecko behavior.
- v354: RealBuilderPagingTest.aTapOnAnEntryOnPageTwo...: opens a bookmark entry's menu on page 2 (stays on page 2, its controls are there); a stale key bm.rm.9999 is refused or leaves a valid doc. Host only.

## v356 correction: the earlier "sessions" paging coverage was invalid
- RealBuilderPagingTest at v350 to v355 seeded 40 sessions named "SAMPLE-fixture-not-real session N". TabSessions.add trims the name to 30 chars and replaces same-name sessions, so all 40 collapsed to ONE session. Together with the 20-session cap (TabSessions.MAX_SESSIONS) the old test exercised one session on one page, not 40 distinct sessions. That "sessions covered" line in the v346/v350/v354 notes and in GATES-LEDGER was wrong.
- Now: 20 distinct sessions (names under 30 chars, asserted) through the real builder: 1 page at the cap (measured). With the delete confirm expanded for the first and the last session, the confirm control stays on the same page as its session (host test). Sessions cannot reach a second page with collapsed items at the cap; crossing the bound only happens with an expanded confirm, and that case is tested. Host only.

## v357 downloads paging test, full suite
- RealBuilderPagingTest.downloadsAtTheLogCap...: 200 synthetic download-log entries through the real downloads builder via SecureDocs (no DownloadManager states: dlStates null, so each entry is a Row plus dl.rm only). 11 pages, each entry's remove control once, controls of one entry on one page. NOT covered: entries with DownloadManager states (open/share/retry/copy/delete controls).
- Full host suite at v356 plus this test: 316 classes, 1081 tests (v356 run), 0 failures/errors/skipped. Host only.

## v358 downloads with DownloadManager states; full recount
- RealBuilderPagingTest.downloadsWithManagerStates...: 120 entries with fake states (successful/failed/running, source link on half) via InternalDocs.dlStates through SecureDocs: 16 pages, open and retry controls present, each entry's remove control once, each entry's controls on one page. The fake states are not real DownloadManager results.
- Full host suite at this head: 316 classes, 1083 tests, 0 failures/errors/skipped, 16 batches. Host only.

## v359 offline/closed item markers + offline test
- Offline list and closed-tabs entries are now wrapped as marked items, so counts cover entries only.
- New host test offlineListCountsOnlySavedPagesAndShowsEachOnce: 120 saved pages, header "Page 1 of 4 (items 1 to 37 of 120)".
- Closed tabs are marked but have NO real-builder test yet.
- Full host suite: 316 classes, 1084 tests, 0 failures/errors/skipped. Host only; nothing device-verified (orientation still NOT device-verified).

## v360 closed-tabs real-builder test
- New test closedTabsCountEntriesOnlyAndShowEachOnce: 15 pushed, ClosedTabs.MAX 10 kept, each entry appears once through SecureDocs. Single page, so no paging header (first block is "Reopen all (10)"); the header assertion is vacuous there, the each-once check is the real one.
- RealBuilderPagingTest 7/7 pass. Main source unchanged since the 316/1084 full run (suite now 1085 by count, not re-run in full). Host only.

## v362 run 3 result and install-timeout fix (source only, NOT pushed)
- Run 41591581502 on commit b131a314a10e119cec7793a5c0b2171010ca7237: build OK, emulator API 36 booted, script read package/activity from the APK, then FAIL: ABORT install failed (install.txt empty). Cause: helper A() wraps adb in `timeout 40`, which killed the 120 MB `adb install`. Script bug, not an app result. All 10 secure checks, orientation etc: NOTRUN.
- Fix in tools/emu-secure.sh: install uses `timeout 200 adb install`. Stub suite 17 scenarios pass. Needs a new user-approved run to try.

## v363 install stage hardened (source only, NOT pushed)
- Timing evidence for the run 3 cause (inference, no exit code was logged): run 3 script started 06:48:30.71 and ended 06:49:11.34 (40.6 s, summary elapsed=41s) = the blanket `timeout 40` in A(). Run 2 (old script, no cap on install) reached its first `am start` 41.7 s after script start (00:35:12.9 to 00:35:54.6), so install plus setup took about 40 s on the runner, right at the 40 s cap.
- emu-secure.sh: install now has its own limit (EMU_INSTALL_TIMEOUT, default 200 s, capped by remaining budget). PASS needs adb exit 0 AND "Success" AND package in `pm list packages`. rc, elapsed and output head are logged to out/steps.txt and the FAIL line. A() timeout is EMU_A_TIMEOUT (default 40) and is for short calls only.
- Stub scenarios added (22 total, 0 failures): install_slow (A limit 1 s, install 3 s, passes), install_slow with a 2 s install limit (timed out), install_timeout (rc=124), install_offline, install_nosuccess (exit 0, no Success), install_nopkg (Success but not in pm). Stubs prove shell flow only, not that the real install succeeds in 200 s.
- Durations: script budget 540 s < `timeout -k 10 600` < emulator step 16 min < job 25 min. Worst-case pre-install steps: boot wait 120+90 s. Install up to 200 s, launch up to 120 s, evidence waits after. The budget check aborts honestly if exceeded.
- Correction (per main): the 40 s timing is a HYPOTHESIS supported by timestamps, not a confirmed cause; no exit code 124 was logged. Treat the fix as untested on a real runner.
- Clean-tree check of the v363 zip: fetch-ocr OK, debug build (TIWARI_TEST_SECURE=1, EMU_HOST=10.0.2.2, x86_64) BUILD SUCCESSFUL, 22 stub scenarios 0 failures. Not installed or run.

## v365 run 4 record and workflow readiness (source only, NOT pushed)
- Run 4: https://github.com/madhuvrattiwari2007/tiwari-browser/actions/runs/41639277748, commit a708dc9a6412bc8e04a42fc944f42d06f3286253 (v364 tree + comment line). Build PASS. Emulator setup FAIL: "Warning: An error occurred while preparing SDK package Google APIs Intel x86_64 Atom System Image: Error reading Zip content from a SeekableByteChannel." then "could not connect to TCP port 5554". Script never ran, no artifact (out/ absent). All checks NOTRUN, including install. Cause of the corrupt download is UNKNOWN (transient is a hypothesis). Billed usage not verified; elapsed was about 4.5 min.
- Exact logs preserved: recovery/runlogs/run3-41591581502-job.log and run4-41639277748-job.log.
- Workflow prep: (1) out/status.txt created at start and completed in an always-run step with step outcomes plus "script never ran" if result-secure.txt is absent; uploaded with the artifact. (2) New step provisions the system image before the emulator action: up to 3 attempts, each `timeout 300`, removes the partial dir first, success needs sdkmanager exit 0 + system.img over 100 MB + source.properties + listed by --list_installed. No cache (a corrupt image is never reused). Retries share the 25 min job cap.
- Tested: the provisioning shell logic against a FAKE sdkmanager (ok, fails once then ok, always fails, exit 0 but no file). NOT tested on a real runner: the real sdkmanager output/layout. A wrong path assumption could fail verification falsely and burn a run; the 100 MB test and dir are my assumptions from the run 2 log (package android-36;google_apis;x86_64).

## v367 run 5 diagnosis and sdkmanager fix (user standing grant 18:33 IST: sequential API36 retries, included allowance only)
- $0 control re-read live 18:35-18:37 IST via browser: Actions budget $0.00/$0.00 "Usage blocked"; billed $0 on Nov 1-3; gross about $0.35 (included discount $0.31). Remaining included minutes not shown.
- Run 5: https://github.com/madhuvrattiwari2007/tiwari-browser/actions/runs/41641713279, commit 58314391237efb55a65caa204ee7934d8011eaac. Build PASS. Image provisioning step FAIL x3 in 20 s: "timeout: failed to execute process: No such file or directory". CONFIRMED cause (artifact sdk-image-1.log, status.txt): plain `sdkmanager` was not on PATH in my own step; the emulator action was skipped. Emulator, install and all checks NOTRUN. The status artifact worked.
- Lesson: my fake-sdkmanager test put the fake on PATH, so it could not catch this. Fix: resolve sdkmanager via PATH, then $ANDROID_HOME/cmdline-tools/*/bin, then a bounded find; fail at once with a clear status line if absent. Re-tested with the fake NOT on PATH (found via ANDROID_HOME) and absent (clean fail). Still not proven on a real runner.
- Logs kept in recovery/runlogs/run5/.

## v368 run 6 result and mitigations (times UTC, IST = UTC+5:30)
- Run 6: https://github.com/madhuvrattiwari2007/tiwari-browser/actions/runs/41643408813, commit d9ef1adff4de3bb3e29384d4c7def23049e7346b. Job 13:20:09Z-13:41:01Z (18:50-19:11 IST). Build PASS, image provisioning PASS (13:24:01-13:24:57Z), emulator step 13:24:57Z-13:40:57Z hit the 16 min step cap.
- Script result (first real app evidence, test build, API 36 / Android 16 emulator): PASS install (adb rc=0 after 47 s, Success, package in pm), PASS app launched and resumed, PASS build identity evidence (secure_pages=true, in_tab_input=false, session_permissions=false), PASS check 1 (ext_installed). FAIL check 2/3/4 (could not type address for notes/tabs/passgen: address bar not found or UI unreadable, no verdict), FAIL check 9a (no leave evidence), FAIL fullscreen (could not open page), FAIL 9b (relaunch failed: "cmd: Can't find service: activity"). NOTRUN: checks 5-8, 10, 3b, paging past 62,000 bytes, port drop, shipped flags. Orientation: NOT verified.
- Logcat evidence (not a proven root cause): guest CPU pressure ~80% avg10, ANR in com.google.android.apps.messaging at 13:29:08, system_server_pre_watchdog dropbox at 13:29:56, tombstoned crash request for pid 667 (system_server) at 13:30:05, then the activity service is gone. So the emulator/system died under load; the failures after about 13:29 are not app verdicts. App-side check 2 failure at ~13:27-13:29 coincides with the load, but a real app/UI cause is NOT excluded.
- Teardown: script ended 13:32:39Z, runner "Terminate Emulator" began, then hung until the step cap at 13:40:57Z (8 min). Same pattern as run 2. Cause unproven.
- Mitigations (untested on a runner): cores 3 (was 2); script quiets Google background apps (pm disable-user, current user, test emulator only) then waits 20 s; script stops the emulator itself at exit (adb emu kill, then pkill qemu) so the action has nothing to wait on. Stub suite 22 scenarios pass.
- Logs and artifact kept in recovery/runlogs/run6/ and run6-41643408813-job.log.

## v369 onboarding dismissal + durable cost limit (times IST unless Z)
- Run 6 screenshot s01_launch.png (viewed 19:22): the app showed first-run dialogs ("What should we call you?" Skip/Continue, theme card NOT NOW/ALLOW) over the UI, so the address-bar taps for checks 2/3/4 could not land. That explains the first failure as a script gap; it is not proof the app is fine. The later emulator death (CPU pressure, Messages ANR, system_server watchdog/crash) stands separately.
- Script: bounded dismiss_onboarding (taps "Skip" / "Not now" up to 6 rounds, logs to steps.txt, screenshot s01b_after_onboarding.png). Stub scenarios onboarding (passes after dismissal) and onboarding_stuck (dialog never clears: check 2 FAILs, no PASS). 24 scenarios, 0 failures. Stub only.
- USER COST LIMIT (original evidence, WhatsApp 2026-11-03 19:26 IST, wamid.HBgMOTE5NjQ5MzQ1NTMwFQIAEhggQUM2QjIxNkVFRjQ5NkVEN0VCQjlCQkZBMUIwQjE0QzQA, replying to main's 19:25 message): "Karta reh jab tak 5 doller na bachhe test kr apna hi h 5 dollar ko aaram se 30th nov tk use krenge". Meaning kept: keep testing until about $5 of the included compute remains; keep the $5 for use until Nov 30. NOT authorization for any paid usage or budget change.
- Gate before each push: read Billing > Overview > "Included usage and credits" (included compute shows "$18.00 off per month" and the dollars used). Reading 19:21 IST: used $0.24, so $17.76 left. Worst-case cost per run: job cap 25 min x $0.008/min (conservative upper figure, not a confirmed GitHub rate) = $0.20. Billing lags and prior runs may be unposted, so add a $0.50 buffer. Push only if (18.00 - used) - 0.20 - 0.50 >= 5.00, i.e. used <= $12.30. If the page cannot be read or looks inconsistent, pause. No minute conversion is claimed.

## v370 cost gate, source-backed (19:29 IST)
- Runner: runs-on ubuntu-latest, private repo (API: private=true), job labels [ubuntu-latest]. Docs say private-repo ubuntu-latest = Linux 2-core, 8 GB (docs.github.com/en/actions/reference/runners/github-hosted-runners). The emulator's 2 cores in the log are the AVD, not the runner. cores:3 does not set the SKU.
- Rate: docs.github.com/en/billing/reference/actions-runner-pricing: Linux 2-core x64 (actions_linux) $0.006/min, each job rounded up to a whole minute.
- Separate: roadmap issue github/roadmap/1196 says from 2026-01-01 a $0.002/min Actions cloud platform charge was added. Whether and how it applies to included usage is NOT confirmed. Gate uses $0.008/min as 0.006 + 0.002, labelled as an upper estimate with that source.
- Per-run worst case: 25 x 0.008 = $0.20 (0.15 at the documented SKU rate alone). Run 6 ran about 21 min, so about $0.17 by the same estimate.
- Buffer $0.50 for billing lag is a judgement, not a GitHub figure. Gate unchanged: push only if used <= $12.30 as read in Included usage and credits. Actual used is re-read after each run; the estimate never replaces the read.

## v371 run 7 result (41648969953, commit e3b9f35723fcf81eb6d1b60bccf2b7795a370051), job 13:57:11Z-14:12:14Z (19:27-19:42 IST)
- Run FAILED: emulator+script step 14:01:38Z-14:12:08Z. No teardown hang this time (job ended 4 s after the script; stop_emu done). 
- PASS (test build only): install rc 0 after 24 s; app launched and resumed; build identity (secure_pages=true, in_tab_input=false, session_permissions=false); check 1 ext_installed.
- FAIL: check 2/3/4 notes and tabs (address bar not found or UI unreadable); then ABORT script budget 540s exceeded (elapsed 557s). Later checks NOT RUN (no PASS).
- Onboarding: steps.txt shows "tapped Skip" 6 times in a row (the loop limit). Whether the dialogs were dismissed is UNKNOWN.
- s01_launch.png and s01b_after_onboarding.png are both 0 bytes: screencap produced nothing (run 6's worked). So NO visual evidence for this run. Cause unproven.
- Logcat in the artifact covers only 14:03:34-14:06:27 (ring buffer), no ANR/FATAL/crash lines for the app; app emitted TIWARI_EVIDENCE lines at 14:03:37 and 14:03:46. Orientation not verified.
- Open hypotheses (not confirmed): screencap/uiautomator dump are very slow on this emulator under CPU load, so rounds burn the 540 s budget; Skip tap repeated because the same screen persisted or taps did not land.
- No further push until the cause is diagnosed with evidence.

## v372 diagnostic changes to tools/emu-secure.sh (after run 7), 19:50 IST
- shot(): logs rc, bytes, seconds; retries through a device file; deletes empty files and writes "NO SCREENSHOT".
- dump(): logs rc and seconds when it fails or takes 10 s or more.
- vitals(): adb state, loadavg, MemAvailable, time-stamped, after launch, after onboarding and at exit.
- cleanup() saves the last 4000 logcat lines to out/logcat_tail.txt before stopping the emulator (run 7's streamed logcat ended at 14:06:27Z while the script ran to 14:12Z).
- Stub suite: 24 scenarios, 0 failures. These prove shell flow only. Not a fix; it adds evidence. Hypotheses from v371 stay unproven.

## v373 run 8 result (41653021816, commit 779696b2b72b02f3600a4f74d0f54707a87eb12b), job 14:22:25Z-14:43:11Z (19:52-20:13 IST)
- FAILED. Same four PASS (install rc 0 after 44 s, launch, build identity, ext_installed; test build only). FAIL: check 2/3/4 (notes, tabs, passgen: no verdict), 9a, fullscreen page, 9b (relaunch failed). NOTRUN: 5-8, 10, 3b, paging, port drop, shipped flags. Orientation NOT verified.
- Screenshot s01_launch.png (27 KB, viewed): app foreground, "What should we call you?" dialog (Skip/Continue) over the theme card (NOT NOW/ALLOW). Time 2:30 on the emulator clock. s01b and r01 screenshots: no screenshot (screencap timed out, 70 s each).
- New evidence (steps.txt): guest load average 35.73 / 13.72 / 5.01 at +92 s; 27.76 at +257 s; UI dumps timed out at 40-42 s each (+148 to +232 s); one Skip tap landed; at about +400 s "Can't find service: activity" (system_server gone); logcat_tail shows repeated "Couldn't report crash" app_process lines at 14:35:17-14:35:23Z. Teardown: step ran to the 16 min cap (14:27:07Z-14:43:11Z) even though stop_emu finished at +478 s, so the self-kill did NOT fix the teardown hang.
- Diagnosis (strong evidence of overload, cause of overload unproven): the emulator is overloaded after boot and system_server dies. Hypotheses: cores 3 on a 2-core runner (docs) oversubscribes; Google apps/GMS churn after boot.
- v373 changes: cores 2 (matches the runner), settle() waits up to 150 s for 1-min load < 6 before driving the UI and logs it. Stubs 24 scenarios, 0 failures (shell flow only). Not a fix until a run shows it.

## v374 cost ledger and gate before run 9 (20:19 IST)
- Billing read 20:18 IST (Included usage and credits): used $0.24 of $18.00, resets in 28 days, unchanged since 19:21 and 19:51. Unchanged billing is not evidence that runs cost nothing; it is not reflecting runs 6, 7 and 8 (and possibly others).
- Ledger of runs not yet visible in billing, by job time rounded up: run 6 = 21 min, run 7 = 16 min, run 8 = 22 min, total 59 min. Estimate $0.35 at $0.006/min up to $0.47 at $0.008/min (sourced rates, v370). Run 9 worst case $0.20 (25 min x $0.008).
- Effective used = 0.24 + 0.47 + 0.20 = $0.91. Gate: used <= $12.30 passes. Estimates are never reset by an unchanged read; each later read replaces the estimate only when it rises.

## v375 run 9 result and AOSP image switch (41657419481, commit ff78646849df267b765e29e4c86ad4f6d8b9a50b), job 14:49:12Z-15:08:54Z (20:19-20:39 IST)
- FAILED. PASS: install (rc 0, 41 s), launch. NO SUMMARY line: the outer 600 s timeout killed the script right after onboarding (steps.txt stops at +570 s). Build identity, check 1 and all later checks have NO recorded verdict. ext_installed appears in logcat (15:01:51Z) but the script never wrote the PASS; not counted. This is a harness failure, kept as evidence.
- No screenshots: screencap timed out (70 s, 0 bytes after the device-file retry).
- Teardown: job ended 4 s after the emulator step, but steps.txt has no "stop_emu done"; cause unknown, NOT claimed fixed.
- Evidence: settle worked (load 5.93 at +195 s); after launch load 6.80/8.40/3.94 at +219 s, MemAvailable 1.77 GB; first dump ok in 28 s and one Skip tap landed; next five dumps timed out at 40 s each. lowmemorykiller killed bluetooth/googlesdksetup/localtransport at 15:02:25Z. App main thread skipped 131 frames (15:01:47Z) and 121 frames (15:03:20Z, after the tap).
- Tab processes investigated (main's question): fresh install, restoreTabs() found no saved URLs and created ONE tab (MainActivity.kt:1114-1117). The merged manifest (from the GeckoView AAR) declares a pool of :tab_disable_art_image_0..N child-process slots; run 9's tab_38/tab_37/tab_2 are pool slot ids, not tab counts. No tiwari process died, no crash loop. Verdict: expected GeckoView content-process pool behaviour (one real tab plus pre-spawned spares), not unintended session restoration. Startup weight on a 2-core guest is real but no app bug is evidenced and no feature intent was touched.
- Diagnosis: overload persists at cores 2. App weight is visible in evidence but cannot be separated from a starved environment. 
- v375 changes (one diagnosed cause: environment background load): system image google_apis -> default AOSP x86_64 (no GMS churn; results then cover AOSP Android 16, NOT Google-services devices); host nproc/mem logged in status.txt; bounded settle (tries 6) after onboarding dismissal. Stubs: 24 scenarios, 0 failures (shell flow only). Not a fix until a run shows it.
- Orientation NOT verified. No GMS-device coverage.

## v376 ledger and gate before run 10 (20:51 IST)
- Billing read 20:50 IST (Included usage and credits): used $0.24 of $18.00, resets in 28 days, $0.31 discounts. Unchanged since 19:21; runs 6-9 still not reflected. Unchanged billing is not evidence the runs cost nothing.
- Ledger: run 9 job 14:49:12Z-15:08:54Z = 20 min rounded up. Unreflected: 21+16+21+20 = 78 min = $0.47 at $0.006 up to $0.62 at $0.008. Run 10 worst case $0.20.
- Effective used = 0.24 + 0.62 + 0.20 = $1.06. Gate used <= $12.30 passes. Estimates are never reset by an unchanged read.

## v377 run 10 result, correction, forensic harness (21:24 IST)
- CORRECTION (main, 21:23): run 8's s01_launch.png proves the onboarding dialogs were PRESENT, not dismissed. One logged "tapped Skip" is not dismissal proof. Onboarding dismissal is UNVERIFIED. Any future prefs preseeding must be disclosed as a bypass and does NOT satisfy onboarding release coverage. My 21:22 message saying otherwise was wrong.
- Run 10 (41663093826, commit 9391c96be2fc33b752cc928b3bb1baa21e8f9a8b), job 15:21:53Z-15:38:29Z (20:52-21:08 IST), 17 min. FAILED. PASS: install (rc 0, 22 s), launch. No SUMMARY (outer 600 s timeout after the s01b shot at +585 s). No screenshots (screencap failed both times). AOSP image provisioned in 41 s and is lighter (settle at +75 s, load 5.27, MemAvailable 2.1 GB). Host confirmed: nproc=2, 7935 MB. Wedge pattern unchanged: heavy frames from launch (Davey 1.4-2.8 s, 142 skipped frames at 15:29:12Z), first dump fast, one Skip tap, then dumps time out from ~15:30:20Z, screencap SurfaceFlingerAIDL warnings, shell empty by +395 s, logcat ends 15:30:58Z with wlan0 teardown. App-weight hypothesis stronger; NOT proof of a defect on real hardware.
- v377 harness changes (diagnostics only, no app change): adb root best-effort (AOSP userdebug); forensic() after onboarding and at exit: pidof, top, kill -3 thread dump, debuggerd -b backtrace, /data/anr/traces.txt when root, all bounded; screenshot retry bounded to about 75 s worst case. Stubs: 24 scenarios green in 4 of 5 runs; one post-edit failure did not reproduce in 4 re-runs, unidentified, treated as a harness flake and NOT declared fixed.
- Gate before run 11 (21:23 IST read): used $0.24 of $18.00, unchanged; runs 6-10 not reflected. Ledger: unreflected 95 min = $0.57 to $0.62 at $0.006... corrected: 95 min = $0.57 at $0.006, $0.76 at $0.008. Run 11 worst case $0.20. Effective used about $1.20. Passes used <= $12.30.

## v378 run 11 result and the wedge named (41668686134, commit 3fa1638cb71fa6f593ec3816fe95a5c82f3b2bcb), job 15:54:33Z-16:11:10Z (21:24-21:41 IST), 17 min
- FAILED. PASS: install (rc 0, 26 s), launch. ABORT: script budget 540 s exceeded (elapsed 570 s). No screenshots. adb root WORKED (first time).
- CONFIRMED EVIDENCE, no longer a hypothesis:
  - 16:03:39Z WindowManager ANR: MainActivity input dispatch timed out waiting 5 s for OUR first Skip tap (MotionEvent TOUCHSCREEN).
  - 16:03:56Z ActivityManager ANR in com.tiwari.browser.one (pid 2559), Load 7.38/4.1/1.72.
  - 16:04:09Z ANR in the system input window (PointerEventDispatcher0 not responding, same MotionEvent). 16:04:19Z Watchdog WAITED_UNTIL_PRE_WATCHDOG. 16:04:21Z ANR in system.
  - CPU at the ANR (16:03:39-16:03:56): TOTAL 100% = 3.9% user + 95% KERNEL. Top: graphics composer3-service.ranchu 95% (93% kernel), graphics allocator-service.ranchu 32% (31% kernel), systemui 31% (30% kernel), app 28% (25% kernel, 38,330 minor faults).
- READING: the CPU is 95% kernel time inside the EMULATOR's software graphics stack (ranchu composer/allocator). The app's own user code is 2.8%. Our taps queued behind multi-second frames (Davey up to 2.6 s, 150 skipped frames within 5 s of start), the main thread missed the 5 s input window, and the ANR cascade killed system_server. This is strong evidence the environment's software compositing is the bottleneck, triggered by rendering; it is still NOT proof the app is fine or broken on real hardware.
- The workflow sets no AVD profile, so the action default (Nexus 6, 1440x2560) is being composited in software on 2 cores. That is the diagnosed load.
- The 5 "Skip" taps: dumps kept finding "Skip" because the dialog never dismissed; taps never got processed (input dispatch timing out). Dismissal remains UNVERIFIED.
- forensic() design misses: it skipped the /data/anr pull when pidof was empty, and it ran too late (+482 s) to catch the live ANR. Fixed next run.

## v379 run 12 changes (21:54 IST): test the graphics-load hypothesis
- Workflow: profile 'Nexus 4' (768x1280) instead of the action default Nexus 6 (1440x2560). About 70% fewer pixels for the software composer. This is a CONTROLLED TEST of the run 11 hypothesis (95% kernel CPU in ranchu composer/allocator), not exoneration of app logic.
- Script: build-identity and ext_installed evidence waits moved BEFORE any UI driving, so a UI wedge cannot lose those PASSes again.
- forensic(): /data/anr/traces.txt now pulled even when pidof is empty (run 11 missed the fresh ANR trace because the app process was already gone); a failed dump now triggers one forensic capture immediately (tag=wedge) instead of waiting for post_onboarding.
- Bug found and fixed while editing: a function-closing } placed after a redirection without ';' is an argument, not a reserved word; the function never closed (bash EOF error). Caught by bash -n before push. Lesson: } after a redirection needs ';' or its own line.
- Stubs: 24 scenarios, 0 failures after the edits. Shell flow only. The one earlier flake remains unidentified, not declared fixed.

## v380 run12-result (2026-11-03 16:27-16:49Z, run 41674444240, sha 6eeebd34b9cdbbca59e1148b9bfec9aac6beb9e5)
Run 12 FAILED, 4 PASS / 6 FAIL / 3 NOTRUN, elapsed 460s script, wall 21m18s.
https://github.com/madhuvrattiwari2007/tiwari-browser/actions/runs/41674444240
- PASS: install 19s; app launch (resumed fg); build identity evidence; ext_installed evidence (reorder worked: all evidence captured BEFORE UI driving).
- FAIL: checks 2/3/4 x3 (address bar unreadable), 9a, fullscreen, 9b relaunch. No screenshots at all (screencap exec-out rc=124, 0 bytes, even via device file) on Nexus 4 profile.
- WEDGE RECURRED at +210s despite Nexus 4 profile (768x1280): graphics-load/pixel-count hypothesis NOT confirmed. Load was lower (5.68 settle +72s vs run11) but wedge persisted.
- ANR cascade again: 16:37:00Z WindowManager ANR MainActivity input timeout on our tap at (499,754); 16:37:06Z ANR in com.tiwari.browser.one; 16:37:30/32Z system input dispatcher + system ANR; watchdog pre/timeout 16:37:59/16:38:42Z; lmkd drop 16:38:46Z; system_server dead by +403s ("Can't find service: activity").
- FIRST BACKTRACE (bt-wedge.txt, kill -3 at 16:37:45Z, pid 2557, adb root): app AndroidUI thread blocked in libhwui DrawFrameTask::drawFrame -> pthread_cond_wait (waiting for RenderThread). RenderThread blocked in qemu_pipe_read inside eglMakeCurrent -> rcMakeCurrent_enc (guest waiting on emulator host render service reply that never comes).
- top-wedge: 197% sys; top = android.hardware.graphics composer (pid 471) 103% kernel, allocator (453) 34%; app 27.5% (0.47 min CPU), systemui 24%. Host software-GL compositor saturates 1 of 2 vCPUs; guest RenderThread pipe read starves -> app frame never completes -> input dispatch stalls -> ANR cascade -> system death. App main thread is WAITING, not computing.
- Onboarding: 5 Skip taps logged, "dismissed: 5" per script log, but NO screenshot evidence -> dismissal UNVERIFIED (standing rule).
- Gecko alive (325 Gecko log lines); tab pool processes idle. App-side contributors (GeckoRuntime on UI thread, XPI install, start-page render) still not individually cleared, but the stall point is the emulator graphics pipe, not app code execution.
- Ledger: runs 6-11 112 min + run12 22 min = 134 min unreflected = $0.80-$1.07. Billing 21:56 IST: compute $0.24/$18.00 (headline $0.31). Effective ~$1.28-$1.55 vs $12.30 limit. Reserve intact.
- NEXT CANDIDATE (not approved): -gpu guest or swiftshader_indirect to bypass qemu-pipe host compositing entirely. Harness-only change; needs main's go under standing grant.

## v381 run13-gpu-swiftshader-gfxstream (harness-only, per main 22:24)
Run 13 change: ONE diagnosed harness change - emulator-options override `-gpu swiftshader` (was: action default `-gpu swiftshader_indirect`).
Grounding (sources, not assertion):
- action.yml default emulator-options pins `-gpu swiftshader_indirect`: https://github.com/ReactiveCircus/android-emulator-runner/blob/main/action.yml
- Run 12 job log: launched with `-gpu swiftshader_indirect`, emulator 37.2.13.0 (build 16740729).
- developer.android.com/studio/run/emulator-acceleration: swiftshader_indirect DEPRECATED since emulator 36.4.9; current software modes = auto/software/swiftshader/swangle/lavapipe. `swiftshader` = "software rendering with SwiftShader for GLES and Vulkan workloads" (current gfxstream stack; AOSP emulator internals: all non-host software backends run EGL-on-EGL via gfxstream).
- `-gpu guest` ruled OUT by source: developer.android.com/studio/releases/emulator + blog: guest auto-switches to swiftshader_indirect on API 28+ images - on API 36 it falls back to the exact stalling path. Not a real alternative.
- Run 12 bt-wedge: guest RenderThread stalled in legacy renderControl pipe (qemu_pipe_read in rcMakeCurrent_enc); guest composer3-service.ranchu at 103% kernel. Legacy path implicated at capture time.
Diagnostic value: if wedge clears with the gfxstream-path renderer, the legacy ranchu/renderControl path is implicated; if it persists, host software rasterizer starvation on 2 vCPUs generally. NOT a claim qemu-pipe is bypassed entirely; real-hardware claims barred either way.
Also: forensic() now captures gpu identity props (out/gpu-<tag>.txt) so the render path actually running is evidenced; top process names (ranchu composer vs virtio-gpu) corroborate.
bash -n OK; stub suite 0 failures; YAML parsed OK (emulator-options/profile/cores verified post-parse).

## v382 run13-result (2026-11-03 17:00-17:17Z, run 41679882303, sha 829bdf501dc73ebbfcf32ae5d243daa3ed48382e)
Run 13 FAILED (emulator step 16-min cap killed the script mid-run; wall 16m52s). NO SUMMARY line.
https://github.com/madhuvrattiwari2007/tiwari-browser/actions/runs/41679882303
- Backend identity EVIDENCED from emulator's own job log: launched `-gpu swiftshader`, "Graphics backend: gfxstream", "Initializing gfxstream backend" - the gfxstream path genuinely ran (not a fallback). Guest gralloc mapper still named ranchu (servicemanager lines) - that name persists across backends, not a discriminator.
- Reconciled checks: 4 PASS (install 33s, launch resumed-fg, build identity, ext_installed). 3 FAIL lines = ONE distinct check (2/3/4 address-bar typing across notes/tabs/passgen). Everything else NOTRUN (script killed at step cap after dump rc=0 at +456s; no SUMMARY).
- WEDGE RECURRED on gfxstream: top-post_onboarding: 190% sys, android.hardware composer (pid 483) 96.7% kernel, allocator 29%; ui.xml captured "System UI isn't responding / Close app / Wait" dialog at +456s. Screenshots still 0 bytes (screencap rc=124). onboarding dismissed: 0 taps processed this time.
- CONCLUSION (grounded in two controlled runs): renderer backend is NOT the differentiator. Legacy renderControl (run 12) and gfxstream (run 13) both wedge with the same signature: composer service saturating ~1 vCPU in kernel on the 2-vCPU host, UI freeze, adb UI tools hang. Supports the pre-declared fallback hypothesis: host software-rendering/composition CPU starvation once our app + SystemUI draw together. A specific emulator graphics pipe bug is now LESS supported.
- Still OPEN (not cleared): whether our app's launch/draw load is the trigger vs ambient system load (no app-free control run yet); onboarding dismissal UNVERIFIED (0 taps processed; no screenshots); real-hardware behavior unknown in both directions; device claims barred.
- gpu-post_onboarding.txt 0 bytes: getprop grep captured nothing before the wedge forensic window closed - noted, forensic timing to widen if another run happens.
- Ledger: runs 6-13 unreflected = 134 + 17 = 151 min = $0.91-$1.21. Last billing read 22:29 IST: compute $0.24/$18.00, storage $0.07. Effective ~$1.15-$1.65 vs $12.30 limit; $5 reserve intact.
- NEXT CANDIDATES for main's call: (a) app-free control run: boot, no app launch, same screencap/uiautomator load for ~8 min - isolates whether our app triggers the wedge (cleanest remaining CI experiment); (b) accept CI evidence limits: 4 stable PASS + host suite, report gate status honestly.

## v383 run14-app-free-control (harness-only, per main 22:56)
Run 14 = app-free baseline (CONTROL=1). Same workflow (Nexus 4, cores 2, -gpu swiftshader, api36 default image, 4096M RAM), same install, quieting, settle, logcat. App installed but NEVER launched. Then ~22 iterations of uiautomator dump + vitals, screencap every 4th, top forensic every 6th, mCurrentFocus logged.
Differences disclosed: no app process/GeckoView/dialogs/taps/evidence lines; launcher/SystemUI only; dump cadence differs (dump+8s nap loop vs app-run's sparse taps).
Interpretation rules (main): healthy control implicates app-associated workload but does not alone prove an app defect; wedged control shows the environment can fail without the app, NOT that app contribution is cleared. No app check runs; nothing is a PASS beyond install.
bash -n OK; stub suite incl. new 'control' scenario: 0 failures; YAML parsed, env CONTROL=1 verified.

## v384 run14-result (2026-11-03 17:30-17:41Z, run 41684879929, sha 361a61a63513515e212800292ebf41775473352e)
CONTROL (app installed, never launched) COMPLETED SUCCESS, wall 10m35s, script 293s. SUMMARY pass=1 (install) notrun=1 (all app checks). No ANR (anr_in_logcat=0), no "isn't responding" dialog, focus = launcher throughout, 22 uiautomator dumps all fine, 6 screenshots 723 KB each (viewed c02_iter20: normal launcher home, Nexus 4 768x1280) - screencap works when the app is absent (0 bytes in runs 12/13).
Load fell 3.46 -> 0.08; top: 192% idle, 4% sys (vs 190% sys, composer 96-103% in runs 12/13).
Interpretation (per main): environment on this config stays responsive without the app; wedge appears only when the app is launched. Implicates app-associated workload (GeckoView first launch/draw/start page/XPI). Does NOT alone prove an app defect (a heavy but valid workload could starve 2 software vCPUs), and no real-hardware claim either way.
Differences: control window 293s vs ~460s in app runs; no taps/dialogs/evidence; steady dump loop.
Ledger: 151 + 11 = 162 min unreflected = $0.97-$1.30. Effective ~$1.17-$1.50 vs $12.30; $5 reserve intact.
NEXT (source/isolation, no more backend tweaks): app-side isolation. Candidates: (a) launch app, then measure whether composer saturation begins at first draw of the start page vs after GeckoRuntime/XPI (timed top at +5/+15/+30s after am start, no taps); (b) A/B an existing build flag or about:blank start intent without code change; (c) inspect source for per-frame drawing cost (animated start page, theme/solar effects, blur/shadow layers). Needs main's call on any app-code change.

## v385 run15-timing-no-tap (harness-only, test isolation, not a shipping fix)
SOURCE FINDINGS (read, not run): no continuous draw source in app UI code. MainActivity: progress bar determinate (main.xml l.23, set from onProgressChange), no Animator/ValueAnimator loops, no setLayerType/RenderEffect/blur in Kotlin; postDelayed uses are one-shots. Start page home.html: one-shot 0.42s entry animation (tbup, prefers-reduced-motion gated), fixed bottom bar with backdrop-filter:blur(14px) (static), requestAnimationFrame only during bookmark drag. GeckoRuntime built with default settings + contentBlocking AT_BASE (MainActivity 222-225), no WebRender/GL overrides. GeckoView 158.0.20261021001945. First-run network XPI install of uBlock (l.307-324). So the app's own Kotlin/HTML shows no steady per-frame cost; remaining candidates are the Gecko engine's own compositor/content processes under software GL, the first-run XPI install, and dialog/surface composition. NOT cleared, not proven.
Run 15 design (TIMING=1): launch like app runs, NO taps, NO uiautomator, NO onboarding handling; samples at +5,15,30,45,60,90,120,150,180,240,300s after am start: loadavg, mCurrentFocus, gfxinfo frame/janky counts, ANR count, top -H (threads). Differences from runs 12/13: no uiautomator/tap load (that load was part of them), sample instead. Goal: WHEN load starts and WHO owns it (app UI thread, Gecko, composer). Diagnostic only.
bash -n OK; stub suite incl. timing scenario 0 failures; YAML parsed (env TIMING=1).

## v386 run15-result (2026-11-03 17:51-18:04Z, run 41688226237, sha 38e9552eeffb13690dc6c42b6e79df7f0c2f3b08)
TIMING (no taps, no uiautomator) COMPLETED SUCCESS, wall 13m18s, script 429s. PASS: install 22s, launch, build identity, ext_installed (4 PASS, 0 FAIL, 1 NOTRUN line = all other app checks, by design). No ANR in 300s (no input to time out). End screenshot: 0 bytes (screencap rc=124) - UI/system was NOT healthy.
FINDING (log evidence, timing.txt): app UI frames stalled: gfxinfo Total frames 15 at +7s, 18 at +15s, then 18 unchanged to +300s (17 of 18 janky). Meanwhile Gecko's GPU child process (com.tiwari.browser.one:gpu_disable_art_image_ = GeckoChildProcessServices$gpu, tid 2753 thread "Renderer" = WebRender renderer) burns 38-74% of a CPU from +15s through +300s: cumulative CPU 0:01.98 (+15s) -> 0:15 (+30s) -> 0:54 (+90s) -> 1:42 (+150s) -> 3:57 (+300s) i.e. ~one full vCPU continuously. systemui RenderThread 45-81% and launcher/systemui GrallocUploadThread 28% also busy; system 147-190% sys, load 4.4-6.5. Gecko process RES 1.3G at +60s. Choreographer: Skipped 39 and 131 frames (UI thread), 40 later.
READING: with NO taps, Gecko's WebRender renderer in the GPU process spins continuously on the emulated software GL while the app UI produces almost no frames; adding input/uiautomator (runs 11-13) then pushes input dispatch past 5s -> ANR cascade. Compared with run 14 (no app: 192% idle) the load is app-process-associated (Gecko engine), not ambient. NOT proven: whether it is Gecko default behavior on this emulator regardless of our app (a stock GeckoView control would test), whether our page/dialog content causes continuous repaint, or real-hardware behavior (unknown). App Kotlin/HTML shows no steady draw source (v385).
Ledger: 162 + 14 = 176 min unreflected = $1.06-$1.41.

## v387 run16-swwr-isolation (TEST ISOLATION, not a shipping fix)
Single variable on run 15's TIMING shape: SWWR=1 pushes /data/local/tmp/com.tiwari.browser.one-geckoview-config.yaml with prefs gfx.webrender.all=true, gfx.webrender.software=true (Mozilla GeckoView automation docs: debuggable apps read this file; prefs per search: software WebRender uses CPU instead of GL; desktop-era docs, Android 158 applicability unverified - evidence = logcat GeckoDebugConfig line + whether the gpu-process Renderer CPU and frame counts change). No app code change; debug test build only. Interpretation rules: if load drops/frames advance -> Gecko GL-path under emulated GPU implicated (not proof of app defect, not real-hardware); if unchanged -> not the GL path (or pref not honored; see logcat line).

## v388 run16-result (2026-11-03 18:10-18:25Z, run 41691249957, sha e20447554d33cc1d1263bc4b6fae880763fc1fc1) TEST ISOLATION, not a shipping fix
Success, script 403s. 4 PASS (install, launch, build identity, ext_installed), 0 FAIL, rest NOTRUN by design. Evidence config was READ: logcat "GeckoRuntime: Adding debug configuration from /data/local/tmp/...yaml" + "GeckoDebugConfig: Adding prefs {gfx.webrender.all=true, gfx.webrender.software=true}". Effective backend activation NOT evidenced (no log/gfx line naming the backend) - config read != effective.
Observed vs run 15: load spiked to 33 at +15s then decayed to 0.39 by +300s (run 15 stayed 4.4-6.5 with 186% sys); at +60s and +300s no Renderer thread in top, 171-175% idle; screenshot WORKS (t01_end 76 KB, viewed: Tiwari start page, theme-dialog (NOT NOW/ALLOW) present behind a "System UI isn't responding" dialog - residue of the first-minute spike; first real app screenshot; onboarding dialog PRESENT, not dismissed). gfxinfo frames 17->20 then static (idle screen, no continuous drawing).
READING: with this single pref change the sustained one-vCPU renderer spin is gone, consistent with the GL-on-emulated-GPU path being the sustained load. Backend not proven effective; one run each (n=1); first-minute spike + SystemUI ANR still occurred; no real-hardware or app-defect conclusion. Not a shipping change.
Ledger: 176+15 = 191 min = $1.15-$1.53.

## v389 run17-swwr-functional (TEST ISOLATION; not shipped-default proof)
Run 17 = original functional script on SWWR config (debug config file prefs gfx.webrender.all/software = true; config read != effective backend). Additions: settle (<=12 tries) before first UI drive; explicit handle_anr(): detects "isn't responding" dialogs, logs "ANR DIALOG #n", taps Wait (never Close app), counted separately - never counted as onboarding dismissal or healthy boot; backend log-line grep (count + first lines) in forensic steps. TIMING/CONTROL off. Any PASS here is on the software-WebRender test config only. Onboarding dismissal still needs a screenshot after the taps.
bash -n OK; stub suite 0 failures incl. swwr_happy.

## v390 run17-result (2026-11-03 18:29-18:50Z, run 41694313166, sha 8827bce15863b36a8ce55df79caf9cc62a81a7d1) SWWR TEST CONFIG, not shipped default
Failure (script 262s, no wedge): lines 5 PASS / 5 FAIL / 3 NOTRUN lines. Distinct: PASS install, launch, build identity, ext_installed, 9b (restart, no secure page shown, new identity evidence). FAIL: 2/3/4 address typing (3 lines = 1 check), 9a, fullscreen.
HEALTH: no ANR dialog (no "ANR DIALOG" lines), load 3.98-4.68 then 1.45, screenshots all worked (95-99 KB). Effective backend still not evidenced (backend-log-lines 1-2, empty content).
ONBOARDING: s01_launch viewed = "What should we call you?" + theme card present; steps "tapped Skip", "tapped Not now" (2); s01b_after_onboarding viewed = Tiwari start page, dialogs GONE. FIRST screenshot-verified onboarding dismissal (on SWWR test config).
ROOT CAUSE of the FAILs (ui.xml viewed): on the start page the native address bar (urlFrame/url) is INVISIBLE by design (MainActivity.kt:1267 INVISIBLE when home); the search input is the page's own web input, not in the a11y tree. Harness assumed id/url. = HARNESS defect, not an app defect. 9a/fullscreen fail downstream.
v390 harness fix: navtyped falls back to tapping the start-page search input at 32%/86.5% of screen when native url is absent; logged in steps.
Ledger: 191+21 = 212 min = $1.27-$1.70.

## v391 run18 (same SWWR test config + navtyped fix with verification)
navtyped: when native url absent, ratio tap derived from actual `wm size` (32%/86.5%), then logs wm size, mCurrentFocus and native_url_visible_after (the address bar becomes visible only if navigation happened); PASS for check 2 still requires the address on screen (seen tiwari://page) + Port evidence, so a tap is never assumed to be a navigation. Ledger 212 min = $1.27-$1.70 (+0.20 this run). Billing read 00:27 IST $0.24/$18.00.

## v392 run18 result + v393 run19 prep
Run 18 (41699117837, 8f27d6e6): healthy, 352s. PASS 7 / FAIL 7 lines / NOTRUN 3. navtyped worked (every typed address navigated). passgen address PASS; notes/tabs seen-read FAIL though logcat shows moz-extension page.html?p=notes/tabs loaded. ZERO port_accepted/refused/msg_ok in logcat: SecureBridge registered only the extension-wide delegate. Run 18 screenshots s02_* all black (cause unproven, not claimed FLAG_SECURE). f02 landscape 1280x768 seen; system "Viewing full screen / Got it" overlay blocked first Back (harness defect).
Run 19 changes (independent): app SecureBridge.attach(session) registers same delegate (acceptPort unchanged) on every tab session when Cfg.SECURE_PAGES; harness taps "Got it" (logged, f03) before Back. compileDebugKotlin OK, stub suite 0 failures; unit tests for BridgeGate/InternalDocs untouched (subset gradle run died from daemon memory, not rerun).
Billing read 01:01 IST: included usage $0.31 (compute $0.24, storage $0.07), unchanged = unreflected. Ledger runs 6-18 ~233 min ~ $1.4-1.9 + run19 worst $0.20 << $12.30.

## v394 run19 result (41704371008, 3999f0b4, SWWR test config)
SUMMARY pass=8 fail=6 notrun=3, 366s, healthy. NEW PASS: fullscreen leave restored (logcat "fullscreen off requestedOrientation=-1"; f03 landscape after dismissing system Got it). Orientation restore evidenced on emulator test config only.
Secure pages still no port: zero port_accepted/refused/msg_ok, and secure_session_delegate never logged (pending path logs nothing; the delegate did not produce a connection). NEW EVIDENCE: GeckoConsole "Native manifests are not supported on android" (NativeManifests.sys.mjs via ExtensionParent.openNative from recvPortConnect) fires at the same second as each secure page load (19:42:35, 19:43:13, 19:44:25, 19:45:27). So the extension page's browser.runtime.connectNative went to desktop NativeApp path, never to the app. Session delegate hypothesis from run 18 is NOT the (sole) cause. Candidate cause (hypothesis, from log + memory of GeckoView, not verified): GeckoView routes connectNative to the app only for background contexts (avatar bg.js) and content scripts with nativeMessagingFromContent (vspeed), not for an extension page in a tab.
Ledger: 19 runs 283+~21 min; billing read 01:08 gross $1.53, discounts $0.31.

## v395 run20 prep: geckoViewAddons single-variable test
SOURCE (read): firefox ExtensionParent.sys.mjs openNative(): `if (context.extension.hasPermission("geckoViewAddons")) return new GeckoViewConnection(...) else if (sender.verified) return new NativeApp(...)` (NativeApp = desktop native-manifest path = the observed "Native manifests are not supported on android"). GeckoView docs (mobile/android/docs/geckoview/consumer/web-extensions.md): connectNative/sendNativeMessage only available when geckoViewAddons is in the manifest; nativeMessagingFromContent only for content scripts; both privileged/built-in only. secure/manifest.json had only nativeMessaging -> explains zero port lines in runs 18/19 (also means the session-delegate change was not the blocker). Note: avatar/manifest.json (account check bg.js) also lacks geckoViewAddons - same risk, not tested.
Missing attach log explained from code: attach() ran before ext ready -> pending list path, which logged nothing. Now logs secure_session_delegate_late / _failed.
Change (single variable + logs): secure manifest permissions = nativeMessaging + geckoViewAddons (NOT nativeMessagingFromContent, no content scripts). acceptPort, token, private-mode, refusal unchanged. New SecureManifestTest 2/0; BridgeGateTest passes. Billing read 01:34: gross $1.65, discounts $0.31.

## v396 run20 result + v397 run21 prep
Run 20 (41709473582, 0ab97f76, SWWR test config): pass=11 fail=3 notrun=3, 316s. With secure manifest + geckoViewAddons: secure_session_delegate_late, port_accepted + msg_ok op=ready for notes and tabs, leave x2 + port_disconnect_wiped on leaving (log evidence). Fullscreen on(6)/off(-1) PASS by log.
RETRACTION: every earlier "check 2 PASS for passgen" (runs 17-20 where applicable) is INVALID: tiwari://passgen is not an address (unknown-address toast 20:15:35, no page load); real address tiwari://password-generator. Typed text != navigation. Passgen has never been verified in-tab. notes/tabs check-2 FAIL cause unproven (no per-page ui.xml saved).
Native-manifest errors (14 lines): all at app start/restart (20:13:26, 20:13:30, 20:17:07-08), none at page-load time; each batch directly follows "releasePendingMessages extension=avatar@tiwari.local nativeApp=tiwariAccount". avatar manifest lacks geckoViewAddons -> same openNative branch. Attribution = strong correlation, not proof. Product implication (unverified): account-avatar check native port may not work in any build. Not changed in run 21 (behavior/privacy change, reported to main).
Run 21 (harness+test logging only): check 2 reads the url element text (log addrbar(addr)=[..], ui-<page>.xml saved, moz-extension anywhere in dump = FAIL); passgen uses password-generator; dumpsys window saved win-<page>.txt (informational); app logs secure_flag applied/window_has (test build only). Stub suite 0 failures; compileDebugKotlin OK. Billing read 02:06: gross $1.91, discounts $0.31.

## v398 run21 result + run22 prep (02:35 IST)
Run 21 (41714315234, 82f870a7): pass11 fail3 notrun3. notes/tabs/passgen port_accepted+ready+leave/wipe PASS. addrbar showed moz-extension://.../page.html?p=<name> (real defect). secure_flag applied=true on secure pages (readback only). Fix: secureAddressOf(u, base) display-only, exact installed base origin+page.html, allowed names only; used only for urlBox text. SecureAddressTest 2 (many spoof cases) pass. Avatar activation stays OFF. Billing 02:32 IST: gross $2.17, included $0.31, Copilot $0, additional $0.

## run22 result (02:54 IST)
Run 41718112631 (35fccda3): infra abort, "adb device offline" after 1s at install, 0 checks run, no evidence about the app. Retried with empty commit (same source) as run 23.

## v399 run23 result (03:18 IST)
Run 41721490482 (150206f0, source = 35fccda3/v398): pass14 fail0 notrun3, 265s. addrbar(notes|tabs|password-generator)=[tiwari://...] no moz-extension. Port accepted+ready+leave/wipe for all 3. Fullscreen on 6 / off -1 (log). SWWR test config only. NOTRUN unchanged: checks 5-8,10, 3b refusal, paging>62000, port-drop, shipped default flags. Screens s02_* still black (FLAG_SECURE readback applied=true; no render claim).

## v400 run24 prep: gate 3b device probes (03:23 IST)
TEST_BUILD-only: intent com.tiwari.browser.TEST_PROBE_STALE -> probeStaleSecure() loads our secure page in a detached non-current session (logs probe_stale_attempt; expected port_refused, no accept, no msg_ok). secure_private_refused log in openInternal when a private tab asks for notes/tabs (app-level refusal, not Port). Harness: stale probe + private tab checks, honest NOTRUN for hostile-sender cases (host-tested only), port-drop and paging still NOTRUN. Stub suite 0 failures, compile OK. Not device-verified.

## v401 run24 result + run25 prep (03:55 IST)
Run 24 (41726002359, aa29842a): pass15 fail1. 3b stale PASS: probe_stale_attempt -> port_refused, no accept/msg_ok (genuine). 3b private FAIL no verdict: typing on private start page did not navigate (no screenshot, typed != navigation). Billing/Budgets 03:25: Actions budget $0.00 / $0.00 "100% Usage blocked" (also Codespaces, Packages, Git LFS, AI credits); gross 2.21 headline/2.34 repo.
Prep: private harness loads a web page in the private tab first and proves navigation via addrbar; screenshots on all branches. Port-drop probe (TEST_PROBE_RELOAD) + port_drop_state readback (port null, token empty, secure state empty, auth gen bumped). No secret held, pending-request/late-message handling remain host-tested.

## v402 run25 result (04:27 IST)
Run 41730910279 (84994469): pass14 fail2 notrun3. Port drop PASS (probe_reload_attempt -> port_disconnect_wiped + port_drop_state all true, fresh ready). 3b stale PASS again. Private FAIL no verdict: p00/p01 screenshots show a real private tab ("Private tab", count 2) but typed text did not navigate: private start page input is at ~45% height, harness taps 86.5% (normal page). Fix: NAVY=453. Fullscreen FAIL: harness landed back in private tab after two Backs closed the normal tab (not an app defect, unproven), now one Back. UI dumps (accessibility, not pixels): notes "No notes yet..", passgen shows title+generated password text+Make a new one/Copy, tabs shows "No tabs" while 1 tab open: possible defect OR placeholder before data (dump taken before settle). Harness now waits ready+4s before dump.

## v403 run26 prep (04:30 IST)
Harness: private NAVY=453 with proven web navigation, one Back after port drop, UI dump after ready+4s. New TEST_BUILD-only intent TEST_SEED_NOTES (60 synthetic SAMPLE-fixture-not-real notes ~2000 chars, ~120,000 bytes) and doc_reply bytes log; harness paging check: Next page tap, different non-overlapping notes via UI text, largest reply <= 62,000. Stub suite 0 failures; SecureNotes 13 compile OK. Not device-verified.

## v404 run26 result + run27 prep (05:10 IST)
Run 26 (41735775881, 51912fed): pass17 fail1. PASS: private 3b (nav proven then secure_private_refused), fullscreen, port drop, stale 3b. FAIL paging: UI shows "Page 1 of 2 (items 1 to 38 of 60)" + Next page but tap produced no op=act; max reply 5768 B so 62,000 not exercised. DEFECT: secure Tabs page "No tabs": InternalDocs hosts (tabsHost, copySecret, ...) installed only in showDocPage; secure route bypasses. Fix: installDocHosts() called from showDocPage and secure route; secure redraw=pushRefresh. Harness: tapact offset probe (0,-178,+178,-356; only a real op=act counts), tabs positive control "Tabs N" + unique PRIVMARK private page (site/privmark.html) absent from normal Tabs page. Stub 0 failures. Not device-verified. Open: record content of paging, 62,000 byte cap, callback gating/private passgen clipboard, lock-gated private segment.

## v405 run27 result (05:33 IST)
Run 41740939032 (3a0f0cce): pass19 fail0 notrun3. Tabs page now "Tabs 2 / Private 1 / New tab / Search..." (no "No tabs"), no PRIVMARK text in normal Tabs page. Paging: tapact off=0 (y610) no op=act; off=-178 (y432) produced op=act -> "Page 2 of 2 (items 39 to 60 of 60)" + Previous page + rows "SAMPLE-fixture-not-real note 22..": contiguous with page 1 (38 items = notes 60..23); page-1 rows were not exposed in the dump (unexplained). Max reply 5768 B: 62,000 cap not exercised. Finding: a11y/dump bounds of extension-page nodes are offset +178 px from where a tap lands (TalkBack explore-by-touch impact unproven). Pixels black (FLAG_SECURE). Still open: byte cap, callbacks gating, private passgen clipboard, lock-gated private segment, checks 5-8,10, shipped defaults, pixels.

## v406 (05:36 IST)
CORRECTION: the "178 px offset" finding is retracted; first tap at dump position may have worked asynchronously (harness waited 3s). Run 27 workflow conclusion = FAILURE: android-emulator-runner step timed out after 16 min at 00:00:42Z (artifact had been uploaded earlier, results 19/0/3, but workflow is not success; log has a tail of adb "could not connect to TCP port 5554" at 23:54:54Z, emulator teardown/hang unproven cause).
Changes: tapact = single timestamped tap at dump position, polls 12s for op=act, logs; page-1 scrolled dump; TEST_SEED_BIG_NOTES (3x20,000 chars) + byte-cap stage (20,000..62,000 reply bound); stubs happy_cap/capover; stub suite 33 ok 0 fail; compile ok.

## v407 run28 result (06:05 IST)
Run 41744477608 (6c28761b) completed FAILURE: artifact pass15 fail3 notrun0. Script exit 1 at 00:23:18Z, then `adb emu kill`, then emulator-runner step hung until its 16-min timeout at 00:28:28Z (same pattern as run 27: teardown hang after the script finished; cause unproven but it is after my script). Fails: byte-cap (tap at y=1262 on a note row that is only a 3px sliver at the screen bottom: harness defect, no verdict), tabs-after-private (Back keys left the app; navtyped ran in com.android.messaging), ABORT script budget 540s (my added stage consumed time). tapact(Next page): clickable node [32,560][736,660] (center 384,610 in dump; tap-time dump gave y=467) - no op=act within 12s; tap at -178 (y=289, above the WebView top 356 in the dump!) gave op=act after ~2s. Reproduced with polling; unexplained. Hypothesis (unproven): dynamic toolbar hide/scroll shifted drawn content while a11y bounds stayed (my page-1 scroll swipe preceded it). Page-1 scrolled dump has records "SAMPLE-fixture-not-real note 60/59/58" with timestamps (page-1 record text now evidenced for 3 rows).

## v408 (06:10 IST) harness fixes after run 28 (no push)
Reconciliation: Next page clickable node [32,560][736,660] centre 384,610 (p1 dump); inner text node [64,591][208,629]. Run 28 tap-time dump gave y=467 (a different, scrolled state than the p1 dump), so the 289 = 467-178 tap is NOT derived from the quoted bounds. Offset claim: not established; correct-bounds tap failure not shown. tapact now logs the contemporaneous node bounds (clickable + text), WebView and urlbar bounds, the exact tap and offset. No swipe before the paging tap. Byte-cap: swipe note into view; app brought to foreground before tabs stage; budget 570. Cleanup now also pkill http.server 8000 / adb logcat and adb kill-server: run 28 log ends with "Terminate orphan process" java, adb, bash, python3 (hypothesis: harness helpers lingered through emulator-runner teardown; unproven). Stub suite 44 ok / 0 fail.

## v409 run29 result (06:28 IST)
Run 41748742622 (a11b83bb) completed SUCCESS (job 00:41:54Z-00:56:58Z, ~15 min): artifact pass20 fail0 notrun3 elapsed 527s. Shutdown tail gone (cause unproven: helper cleanup is one candidate, single run). Byte-cap PASS: opened 20,000-char note, max reply 20,913 B (within-budget only). Tabs-after-private PASS (UI text). tapact(Next page): tap-time dump clickable [32,560][736,660], tapped 384,610 (centre) -> no op=act in 12s; second tap 384,432 (-178) -> op=act in 2s. Big note: tap at dump centre 384,805 -> op=act in 2s. So a correct-bounds tap on Next page did not act within 12s (reproduced across 27-29), but another node tapped at its dump centre worked. Cause unknown; candidates: the DOM button is narrower than the wide a11y node (text node 64..208), first-tap focus behaviour, or late delivery. Next: tap text-node centre 136,610 first.

## v410 (06:34 IST) guarded synthetic flag-off pixel test (not pushed yet)
Cfg.DIAG_FLAG_OFF = BuildConfig.DEBUG && TEST_SECURE && TEST_FLAGOFF (env TIWARI_TEST_FLAGOFF=1). applySecureFlag leaves FLAG_SECURE off only then; red banner "DIAGNOSTIC TEST BUILD - FLAG_SECURE OFF - SYNTHETIC DATA ONLY"; onCreate check(TEST_BUILD && DEBUG). build.gradle.kts refuses any release/bundle task when the env var is set (dry-run verified: BUILD FAILED with message). DiagFlagOffTest 4/4. Workflow emulator-pixel.yml on branch test-pixel (separate from test-v338): builds flag-off APK then control APK (flag on), emu-secure.sh PIXEL=1: phase A flag-off (identity log, banner, seed 60 synthetic notes, notes screenshot, tapact variants with a screenshot after each), phase B uninstall + control APK (diag_flag_off=false, secure_flag applied=true, screenshot expected blank). tapact variants: node centre, text-node centre, -178. Stub suite 44 ok/0 fail (PIXEL path itself not stub-tested). No privacy claim from the flag-off run.
