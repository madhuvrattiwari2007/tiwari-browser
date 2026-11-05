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
EXT=1 run appkill_noaccept 1 400 "^FAIL: check 5b: secure text visible after a full app-process kill WITHOUT any fresh Port accept" "^NOTRUN: check 5: page death NOT established" -x "^PASS: check 5b"
EXT=1 run appkill_notext 0 400 "^PASS: check 5b: after a full app-process kill no secure text appeared" "^PASS: check 5: after a confirmed secure-page death" -x "^FAIL"
EXT=1 run clip_drift 0 400 "^PASS: check 8 \\(clipboard\\)" "STEPS:variant -178: node absent in this dump; reusing bounds 200 620" "STEPS:verified same addr=\\[tiwari://password-generator\\]" -x "^FAIL" -x "^NOTRUN: check 8 \\(clipboard\\)"
EXT=1 run clip_drift_changed 0 400 "^NOTRUN: check 8 \\(clipboard\\): no Copy control responded" "STEPS:reuse refused: addr=\\[tiwari://other-page\\]" -x "^FAIL"
EXT=1 run clip_emptydump 0 400 "^PASS: check 8 \\(clipboard\\)" "STEPS:empty-hierarchy dump" "STEPS:tapped 200,442 variant=-178" -x "^FAIL"
EXT=1 run clip_emptydump_stuck 0 400 "^NOTRUN: check 8 \\(clipboard\\): no Copy control responded" "STEPS:re-dump 2/2" -x "^FAIL" -x "^PASS: check 8 \\(clipboard\\)"
STAGES=C EXT=1 run only_clip 0 400 "^PASS: check 8 \\(clipboard\\)" "^STAGES: C$" "STEPS:STAGES filter active" -x "^PASS: check 6/7" -x "^PASS: check 5" -x "^NOTRUN: check 5:" -x "^PASS: check 10" -x "^PASS: check 8 \\(lock" -x "^FAIL"
STG=P EXT=1 run pages_all 0 400 "^PASS: check 11 \(notes\)" "^PASS: check 11 \(offline\)" "^PASS: check 11 \(passgen\)" "^PASS: check 11 \(tabs\)" "^PASS: check 11 \(history\)" "^PASS: check 11 \(bookmarks\)" "^PASS: check 11 \(read_later\)" "^PASS: check 11 \(closed\)" "^PASS: check 11 \(sessions\)" "^PASS: check 11 \(downloads\)" "^PASS: check 11 \(reminders\)" "^PASS: check 11 \(perms\)" "^PASS: check 11 \(blocked\)" "^PASS: check 11 \(homepage\)" "^PASS: check 11 \(privacy\)" "^PASS: check 11 \(browsing\)" "^PASS: check 11 \(calc\)" "^PASS: check 11 \(linkclean\)" "^PASS: check 11 \(qrcode\)" "^PASS: check 11 \(startsites\)" "SUMMARY pass=[0-9]+ fail=0" -x "^FAIL" -x "^NOTRUN: check 11"
STG=P EXT=1 run pages_wrongname 1 400 "^FAIL: check 11 \(history\): no ready for the resolved page" "^PASS: check 11 \(bookmarks\)" -x "^PASS: check 11 \(history\)"
STG=P EXT=1 run pages_nodoc 1 400 "^FAIL: check 11 \(downloads\): ready seen but NO doc_reply" "^PASS: check 11 \(sessions\)" -x "^PASS: check 11 \(downloads\)"
EXT=1 run clip_dialog 0 400 "^PASS: check 8 \\(clipboard\\)" "STEPS:modal dialog covering the page" "STEPS:dialog dismissed after 1 BACK\\(s\\); intended page nodes verified back" "STEPS:tapped 200,442 variant=-178" -x "^FAIL"
run k_recreate 0 400 "^PASS: check 5: after a confirmed secure-page death" "STEPS:RECREATED as pid" -x "^FAIL"
run k_eperm 0 400 "^NOTRUN: check 5: page death NOT established" "STEPS:rc=1 .process class untestable" -x "^PASS: check 5"
STG=K,X EXT=1 run x_crash_clean 0 400 "^PASS: check 10 \\(crash format\\)" "STEPS:sending SIGSEGV to verified host" -x "^FAIL"
STG=K,X EXT=1 run x_crash_leak 1 400 "^FAIL: check 10 \\(crash\\): produced crash artifact" -x "^PASS: check 10 \\(crash format\\)"
echo "scenario failures: $FAILS"; [ $FAILS = 0 ]
