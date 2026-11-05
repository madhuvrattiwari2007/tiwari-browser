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
STG=K,X EXT=1 run x_crash_noartifact 0 400 "^PASS: check 10 \\(crash\\): real SIGSEGV confirmed .* but NO crash artifact appeared" -x "^FAIL"
EXT=1 run x_leak_cache 1 400 "^FAIL: check 10: sensitive content in app storage: cache holds" -x "^PASS: check 10 \\(storage\\)"
EXT=1 run x_unreadable 0 400 "STEPS:storage scope cache UNREADABLE" -x "^PASS: check 10 \\(storage\\)" -x "^FAIL"
run x_leak_store 1 400 "^FAIL: check 10: sensitive content in app storage: files holds" -x "^PASS: check 10 \\(storage\\)"
EXT=1 run x_scan_gerr 0 400 "STEPS:scan of files errored" -x "^PASS: check 10 \\(storage\\)" -x "^FAIL"
EXT=1 run x_leak_6hits 1 400 "^FAIL: check 10: sensitive content in app storage: files holds sentinel=6" "STEPS-NOT:files/mozilla/f6" -x "^PASS: check 10 \\(storage\\)"
EXT=1 run x_dir_race 0 400 "STEPS:enumeration of files errored" -x "^PASS: check 10 \\(storage\\)" -x "^FAIL"
echo "scenario failures: $FAILS"; [ $FAILS = 0 ]
