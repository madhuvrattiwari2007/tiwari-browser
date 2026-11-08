# Full host-unit-suite attempt, 2026-11-08 night (IST) - UNFINISHED, documented gap

Scope: overnight local validation under the user's app-work request. Source under test: commit
b444655c3fdbc86589eeaef00c88c7f45628071f (test-v338 c3d45c9 + scoped audio-focus fix in
MediaService.kt + MediaAudioFocusTest.kt). No CI, no paid runner, no APK work.

## Result summary (no fake pass)
- :browser:compileDebugUnitTestJava **BUILD SUCCESSFUL in 4m 3s** (see compileA.log) at 23:28-23:32
  with -Xmx900m, workers.max=1. Production + all 220 test classes compile against b444655.
- Full-suite test execution: **unfinished, 0/220 classes completed with JUnit XML.** No test counts
  exist from tonight. Prior verified evidence remains the Nov-7 selected 25/25
  (runlogs/android17-audio-20261107/): MediaAudioFocusTest 12 executions + MediaFlow 8 +
  MediaNotification 5. Those 25 are NOT re-covered tonight.
- Device gates unmet (no Android17/OneUI9 runtime, no phone access/screenshot). No APK is ready;
  the all-tests gate is not satisfiable tonight.

## Test inventory
- test-class-inventory-220.txt: 220 *Test classes, ALL in :browser; :core and :viewer have no
  unit-test classes. ~1316 @Test annotations across the source set (annotation count is NOT the
  denominator; executed JUnit XML would be, and none was produced).

## What blocked the suite (resource, not code)
1. Attempt 1 (22:57, Xmx1100m): failed at compile - browser/ocr vendor files missing after sandbox
   wipe; restored via recovery/fetch-ocr.sh, all sha256 verified.
2. Attempt 2 (22:59, Xmx1100m): "Gradle build daemon disappeared unexpectedly" during Kotlin
   compile - OOM on the 2-core/2GB sandbox (load avg 21).
3. Attempt 3 (23:10, Xmx900m, workers=1, nice 10): compile survived, test execution began 23:12;
   at 23:19 daemon RSS 1.17GB + test worker (512m) RSS 541MB with 17MB available; the workspace
   box itself died and was recreated by ~23:26 (uptime reset, filesystem wiped). Zero result XMLs.
4. Chunked retry (parent-approved, TEST-ONLY heap knob below; compile isolated first): probe chunk
   of 10 classes launched 23:33 healthy (avail 918MB). Box suspended/rebooted mid-chunk
   (~23:34-23:44; /tmp preserved this time); gradle aborted with "Unable to connect to the child
   process 'Gradle Test Executor 1' ... timeout after 120.0 seconds" (probe-chunk.log). rc=1,
   0/220 done. Campaign then paused on parent instruction (no unbounded recovery, no keepalive
   polling, no repeated env rebuilds).

Conclusion: a full host-suite pass cannot be produced on this 2GB sandbox tonight: one-shot runs
OOM at compile+test overlap, and unattended chunked runs are killed by box suspension/recreation.
Compile-only success plus the Nov-7 selected-25 host evidence is the current verified state.

## TEST-ONLY local override (not shipping)
test-only-heap-knob.diff: browser/build.gradle.kts `maxHeapSize = System.getenv("TIWARI_TEST_HEAP")
?: "512m"` in the LOCAL working tree of /tmp/tb only. Default unchanged (512m); never committed to
test-v338; exists so chunked local runs can lower the test JVM heap. Marked per parent instruction.

## Environment recipe (rebuilt twice tonight, ~4 min each, no paid resources)
Temurin JDK17 (adoptium API), Gradle 9.8.2, cmdline-tools 11076708, sdkmanager platforms
android-36 + android-37.2, build-tools 37.0.0, platform-tools; local.properties sdk.dir=$HOME/bt/sdk;
recovery/fetch-ocr.sh for browser/ocr. Repo recovery: clone test-v338 (c3d45c9), copy the two
changed files from this backup branch (262ac49), commit with original author/timestamps reproduces
b444655 bit-for-bit (verified twice).
