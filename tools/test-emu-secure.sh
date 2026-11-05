#!/bin/bash
# Local regression scenarios for tools/emu-secure.sh using a STUB adb. These test the script's shell control flow only
# (no vacuous PASS, aborts, timeouts, exit codes). They prove NOTHING about the app, the secure route or a real emulator.
cd "$(dirname "$0")/.."; ROOT=$PWD; FAILS=0
run(){ # scenario expected_exit [budget] must_match... ; -x pattern means must NOT match
  local sc=$1 want=$2; shift 2
  case "${1:-}" in ''|*[!0-9]*) ;; *) local BUDGET=$1; shift;; esac
  local W=$(mktemp -d); mkdir -p $W/stub $W/apk; ln -s $ROOT/tools $W/tools; touch $W/apk/a.apk
  ( cd $W; PATH=$ROOT/tools/test/stubs:$PATH STUB=$W/stub SCEN=$sc AAPT=$ROOT/tools/test/stubs/aapt APK=$W/apk/a.apk EMU_FAST=0.05 EMU_BUDGET=${BUDGET:-60} EXT_ONLY=${EXT:-0} REQUIRE_FOCUSED=${REQ:-0} EMU_WAIT_BOOT=2 EMU_A_TIMEOUT=${ATO:-40} EMU_INSTALL_TIMEOUT=${ITO:-200} timeout 120 bash tools/emu-secure.sh > run.out 2>&1; echo $? > rc )
  local rc=$(cat $W/rc) res=$W/out/result-secure.txt; local okk=1
  [ "$rc" = "$want" ] || { echo "  exit $rc, wanted $want"; okk=0; }
  while [ $# -gt 0 ]; do if [ "$1" = -x ]; then grep -Eq -- "$2" $res && { echo "  must NOT match: $2"; okk=0; }; shift 2; elif [ "${1#STEPS:}" != "$1" ]; then grep -Eq -- "${1#STEPS:}" $W/out/steps.txt || { echo "  steps missing: ${1#STEPS:}"; okk=0; }; shift; elif [ "${1#STEPS-NOT:}" != "$1" ]; then grep -Eq -- "${1#STEPS-NOT:}" $W/out/steps.txt && { echo "  steps must NOT match: ${1#STEPS-NOT:}"; okk=0; }; shift; else grep -Eq -- "$1" $res || { echo "  missing: $1"; okk=0; }; shift; fi; done
  if [ $okk = 1 ]; then echo "ok   $sc"; else echo "FAIL $sc"; sed 's/^/    | /' $res | head -20; FAILS=$((FAILS+1)); fi; rm -rf $W
}
run happy 0 400 "^PASS: app launched" "^PASS: check 2: address bar element shows tiwari://notes" "^PASS: check 9a" "^PASS: fullscreen: entering" "^PASS: fullscreen: leaving" "^PASS: check 9b" "^PASS: check 6/7 \\(recents\\)" "^PASS: check 5: after a confirmed secure-page death the secure page text returned only WITH a fresh Port" "^PASS: check 8 \\(clipboard\\)" "^PASS: check 10 \\(no-crash path\\)" "^PASS: check 8 \\(lock prompt\\)" "^NOTRUN: check 7 \\(accessibility/autofill\\)" "SUMMARY pass=[0-9]+ fail=0" -x "^FAIL"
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
run swipe_miss 0 400 "^NOTRUN: check 9c \\(swipe-away wipe\\): the overview up-swipe did not remove the task" -x "^PASS: check 9c"
# v427 focused-mode assertion: REQUIRE_FOCUSED=1 with missing/wrong EXT_ONLY must abort BEFORE any spend, with explicit NOTRUN inventory
REQ=1 run req_missing_ext 1 "^FAIL: ABORT: FOCUSED-MODE ASSERTION FAILED: REQUIRE_FOCUSED=1 but EXT_ONLY='0'" "^NOTRUN: check 9c" "^NOTRUN: check 5" "^NOTRUN: check 8 .clipboard" "^NOTRUN: check 10" "SUMMARY pass=0 fail=1" -x "^PASS" 
REQ=1 EXT=yes run req_wrong_value 1 "^FAIL: ABORT: FOCUSED-MODE ASSERTION FAILED" -x "^PASS"
REQ=1 run req_missing_ext 1 -x "PASS: test APK installed" -x "PASS: app launched"
REQ=1 EXT=1 run req_focused_ok 0 400 "^MODE: EXT_ONLY=1 focused evidence run" "^EXPECTED EXT STAGES: R recents" "^SOURCE: sha=" "^ARTIFACT: sha256=" "^PASS: check 6/7 \\(recents\\)" "^PASS: check 9c" "^PASS: check 5:" "^PASS: check 8 \\(clipboard\\)" "^PASS: check 10" "^PASS: check 8 \\(lock prompt\\)" -x "^FAIL" -x "^PASS: check 2:"
REQ=0 EXT=1 run req0_focused 0 400 "^MODE: EXT_ONLY=1" "^PASS: check 5:" -x "^FAIL" -x "FOCUSED-MODE ASSERTION"
run baseline_mode_line 0 400 "^MODE: baseline .EXT_ONLY not set." "^SOURCE: sha=" -x "FOCUSED-MODE ASSERTION"
EXT=1 run ext_only 0 400 "^PASS: check 6/7 \\(recents\\)" "^PASS: check 9c \\(swipe-away wipe\\)" "^PASS: check 5: after a confirmed secure-page death" "^PASS: check 8 \\(clipboard\\)" "^PASS: check 10 \\(no-crash path\\)" "^PASS: check 8 \\(lock prompt\\)" -x "^FAIL" -x "^PASS: check 2:" -x "^PASS: check 9b"
EXT=1 run recents_noopen 1 400 "^FAIL: check 6/7 \\(recents\\): unexpected foreground after APP_SWITCH" -x "^PASS: check 6/7" -x "^PASS: check 2:"
EXT=1 run refocus_fail 1 400 "^FAIL: check 5: notes not open for the kill test" -x "^PASS: check 5" "STEPS:app not in foreground, NO input sent"
EXT=1 run budget_abort 0 3 "^NOTRUN: check 6/7 .*not run, script budget" "^NOTRUN: check 8 .private-tab lock prompt" "^PASS: test APK installed" -x "^FAIL"
run kill_statetext 1 400 "^FAIL: check 5: secure text \\(SAMPLE sentinel\\) re-appeared after a CONFIRMED secure-page death WITHOUT a fresh Port" -x "^PASS: check 5"
run kill_notext 0 400 "^PASS: check 5: after a confirmed secure-page death no secure text re-appeared without a fresh Port" -x "^FAIL: check 5"
run kill_gpu_first 0 400 "^PASS: check 5: after a confirmed secure-page death the secure page text returned only WITH" "STEPS:killing :tab content processes .2001"
run kill_notab 0 400 "^NOTRUN: check 5: no separate :tab content process" -x "^PASS: check 5" -x "^FAIL: check 5"
run clip_notap 0 400 "^NOTRUN: check 8 \\(clipboard\\): no Copy control responded" -x "^FAIL"
run clip_noreadback 0 400 "^NOTRUN: check 8 \\(clipboard\\): copy action fired .* read-back did not run" -x "^FAIL"
run crash_dumper_noise 0 400 "^PASS: check 10" "^INFO: 1 sentinel line" -x "^FAIL: check 10"
run lock_happy 0 400 "^PASS: check 8 \\(lock prompt\\)" "STEPS:prefs written as uid" -x "^FAIL"
run clip_nowrite 0 400 "^NOTRUN: check 8 \\(clipboard\\): copy action not established" -x "^FAIL" -x "^PASS: check 8 \\(clipboard\\)"
run clip_mismatch 1 400 "^FAIL: check 8 \\(clipboard\\): read-back ran but did NOT match" -x "^PASS: check 8 \\(clipboard\\)"
run crash_hits 1 400 "^FAIL: check 10: secure page text found outside the page" -x "^PASS: check 10"
run lock_noprompt 0 400 "^NOTRUN: check 8 \\(lock prompt\\): no credential prompt" -x "^PASS: check 8 \\(lock prompt\\)" -x "^FAIL: check 8 \\(lock prompt\\)"
run lock_leak 1 400 "^FAIL: check 8 \\(lock prompt\\): credential prompt shown BUT private page content readable" -x "^PASS: check 8 \\(lock prompt\\)"
CONTROL=1 EMU_CTRL_ITERS=5 run control 0 "^CONTROL: app-free" "^PASS: test APK installed" -x "^PASS: app launched" -x "^PASS: check" -x "^FAIL"
TIMING=1 run timing 0 "^TIMING: no-tap" "^PASS: app launched" "^PASS: build identity" -x "^PASS: check 2" -x "^FAIL"
SWWR=1 TIMING=1 run timing_swwr 0 "^TIMING: no-tap" "^PASS: app launched" -x "^FAIL"
SWWR=1 run swwr_happy 0 "^PASS: check 2: address bar element shows tiwari://notes" "^PASS: check 9b" -x "^FAIL"
BUDGET=1 EMU_FAST=0.6 run happy 1 "^FAIL: ABORT: script budget" 

# v429: page-death proof for check 5 + full-app-kill check 5b + tapact verified bounds reuse (run-41 lessons)
EXT=1 run kill_page_alive 0 400 "^NOTRUN: check 5: killed :tab pids .* but the secure page did NOT die" "^PASS: check 5b" "STEPS:page-death proof: port_disconnect_wiped [0-9]+->[0-9]+ died=0" -x "^FAIL: check 5" -x "^PASS: check 5:"
EXT=1 run appkill_noaccept 1 400 "^FAIL: check 5b: secure text visible after a full app-process kill WITHOUT any fresh Port accept" "^NOTRUN: check 5: killed :tab pids" -x "^PASS: check 5b"
EXT=1 run appkill_notext 0 400 "^PASS: check 5b: after a full app-process kill no secure text appeared" "^PASS: check 5: after a confirmed secure-page death" -x "^FAIL"
EXT=1 run clip_drift 0 400 "^PASS: check 8 \\(clipboard\\)" "STEPS:variant -178: node absent in this dump; reusing bounds 200 620" "STEPS:verified same addr=\\[tiwari://password-generator\\]" -x "^FAIL" -x "^NOTRUN: check 8 \\(clipboard\\)"
EXT=1 run clip_drift_changed 0 400 "^NOTRUN: check 8 \\(clipboard\\): no Copy control responded" "STEPS:reuse refused: addr=\\[tiwari://other-page\\]" -x "^FAIL"

echo "scenario failures: $FAILS"; [ $FAILS = 0 ]
