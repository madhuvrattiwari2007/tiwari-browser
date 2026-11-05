#!/bin/bash
# stagef-replay.sh - replays ACTUAL archived run-50 logcat lines (verbatim, incl. the padded TIWARI tag) through the
# REAL logcat -s tag filter and the REAL stage-F decision path. The tag-agnostic stub scenarios never reproduced the
# tag filter (run-50: identity NOTRUN was a harness tag-filter bug, proof sat unread in the buffer); these scenarios
# qualify that mechanism. Harness test only - it proves NOTHING about the app.
cd "$(dirname "$0")/../.."; FAILS=0
run(){ local sc=$1; shift; local okk=1 exp
  bash tools/test/stagef-stub.sh "$sc" > /tmp/replay-$sc.out 2>&1
  for exp in "$@"; do
    case "$exp" in
      STEPS:*) grep -Eq -- "${exp#STEPS:}" out/steps.txt || { echo "  steps missing: ${exp#STEPS:}"; okk=0; };;
      STEPS-NOT:*) grep -Eq -- "${exp#STEPS-NOT:}" out/steps.txt && { echo "  steps must NOT match: ${exp#STEPS-NOT:}"; okk=0; };;
      -x\ *) grep -Eq -- "${exp#-x }" /tmp/replay-$sc.out && { echo "  must NOT match: ${exp#-x }"; okk=0; };;
      *) grep -Eq -- "$exp" /tmp/replay-$sc.out || { echo "  missing: $exp"; okk=0; };;
    esac
  done
  if [ $okk = 1 ]; then echo "ok   $sc"; else echo "FAIL $sc"; sed 's/^/    | /' /tmp/replay-$sc.out | tail -22; FAILS=$((FAILS+1)); fi
}
# 1. positive fresh TIWARI private pagestops (the ACTUAL run-50 pair): full chain passes, evidence counter stays blind to pagestops
run replayfresh \
  '^PASS: check 12 \(F3 control\)' '^PASS: check 12 \(F3 readback\)' '^PASS: check 12 \(F refusal\)' '^PASS: check 12 \(F3 nonpersistence\)' \
  'STEPS:private identity lineage: priv=true pagestops 0 -> [1-9]' 'STEPS:private identity PROVEN app-side' \
  '^replay-selfcheck: priv=true pagestops: evp=4 ev=0' '-x ^FAIL' '-x ^NOTRUN'
# 2. stale baseline: pre-existing TIWARI priv=true lines are counted by the baseline and absorbed, never fresh proof
run replaystale \
  '^NOTRUN: check 12 \(F3 private\): no FRESH private identity evidence.*stayed at 2' \
  'STEPS:private identity lineage: priv=true pagestops 2 -> 2' \
  '^NOTRUN: check 12 \(F3 nonpersistence\): no verdict \(control=1 private=0' \
  '^replay-selfcheck: priv=true pagestops: evp=2 ev=0' '-x ^PASS: check 12 \(F refusal\)'
# 3. delayed line: lands after the 6-poll window -> not counted; a11y fallback carries the chain; the lines provably existed (injected late, not never)
run replaydelayed \
  '^PASS: check 12 \(F refusal\)' '^PASS: check 12 \(F3 nonpersistence\)' \
  'STEPS:private identity lineage: priv=true pagestops 0 -> 0' 'STEPS-NOT:private identity PROVEN app-side' \
  '^replay-selfcheck: priv=true pagestops: evp=4 ev=0' '-x ^FAIL'
# 4. wrong tag: run-50 inversion reversed - the actual pagestop bytes under TIWARI_EVIDENCE must be invisible to evp and visible to ev
run replaywrongtag \
  '^PASS: check 12 \(F refusal\)' '^PASS: check 12 \(F3 nonpersistence\)' \
  'STEPS:private identity lineage: priv=true pagestops 0 -> 0' 'STEPS-NOT:private identity PROVEN app-side' \
  '^replay-selfcheck: priv=true pagestops: evp=2 ev=2' '-x ^FAIL'
# 5. missing line: no tab, no pagestop -> identity NOTRUN, refusal never probed, nonpersistence no-verdict
run replaymissing \
  '^NOTRUN: check 12 \(F3 private\): no FRESH private identity evidence.*stayed at 0' \
  '^NOTRUN: check 12 \(F3 nonpersistence\): no verdict \(control=1 private=0' \
  '^replay-selfcheck: priv=true pagestops: evp=0 ev=0' '-x ^PASS: check 12 \(F refusal\)' '-x ^FAIL'
# 6. unexpected concurrent load: a FOREIGN priv=true pagestop (pid 2600) in the window passes the count, but the steps
#    record the ambiguity (PTID empty) and the refusal binding stops the chain loudly - no silent false PASS
run replayconcurrent \
  'STEPS:private identity lineage: priv=true pagestops 0 -> 1 .* PTID=\[\]' 'STEPS:private identity PROVEN app-side' \
  '^FAIL: check 12 \(F refusal\): no fresh secure_private_refused for THIS probe \(cur.priv unproven\)' \
  '^NOTRUN: check 12 \(F3 nonpersistence\): no verdict \(control=1 private=0' \
  '^replay-selfcheck: priv=true pagestops: evp=1 ev=0' '-x ^PASS: check 12 \(F3 nonpersistence\)'
echo "replay scenario failures: $FAILS"; [ $FAILS = 0 ]
