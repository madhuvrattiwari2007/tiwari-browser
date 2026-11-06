#!/bin/bash
# Called only by emu-secure.sh's whole-lifetime supervisor. No app mutation.
set -u
TOTAL=$1
RESERVE=${EMU_CLEANUP_RESERVE:-60}
CLEAN=${EMU_CLEANUP_CAP:-45}
WORK=$((TOTAL-RESERVE))
[ "$WORK" -gt 0 ] && [ "$CLEAN" -lt "$RESERVE" ] || exit 9
T0=$SECONDS
printf 'lifetime: total=%ss work=%ss cleanup_cap=%ss reserve=%ss\n' "$TOTAL" "$WORK" "$CLEAN" "$RESERVE" >> out/steps.txt
timeout --signal=TERM --kill-after=2 "$WORK" bash tools/emu-secure.sh
RC=$?
if [ "$RC" = 124 ] || [ "$RC" = 137 ]; then
  echo "FAIL: ABORT: whole-lifetime work window exhausted; remaining checks NOTRUN (no acceptance verdict)" >> out/result-secure.txt
  for c in 'check 9c' 'check 5' 'check 5b' 'check 6/7' 'check 8 (clipboard)' 'check 10' 'check 8 (lock prompt)' 'check 11' 'check 12 (F functional samples)'; do
    grep -qF ": $c:" out/result-secure.txt || echo "NOTRUN: $c: lifetime work timeout; no verdict" >> out/result-secure.txt
  done
  echo "SUMMARY pass=$(grep -c ^PASS out/result-secure.txt) fail=$(grep -c ^FAIL out/result-secure.txt) notrun=$(grep -c ^NOTRUN out/result-secure.txt) elapsed=$((SECONDS-T0))s" >> out/result-secure.txt
  RC=1
fi
# Independent cleanup container: individual hangs cannot consume more than their own short cap,
# and the enclosing cap bounds their sum even if local commands or signal handling misbehave.
timeout --signal=TERM --kill-after=2 "$CLEAN" bash tools/emu-cleanup.sh
CC=$?
echo "lifetime: cleanup_rc=$CC verdict_rc=$RC total_elapsed=$((SECONDS-T0))s budget=${TOTAL}s" >> out/steps.txt
[ "$CC" = 0 ] || RC=1
exit "$RC"
