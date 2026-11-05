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
run happy 0 400 "^PASS: app launched" "^PASS: check 2: address bar element shows tiwari://notes" "^PASS: check 9a" "^PASS: fullscreen: entering" "^PASS: fullscreen: leaving" "^PASS: check 9b" "^PASS: check 6/7 \\(recents\\)" "^PASS: check 5: after a confirmed secure-page death the secure page text returned only WITH a fresh Port" "^PASS: check 8 \\(clipboard\\)" "^PASS: check 10 \\(storage\\): COMPLETE scan" "^PASS: check 8 \\(lock prompt\\)" "^NOTRUN: check 7 \\(accessibility/autofill\\)" "SUMMARY pass=[0-9]+ fail=0" -x "^FAIL"
run happy_3b 0 "^PASS: check 3b \\(stale/non-current session\\)" "^PASS: check 3b \\(private tab\\)" "^NOTRUN: check 3b: hostile"
run noprobe 1 "^FAIL: check 3b \\(stale session\\): attempt made but NO port_refused" -x "^PASS: check 3b \\(stale"
run badaccept 1 "^FAIL: check 3b \\(stale session\\): port_refused seen|^FAIL: check 3b \\(stale session\\): attempt made but NO port_refused" -x "^PASS: check 3b \\(stale"
run noprivlog 1 "^FAIL: check 3b \\(private tab\\): no secure_private_refused" -x "^PASS: check 3b \\(private"
run happy_drop 0 "^PASS: port drop"
run nodrop 1 "^FAIL: port drop: reload attempted but no port_disconnect_wiped" -x "^PASS: port drop"
run happy_paging 0 "^PASS: paging: seeded 60"
run nonext 1 "^FAIL: paging: tapping Next page produced no op=act" -x "^PASS: paging"
run samepage 1 "^FAIL: paging: Next page did not move from page 1" -x "^PASS: paging"
run bigreply 1 "^FAIL: paging: pages differ but reply size evidence missing or over 62,000" -x "^PASS: paging"
run happy_tabs 0 "^PASS: tabs page: list built"
run notabs 1 "^FAIL: tabs page: still shows the No tabs" -x "^PASS: tabs page"
run tabsleak 1 "^FAIL: tabs page: the unique private-tab marker" -x "^PASS: tabs page"
run happy_cap 0 "^PASS: byte cap"
echo "scenario failures: $FAILS"; [ $FAILS = 0 ]
