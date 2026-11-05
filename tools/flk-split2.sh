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
run capover 1 "^FAIL: byte cap: largest reply 70000" -x "^PASS: byte cap"
run noapp 1 "^FAIL: ABORT: launch failed: am start reported an error" -x "^PASS: check" -x "^PASS: app launched"
run launchfail 1 "^FAIL: ABORT: launch failed: app process never appeared" -x "^PASS: check" -x "^PASS: build identity"
run background 1 "^FAIL: ABORT: launch failed: app not in the foreground" -x "^PASS: check"
run boot_hang 1 "^FAIL: ABORT: boot timeout: no device" -x "^PASS"
run bootnever 1 "^FAIL: ABORT: boot timeout: sys.boot_completed never 1" -x "^PASS"
run nometa 1 "^FAIL: ABORT: APK or aapt missing|could not read package" -x "^PASS"
run installfail 1 "^FAIL: ABORT: install failed" -x "^PASS: check"
ATO=1 ITO=15 run install_slow 0 "^PASS: test APK installed" "^PASS: app launched" -x "^FAIL"
ITO=2 run install_timeout 1 "^FAIL: ABORT: install timed out: adb install rc=124" -x "^PASS: test APK installed" -x "^PASS: check"
run install_offline 1 "^FAIL: ABORT: install failed \\(adb error\\): adb install rc=1 .*device offline" -x "^PASS: test APK installed"
run install_nosuccess 1 "^FAIL: ABORT: install failed \\(no Success in output\\)" -x "^PASS: test APK installed"
run install_nopkg 1 "^FAIL: ABORT: install reported success but package .* not in pm list" -x "^PASS: test APK installed" -x "^PASS: app launched"
ATO=1 ITO=2 run install_slow 1 "^FAIL: ABORT: install timed out" -x "^PASS: test APK installed"
run onboarding 0 "^PASS: check 2: address bar element shows tiwari://notes" "^PASS: app launched" -x "^FAIL"
echo "scenario failures: $FAILS"; [ $FAILS = 0 ]
