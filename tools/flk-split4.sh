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
run swipe_miss 0 400 "^NOTRUN: check 9c \\(swipe-away wipe\\): the overview up-swipe did not remove the task" -x "^PASS: check 9c"
REQ=1 run req_missing_ext 1 "^FAIL: ABORT: FOCUSED-MODE ASSERTION FAILED: REQUIRE_FOCUSED=1 but EXT_ONLY='0'" "^NOTRUN: check 9c" "^NOTRUN: check 5" "^NOTRUN: check 8 .clipboard" "^NOTRUN: check 10" "SUMMARY pass=0 fail=1" -x "^PASS" 
REQ=1 EXT=yes run req_wrong_value 1 "^FAIL: ABORT: FOCUSED-MODE ASSERTION FAILED" -x "^PASS"
REQ=1 run req_missing_ext 1 -x "PASS: test APK installed" -x "PASS: app launched"
REQ=1 EXT=1 run req_focused_ok 0 400 "^MODE: EXT_ONLY=1 focused evidence run" "^EXPECTED EXT STAGES: R recents" "^SOURCE: sha=" "^ARTIFACT: sha256=" "^PASS: check 6/7 \\(recents\\)" "^PASS: check 9c" "^PASS: check 5:" "^PASS: check 8 \\(clipboard\\)" "^PASS: check 10" "^PASS: check 8 \\(lock prompt\\)" -x "^FAIL" -x "^PASS: check 2:"
REQ=0 EXT=1 run req0_focused 0 400 "^MODE: EXT_ONLY=1" "^PASS: check 5:" -x "^FAIL" -x "FOCUSED-MODE ASSERTION"
run baseline_mode_line 0 400 "^MODE: baseline .EXT_ONLY not set." "^SOURCE: sha=" -x "FOCUSED-MODE ASSERTION"
EXT=1 run ext_only 0 400 "^PASS: check 6/7 \\(recents\\)" "^PASS: check 9c \\(swipe-away wipe\\)" "^PASS: check 5: after a confirmed secure-page death" "^PASS: check 8 \\(clipboard\\)" "^PASS: check 10 \\(storage\\): COMPLETE scan" "^PASS: check 8 \\(lock prompt\\)" -x "^FAIL" -x "^PASS: check 2:" -x "^PASS: check 9b"
EXT=1 run recents_noopen 1 400 "^FAIL: check 6/7 \\(recents\\): unexpected foreground after APP_SWITCH" -x "^PASS: check 6/7" -x "^PASS: check 2:"
EXT=1 run refocus_fail 1 400 "^FAIL: check 5: notes not open for the kill test" -x "^PASS: check 5" "STEPS:app not in foreground, NO input sent"
EXT=1 run budget_abort 0 3 "^NOTRUN: check 6/7 .*not run, script budget" "^NOTRUN: check 8 .private-tab lock prompt" "^PASS: test APK installed" -x "^FAIL"
run kill_statetext 1 400 "^FAIL: check 5: secure text \\(SAMPLE sentinel\\) re-appeared after a CONFIRMED secure-page death WITHOUT a fresh Port" -x "^PASS: check 5"
run kill_notext 0 400 "^PASS: check 5: after a confirmed secure-page death no secure text re-appeared without a fresh Port" -x "^FAIL: check 5"
run kill_gpu_first 0 400 "^PASS: check 5: after a confirmed secure-page death the secure page text returned only WITH" "STEPS:process enumeration \\(main=" "STEPS:did not take .pid still alive"
run kill_notab 0 400 "^NOTRUN: check 5: page death NOT established" "STEPS:process enumeration \\(main=" -x "^PASS: check 5" -x "^FAIL: check 5"
echo "scenario failures: $FAILS"; [ $FAILS = 0 ]
