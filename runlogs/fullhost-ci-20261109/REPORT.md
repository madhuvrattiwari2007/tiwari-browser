# CI full host suite run 1 (2026-11-09 09:36:56 IST) - INCOMPLETE RED (infrastructure OOM, not code verdict)

Run: https://github.com/madhuvrattiwari2007/tiwari-browser/actions/runs/42559980330 (job 128974050908)
Branch ci-unittest-v338 = b444655 (audio-focus fix) + test-only workflow commits. main/test-v338 untouched.
Trigger: GitHub UI dispatch in owner session (PAT lacks actions:write; REST dispatch 403). 45-min hard timeout; actual 6m27s build.
Billing gate read 09:34 IST: month gross $6.73, billed $0, 5/5 budgets Usage blocked. Run cost ~10 min Linux included allowance.

## Exact counts from JUnit XML (106 class files in xml/)
- Executed: 503 tests across 106 classes (79 of 220 test files): 496 passed, 6 failed, 0 errors, 1 skipped.
- All 6 failures = java.lang.OutOfMemoryError in MediaAudioFocusTest[26] (heap exhaustion; the 6 [34] variants PASSED). No assertion failures anywhere.
- 1 skipped = MenuStructureTest (pre-existing skip, unrelated).
- NOT RUN: 141 of 220 test files (OOM killed the test worker; classes after ~M never executed).
- Root cause: test JVM heap = build script default 512m; whole-suite-in-one-JVM exceeds it (same wall as the 2GB sandbox, hit later). The 7GB runner had free RAM; the heap cap, not the machine, was the limit.

## Follow-up (pending main approval)
One more bounded run with branch-local test heap raised (3g, marked test-only, CI branch only). No code change to app source.
