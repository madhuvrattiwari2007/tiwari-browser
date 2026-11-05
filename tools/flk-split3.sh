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
run onboarding_stuck 1 "^FAIL: check 2/3/4: could not type address for notes" -x "^PASS: check 2"
run noevidence 1 "^FAIL: ABORT: no build-identity evidence" -x "^PASS: check" -x "^PASS: build identity"
run uifail 1 "^FAIL: check 2/3/4: could not type address .*UI unreadable" "^FAIL: fullscreen" -x "^PASS: check 2" -x "^PASS: check 3/4" -x "^PASS: fullscreen"
run pullfail 1 "^FAIL: check 2/3/4: could not type address .*UI unreadable" -x "^PASS: check 2" -x "^PASS: check 3/4"
run mozvisible 1 "^FAIL: check 2: extension URL visible" -x "^PASS: check 2"
run noport 1 "^FAIL: check 3/4: no port/ready evidence" -x "^PASS: check 3/4"
run noleave 1 "^FAIL: check 9a: no new leave/wipe evidence" -x "^PASS: check 9a"
run nofs 1 "^FAIL: fullscreen: no landscape request evidence" -x "^PASS: fullscreen: entering"
run norestore 1 "^FAIL: fullscreen: no restore evidence" -x "^PASS: fullscreen: leaving"
run recents_noflag 1 400 "^FAIL: check 6/7 \\(recents\\): no fresh secure_flag" -x "^PASS: check 6/7"
run recents_noopen 1 400 "^FAIL: check 6/7 \\(recents\\): unexpected foreground after APP_SWITCH" -x "^PASS: check 6/7"
run refocus_fail 1 400 "^FAIL: check 5: notes not open for the kill test" -x "^PASS: check 5" -x "^PASS: check 8 \\(clipboard\\)" "STEPS:app not in foreground, NO input sent" "STEPS-NOT:native url hidden, tapped start-page search input"
run budget_abort 1 3 "^FAIL: ABORT: script budget" -x "^PASS: check 5" "^PASS: test APK installed"
run wipe_clean_happy 0 400 "^PASS: check 9c \\(swipe-away wipe\\)" -x "^FAIL"
run wipe_leak 1 400 "^FAIL: check 9c \\(swipe-away wipe\\): private content/address SURVIVED" -x "^PASS: check 9c"
echo "scenario failures: $FAILS"; [ $FAILS = 0 ]
