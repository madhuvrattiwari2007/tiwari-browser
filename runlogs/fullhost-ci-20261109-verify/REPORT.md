# Full host unit suite - CI verification GREEN (2026-11-09, run 42563137238)

- Branch: ci-unittest-v338 @ 9d0b949 = b444655 (app source) + d8fc690 (test-only passgen isolation fix) + 3 CI-only commits (TIWARI_TEST_HEAP=3g)
- Runner: ubuntu-latest, JDK 17 temurin, Gradle 9.8.2, suite-in-one-JVM, BUILD SUCCESSFUL in 6m34s
- Outcome: COMPLETE GREEN
- Counts (JUnit XML artifact 13649629503):
  - Repo test source: 226 .kt files under browser/src/test (durable count; supersedes the stale "220" approximation used before Nov 9)
  - Classes executed: 419 distinct test classes (every declared concrete test class; 17 declared names without XML are 10 abstract bases + 7 fakes/helpers)
  - Tests: 1333 executed = 1333 pass / 0 failed / 0 errors / 0 skipped
- Sequence: run 1 (512m heap) 503 run, 6 OOM -> heap fix; run 2 (3g) 1333 run, 3 passgen failures -> test isolation fix d8fc690; run 3 green.
- Root-cause record for run 2: process-global pgOn/pgLen not reset by clearDraft/wipeSecure (pgCur only);
  FixtureDumpTest left all pools off; later passgen renders showed the 39-char empty-pool error string.
  App semantics unchanged; fix is in tests only (explicit state setup + pool restore).
- Cost: 3 runs today ~26 min ubuntu-latest total (~$0.21 gross), included allowance, billed $0, $5 reserve intact.
- Gate status: host all-tests gate MET for source b444655+tests d8fc690. Device gates remain NOTRUN
  (secure-route 10 checks, orientation, rename dialog, DNS effect, clear-on-start, Android 8-17 smoke): no APK readiness from this result alone.
