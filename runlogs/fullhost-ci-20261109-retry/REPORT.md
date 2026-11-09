# Full host unit suite - CI retry (2026-11-09, run 42561389139)

- Branch: ci-unittest-v338 @ 2b1c0f1 (b444655 app source + test-only CI commits; TIWARI_TEST_HEAP=3g)
- Runner: ubuntu-latest (7GB), JDK 17 temurin, Gradle 9.8.2; suite-in-one-JVM, 7m19s
- Outcome: COMPLETE RED - suite ran to completion ("1333 tests completed, 3 failed"), no OOM
- Counts (JUnit XML artifact 13650265128):
  - XML class files: 419 distinct test classes executed (every declared concrete test class ran;
    17 declared names without XML are 10 abstract base classes + 7 fakes/helpers, verified by source scan)
  - Repo test files: 226 .kt under browser/src/test
  - Tests: 1333 executed = 1330 pass / 3 failed / 0 errors / 0 skipped
- Run-1 comparison (run 42559980330, 512m heap): 503 executed = 496 pass / 6 OOM-fail / 1 skipped, 79 files ran.
  Retry fixed all 6 MediaAudioFocusTest OOMs (12/12 pass now); MenuStructureTest ran clean (7/7, prior skip gone).
- Remaining 3 failures (all passgen):
  1. RowActions3Test.passgenOptionChangesTheGeneratedCharset - AssertionError at RowActions3Test.kt:58
     (act(PASSGEN,"pg.copy") returned false; copy attempted before any generation in fresh test state)
  2. RowActions3Test.passgenLengthChoiceIsRespected - NullPointerException at RowActions3Test.kt:71
     (pg.copy act returned true but copySecret callback never fired; p null)
  3. SecureNotesTest.securePassgenGeneratesInMemoryHonoursOptionsCopiesSensitiveAndWipesOnLeave -
     AssertionError expected:<16> but was:<39> at SecureNotesTest.kt:60 (initial password 39 chars vs expected default 16)
  Hypothesis (labeled): shared global passgen state (InternalDocs/PasswordGen singletons) leaks across tests
  in one-JVM order, or pg.copy/pg.len semantics changed vs test expectations. Needs source-level fix; not infra.
- Cost: ~8 min ubuntu-latest, included allowance; billed $0, $5 reserve intact.
