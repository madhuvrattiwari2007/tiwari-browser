#!/bin/bash
# Local regression scenarios for tools/emu-secure.sh using a STUB adb. These test the script's shell control flow only
# (no vacuous PASS, aborts, timeouts, exit codes). They prove NOTHING about the app, the secure route or a real emulator.
cd "$(dirname "$0")/.."; ROOT=$PWD; FAILS=0
run(){ # scenario expected_exit [budget] must_match... ; -x pattern means must NOT match
  local sc=$1 want=$2; shift 2
  case "${1:-}" in ''|*[!0-9]*) ;; *) local BUDGET=$1; shift;; esac
  local W=$(mktemp -d); mkdir -p $W/stub $W/apk; ln -s $ROOT/tools $W/tools; touch $W/apk/a.apk
  ( cd $W; PATH=$ROOT/tools/test/stubs:$PATH STUB=$W/stub SCEN=$sc AAPT=$ROOT/tools/test/stubs/aapt APK=$W/apk/a.apk EMU_FAST=0.05 EMU_BUDGET=${BUDGET:-60} EXT_ONLY=${EXT:-0} REQUIRE_FOCUSED=${REQ:-0} STAGES=${STG:-${STAGES:-R,W,K,5b,C,X,L}} EMU_WAIT_BOOT=2 EMU_A_TIMEOUT=${ATO:-40} EMU_INSTALL_TIMEOUT=${ITO:-200} timeout 120 bash tools/emu-secure.sh > run.out 2>&1; echo $? > rc )
  local rc=$(cat $W/rc) res=$W/out/result-secure.txt; local okk=1
  [ "$rc" = "$want" ] || { echo "  exit $rc, wanted $want"; okk=0; }
  while [ $# -gt 0 ]; do if [ "$1" = -x ]; then grep -Eq -- "$2" $res && { echo "  must NOT match: $2"; okk=0; }; shift 2; elif [ "${1#STEPS:}" != "$1" ]; then grep -Eq -- "${1#STEPS:}" $W/out/steps.txt || { echo "  steps missing: ${1#STEPS:}"; okk=0; }; shift; elif [ "${1#STEPS-NOT:}" != "$1" ]; then grep -Eq -- "${1#STEPS-NOT:}" $W/out/steps.txt && { echo "  steps must NOT match: ${1#STEPS-NOT:}"; okk=0; }; shift; else grep -Eq -- "$1" $res || { echo "  missing: $1"; okk=0; }; shift; fi; done
  if [ $okk = 1 ]; then echo "ok   $sc"; rm -rf $W; else echo "FAIL $sc"; K=$ROOT/out/failed-scenarios/$sc-$(date +%Y%m%d-%H%M%S); mkdir -p $K; cp -r $W/out $K/ 2>/dev/null; cat $W/rc > $K/exit-status.txt 2>/dev/null; echo "  log preserved: $K"; sed 's/^/    | /' $res | head -20; FAILS=$((FAILS+1)); rm -rf $W; fi
}
run clip_notap 0 400 "^NOTRUN: check 8 \\(clipboard\\): no Copy control responded" -x "^FAIL"
run clip_noreadback 0 400 "^NOTRUN: check 8 \\(clipboard\\): copy action fired .* read-back did not run" -x "^FAIL"
run crash_dumper_noise 0 400 "^PASS: check 10 \\(storage\\): COMPLETE scan" "^INFO: all 1 sentinel logcat" "STEPS:unexplained=0" -x "^FAIL: check 10"
run lock_happy 0 400 "^PASS: check 8 \\(lock prompt\\)" "STEPS:prefs written as uid" -x "^FAIL"
run clip_nowrite 0 400 "^NOTRUN: check 8 \\(clipboard\\): copy action not established" -x "^FAIL" -x "^PASS: check 8 \\(clipboard\\)"
run clip_mismatch 1 400 "^FAIL: check 8 \\(clipboard\\): read-back ran but did NOT match" -x "^PASS: check 8 \\(clipboard\\)"
run crash_hits 1 400 "^FAIL: check 10: sensitive content in app storage: files holds sentinel=" -x "^PASS: check 10 \\(storage\\)"
run lock_noprompt 0 400 "^NOTRUN: check 8 \\(lock prompt\\): no credential prompt" -x "^PASS: check 8 \\(lock prompt\\)" -x "^FAIL: check 8 \\(lock prompt\\)"
run lock_leak 1 400 "^FAIL: check 8 \\(lock prompt\\): credential prompt shown BUT private page content readable" -x "^PASS: check 8 \\(lock prompt\\)"
CONTROL=1 EMU_CTRL_ITERS=5 run control 0 "^CONTROL: app-free" "^PASS: test APK installed" -x "^PASS: app launched" -x "^PASS: check" -x "^FAIL"
TIMING=1 run timing 0 "^TIMING: no-tap" "^PASS: app launched" "^PASS: build identity" -x "^PASS: check 2" -x "^FAIL"
SWWR=1 TIMING=1 run timing_swwr 0 "^TIMING: no-tap" "^PASS: app launched" -x "^FAIL"
SWWR=1 run swwr_happy 0 "^PASS: check 2: address bar element shows tiwari://notes" "^PASS: check 9b" -x "^FAIL"
BUDGET=1 EMU_FAST=0.6 run happy 1 "^FAIL: ABORT: script budget" 
EXT=1 run kill_page_alive 0 400 "^NOTRUN: check 5: page death NOT established" "^PASS: check 5b" "STEPS:page-death correlation:" "^NOTRUN: check 10 \\(crash\\): no verified crash target" -x "^FAIL: check 5" -x "^PASS: check 5:"
echo "scenario failures: $FAILS"; [ $FAILS = 0 ]
