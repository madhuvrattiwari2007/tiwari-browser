# R1 retry run 42197579022 (5fbb91a, test-v338) - LFS route WORKED; harness wedged on uiautomator

Started 2026-11-06 09:46:37 UTC (15:16:37 IST); ~14 min wall; emulator ran ~10 min (bounded, 600s outer / 570s script budget).

## Positive release-runtime evidence (first ever on the pinned release bytes)
- relapk=success: Git LFS single-object pull in CI; downloaded-byte sha256 == pin 93400feb...768d45 (status.txt).
- ARTIFACT: sha256=93400feb...768d45, path recovery/artifact/tiwari-vc53-release.apk (result-secure.txt). EXACT signed vc53 bytes installed.
- PASS install: adb Success, com.tiwari.browser.one present (API 36, sdk=36 release=16).
- PASS launch: process running + resumed foreground.
- REL_TIER_LOGS: POSITIVE probe = 1 (2 real TIWARI pagestop lines in logcat_secure.txt, 09:51:30/09:51:32, success=true priv=false) - unconditional pagestop logging IS device-readable on release bytes, as source-predicted.
- DIAG=0 correctly badging-derived. Zero FATAL/ANR/force-finish in logcat.

## Failure (harness-level, NOT an app verdict)
- FAIL: ABORT at 570s script budget. steps.txt: uiautomator dump rc=2 on every attempt (+199s..+585s, 40s each);
  s01_launch screenshot bytes=0; forensic wedge declared +214s. App stayed alive (logcat clean, pagestops fine).
  INTERPRETATION: emulator/uiautomation-infrastructure wedge (dumps + screencap dead while app+logcat healthy),
  not evidence about app behavior either way. 8 transient 'device offline' adb warnings around boot.
- SUMMARY pass=2 fail=1 notrun=10 elapsed=588s. ALL F-stage checks NOTRUN. Zero visual evidence captured (screenshots 0 bytes).

## Cost
~14 min ubuntu-latest. Post-run billing state: see parent report (Actions gross + LFS panel re-read).

## Contents
Full run artifact (out/) + run-logs.zip (complete job logs). No APK bytes (kept out of out/ by design).
