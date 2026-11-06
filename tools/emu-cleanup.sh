#!/bin/bash
# Read-only final snapshot, then disposable emulator teardown. Partial output is retained.
cp site.log out/site.log 2>/dev/null || true
touch out/.logcat-stop
timeout --signal=TERM --kill-after=1 "${EMU_CLEAN_PROBE:-8}" adb logcat -d -t 1500 > out/logcat_tail.txt 2>&1
printf 'cleanup: logcat rc=%s\n' "$?" >> out/steps.txt
timeout --signal=TERM --kill-after=1 "${EMU_CLEAN_PROBE:-8}" adb emu kill > out/cleanup-emu.txt 2>&1
printf 'cleanup: emu kill rc=%s\n' "$?" >> out/steps.txt
timeout --signal=TERM --kill-after=1 "${EMU_CLEAN_PROBE:-8}" adb kill-server > out/cleanup-adb.txt 2>&1
printf 'cleanup: adb kill-server rc=%s\n' "$?" >> out/steps.txt
# Only disposable qemu guest processes. The supervisor itself never matches.
pkill -9 -x qemu-system-x86_64 2>/dev/null || true
exit 0
