#!/bin/bash
# Test-only runtime validation (Android 16, API 36 first). Synthetic data only: no Firebase, no sharing, no real accounts.
# Build identity: DEBUG APK built with TIWARI_TEST_SECURE=1 (secure pages ON). This is NOT the shipped release build; production flags stay false.
# Each check prints PASS, FAIL or NOTRUN. NOTRUN lists what this script cannot prove.
mkdir -p out; R=out/result-secure.txt; : > $R
ok(){ echo "PASS: $1" >> $R; }; bad(){ echo "FAIL: $1" >> $R; }; nr(){ echo "NOTRUN: $1" >> $R; }
dump(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>&1; }
tapt(){ for i in 1 2 3 4 5; do dump; if XY=$(python3 tools/ui.py out/ui.xml "$1"); then adb shell input tap $XY; return 0; fi; sleep 2; done; return 1; }
seen(){ dump; grep -qi -- "$1" out/ui.xml; }
ev(){ adb logcat -d -s TIWARI_EVIDENCE:I | grep -c -- "$1"; }
navtyped(){ tapt com.tiwari.browser:id/url; adb shell input keyevent 123; adb shell input keyevent $(printf '67 %.0s' $(seq 1 90)); adb shell "input text '$1'"; adb shell input keyevent 66; sleep 8; }
shot(){ timeout 30 adb exec-out screencap -p > out/$1.png; }
API=$(adb shell getprop ro.build.version.sdk | tr -d '\r'); echo "device sdk=$API release=$(adb shell getprop ro.build.version.release | tr -d '\r')" >> $R
adb install -r browser/build/outputs/apk/debug/browser-debug.apk > out/install.txt 2>&1 && ok "test APK installed" || bad "install"
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0; adb shell settings put global animator_duration_scale 0
adb shell pm grant com.tiwari.browser android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb logcat -c; (adb logcat > out/logcat_secure.txt 2>&1 &)
adb shell am start -n com.tiwari.browser/.MainActivity >/dev/null; sleep 40; shot s01_launch
adb logcat -d -s TIWARI_EVIDENCE:I > out/evidence_launch.txt
grep -q "build debug=true .*secure_pages=true in_tab_input=false session_permissions=false" out/evidence_launch.txt && ok "build identity: debug test build, secure_pages=true, in_tab_input=false, session_permissions=false" || bad "build identity line missing/different: $(head -2 out/evidence_launch.txt | tr '\n' ' ')"
[ "$(ev ext_installed)" -ge 1 ] && ok "check 1: built-in extension installed (ext_installed)" || bad "check 1: extension not installed"
# check 2/3/4: open secure pages from the address bar; Port must connect and answer
for pg in notes tabs passgen; do
  navtyped "tiwari://$pg"; shot s02_$pg
  seen "moz-extension" && bad "check 2: extension URL visible for $pg" || ok "check 2: address bar does not show moz-extension for $pg"
done
[ "$(ev port_accepted)" -ge 1 ] && ok "check 3: Port accepted for the extension page in the current tab" || bad "check 3: no port_accepted"
[ "$(ev 'msg_ok op=ready')" -ge 1 ] && ok "check 4: page and app exchange messages (ready)" || bad "check 4: no ready message"
# leave wipes: go to the start page
adb shell input keyevent 4; sleep 3; adb shell input keyevent 4; sleep 3
[ "$(ev 'msg_ok op=leave')" -ge 1 -o "$(ev port_disconnect_wiped)" -ge 1 ] && ok "check 9a: leaving a secure page wipes (leave or disconnect-wiped seen)" || bad "check 9a: no leave/wipe seen"
# fullscreen: synthetic local page with an explicit fullscreen button
(cd tools/site && python3 -m http.server 8000 --bind 0.0.0.0 > ../../site.log 2>&1 &); sleep 2
navtyped "http://10.0.2.2:8000/fullscreen.html"; shot f01_page
tapt "FULLSCREEN-TEST"; sleep 4; shot f02_after_tap
adb logcat -d -s TIWARI_EVIDENCE:I | grep fullscreen > out/evidence_fullscreen.txt
grep -q "fullscreen on requestedOrientation=6" out/evidence_fullscreen.txt && ok "fullscreen: entering page fullscreen requested SENSOR_LANDSCAPE (6)" || bad "fullscreen: no landscape request: $(tr '\n' ' ' < out/evidence_fullscreen.txt)"
adb shell dumpsys window displays 2>/dev/null | grep -i "mCurrentRotation\|mLastOrientation" | head -3 >> out/evidence_fullscreen.txt
adb shell input keyevent 4; sleep 3
grep -q "fullscreen off requestedOrientation=-1" out/evidence_fullscreen.txt || adb logcat -d -s TIWARI_EVIDENCE:I | grep fullscreen > out/evidence_fullscreen.txt
grep -q "fullscreen off requestedOrientation=-1" out/evidence_fullscreen.txt && ok "fullscreen: leaving restores previous orientation (-1 unspecified)" || bad "fullscreen: exit not restored"
# reconnect / process death
adb shell am force-stop com.tiwari.browser; adb shell am start -n com.tiwari.browser/.MainActivity >/dev/null; sleep 30; shot r01_restart
seen "tiwari://notes" && bad "check 9b: secure page address restored after process death" || ok "check 9b: after restart no secure page is shown"
nr "check 5 (session state holds no page text), 6 (FLAG_SECURE), 7 (recents/accessibility/autofill), 8 (lock prompt, clipboard), 10 (crash reports): need manual or deeper instrumentation"
nr "second tab / web page / stale tab refusal (check 3b), paging past 62,000 bytes (needs seeded data), Port drop mid-session: not driven here (paging and refusal are host-tested only)"
nr "fresh install default flags of the SHIPPED release build: this script tests a TEST build; shipped defaults are asserted by host tests only"
echo "SUMMARY pass=$(grep -c ^PASS $R) fail=$(grep -c ^FAIL $R) notrun=$(grep -c ^NOTRUN $R)" >> $R
