#!/bin/bash
# check-stages.sh - static STAGES selection validator. Runs on the runner BEFORE any emulator/image work
# (fail fast, free). Validates: every requested token is a known stage, every requested token has a
# stage_on path in tools/emu-secure.sh (no unreachable filter), the F/FM nesting guard is present, and
# EXT-gated stages are only requested with EXT_ONLY=1.
cd "$(dirname "$0")/.."
S="${STAGES:-R,W,K,5b,C,X,L}"; KNOWN="R W K 5b C X L P F FM"
for t in $(echo "$S" | tr ',' ' '); do
  ok=0; for k in $KNOWN; do [ "$t" = "$k" ] && ok=1; done
  [ $ok = 1 ] || { echo "INVALID STAGES token: [$t] (known: $KNOWN)"; exit 1; }
  grep -q "stage_on $t" tools/emu-secure.sh || { echo "STAGES token [$t] has NO stage_on path in tools/emu-secure.sh (selection would be silently unreached)"; exit 1; }
done
grep -q 'if stage_on F || stage_on FM; then' tools/emu-secure.sh || { echo "F/FM nesting guard missing: FM is unreachable when F is not also requested"; exit 1; }
case ",$S," in *,5b,*) [ "${EXT_ONLY:-0}" = 1 ] || { echo "5b requested but EXT_ONLY=${EXT_ONLY:-0} (stage 5b is EXT-gated and would be skipped)"; exit 1; };; esac
echo "STAGES selection valid: [$S] - every requested stage has a reachable path; each must emit begin/done lines plus its check inventory at runtime"
