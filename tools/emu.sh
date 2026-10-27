#!/bin/bash
# Test-only. Runs inside the Android emulator job against a LOCAL Firebase emulator. No real accounts or data.
mkdir -p out; R=out/result.txt; : > $R
FS="http://localhost:8080/v1/projects/tiwari-browser/databases/(default)/documents"
ADM="Authorization: Bearer owner"
ok(){ echo "PASS: $1" >> $R; }; bad(){ echo "FAIL: $1" >> $R; }
shot(){ timeout 30 adb exec-out screencap -p > out/$1.png; echo "shot $1 rc=$? $(date +%T) $(timeout 10 adb shell 'grep -E "MemAvailable|MemFree" /proc/meminfo' | tr -s ' \r\n' ' ')" >> out/steps.txt; }
dump(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>&1; }
tapt(){ for i in 1 2 3 4 5; do dump; if XY=$(python3 tools/ui.py out/ui.xml "$1"); then adb shell input tap $XY; echo "tap '$1'" >> out/steps.txt; return 0; fi; sleep 2; done; echo "NOT FOUND '$1'" >> out/steps.txt; return 1; }
seen(){ dump; grep -qi -- "$1" out/ui.xml; }
navtyped(){ tapt com.tiwari.browser:id/url; adb shell input keyevent 123; adb shell input keyevent $(printf '67 %.0s' $(seq 1 90)); adb shell "input text '$1'"; adb shell input keyevent 66; sleep 6; }
nav(){ timeout 40 adb shell "am start -a android.intent.action.VIEW -d '$1' com.tiwari.browser/.MainActivity" >/dev/null; echo "open $1" >> out/steps.txt; sleep 9; }
hist(){ curl -s -H "$ADM" "$FS/users/$UID_B/history?pageSize=100"; }
API=$(adb shell getprop ro.build.version.sdk | tr -d '\r'); REL=$(adb shell getprop ro.build.version.release | tr -d '\r'); echo "device sdk=$API release=$REL" >> $R
adb install -r browser/build/outputs/apk/debug/browser-debug.apk > out/install_browser.txt 2>&1 && ok "browser installed" || bad "browser install"
adb install -r viewer/build/outputs/apk/debug/viewer-debug.apk > out/install_viewer.txt 2>&1 && ok "viewer installed" || bad "viewer install"
adb shell pm grant com.tiwari.browser android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb shell settings put global hide_error_dialogs 1
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0; adb shell settings put global animator_duration_scale 0
adb shell pm disable-user --user 0 com.google.android.googlequicksearchbox >/dev/null 2>&1
adb logcat -c
(adb logcat > out/logcat_live.txt 2>&1 &)
for h in 1.1.1.1 en.wikipedia.org; do echo "ping $h: $(timeout 20 adb shell "ping -c 2 -W 3 $h 2>&1 | tail -2" | tr '\r\n' ' ')" >> out/steps.txt; done
adb shell am start -n com.tiwari.browser/.MainActivity >/dev/null; sleep 45; shot 01_launch
pidof_b=$(adb shell pidof com.tiwari.browser | tr -d '\r'); [ -n "$pidof_b" ] && ok "browser running after launch" || bad "browser not running"
# first-run popup appears by itself, before any collection
seen "share history with tiwari ji" && ok "consent popup appears automatically on first opening" || bad "no automatic popup"
seen "Don't allow" && seen "Allow" && ok "popup has Allow and Don't allow" || bad "popup buttons"
shot 02_first_run_popup
tapt "full details"; sleep 2; shot 02b_consent_details
USERS0=$(curl -s -H "$ADM" "$FS/users" | jq '.documents|length'); [ "$USERS0" = "null" -o "$USERS0" = "0" ] && ok "nothing created while popup is open" || bad "data before choice"
tapt "=don't allow"; sleep 3; shot 03_after_dont_allow
seen "share history with tiwari ji" && bad "popup still shown after choice" || ok "popup closes after Don't allow"
nav 'http://10.0.2.2:8000/page.html'
USERS1=$(curl -s -H "$ADM" "$FS/users" | jq '.documents|length'); [ "$USERS1" = "null" -o "$USERS1" = "0" ] && ok "Don't allow: browsing works, nothing created" || bad "Don't allow created data"
adb shell am force-stop com.tiwari.browser; adb shell am start -n com.tiwari.browser/.MainActivity >/dev/null; sleep 20
seen "share history with tiwari ji" && bad "popup nags on next start" || ok "popup not shown again after Don't allow"
tapt com.tiwari.browser:id/menu; sleep 2; shot 04_menu
seen "history sharing: off" && ok "sharing is OFF after Don't allow" || bad "state not OFF"
tapt "history sharing: off"; sleep 2; shot 05_menu_consent
seen "tiwari ji" && ok "menu consent names Tiwari Ji" || bad "menu consent text"
tapt "=allow"; sleep 10; shot 06_after_allow
UID_B=$(curl -s -H "$ADM" "$FS/users" | jq -r '.documents[0].name' | sed 's#.*/##')
[ "$(curl -s -H "$ADM" "$FS/users/$UID_B" | jq -r '.fields.shareEnabled.booleanValue')" = "true" ] && ok "opt-in set shareEnabled=true" || bad "opt-in flag"
# normal visit with sensitive-looking url
# public pages (need internet): should be auto-shared
# warm-up measurement: how long until the first normal-tab https page really loads (uBlock list compile?)
T0=$(date +%s); nav 'https://www.example.org/'; W=-1
for i in $(seq 1 24); do if adb logcat -d | grep -q "LocationChange uri=https://www.example.org"; then W=$(( $(date +%s) - T0 )); break; fi; sleep 10; done
echo "first normal-tab https load seconds=$W (-1 = not within 240s)" > out/warmup.txt; echo "warmup $W" >> out/steps.txt
nav 'https://en.wikipedia.org/wiki/Moon'; shot 07_visit_wikipedia; sleep 20; shot 07a_wikipedia_after20s
nav 'https://github.com/torvalds/linux'
# must NOT be shared: logged-out wall, sensitive paths, local/http, userinfo, tokens
nav 'https://www.example.org/'; shot 07b_other_site
nav 'https://github.com/login'
nav 'https://github.com/settings/profile'
nav 'http://10.0.2.2:8000/page.html?token=SECRETTOKEN123&q=hello#frag'
nav 'http://10.0.2.2:8000/reset/abcDEF123456789xyz'
nav 'http://user:pw1234@10.0.2.2:8000/page.html'
nav 'https://example.com/reset-password/abcDEF123456789xyz?otp=998877'
sleep 12
# private tab
tapt com.tiwari.browser:id/menu; sleep 1; tapt "new private tab"; sleep 8
navtyped 'https://en.wikipedia.org/wiki/Sun'; shot 08_private
tapt com.tiwari.browser:id/menu; sleep 1; tapt "back to normal tab"; sleep 8
H=$(hist); echo "$H" | jq -r '.documents[]?.fields.url.stringValue' | sort > out/shared_urls.txt
printf 'https://en.wikipedia.org/wiki/Moon\nhttps://github.com/torvalds/linux\n' | sort > out/expected_urls.txt
diff -q out/shared_urls.txt out/expected_urls.txt >/dev/null && ok "auto-shared exactly the 2 public pages (wikipedia Moon, github torvalds/linux)" || bad "auto-shared set differs: $(tr '\n' ' ' < out/shared_urls.txt)"
for bad_s in instagram SECRETTOKEN123 "q=hello" frag abcDEF123456789xyz "?" login settings reset verify 998877 pw1234 10.0.2.2 example.com Sun; do grep -qF -- "$bad_s" out/shared_urls.txt && bad "leak of '$bad_s' in auto-shared URLs" || ok "no '$bad_s' in auto-shared URLs"; done
grep -q "wiki/Sun" out/shared_urls.txt && bad "private tab URL shared" || ok "private tab not shared"
echo "$H" | jq -e '[.documents[]?.fields|keys[]]|unique-(["title","ts","url"])|length==0' >/dev/null && ok "only url/title/ts fields" || bad "extra fields"
# turn off, with a burst of visits right before to exercise queued uploads
tapt com.tiwari.browser:id/menu; sleep 1; tapt "history sharing: on"; sleep 6
[ "$(curl -s -H "$ADM" "$FS/users/$UID_B" | jq -r '.fields.shareEnabled.booleanValue')" = "false" ] && ok "turn-off sets shareEnabled=false" || bad "turn-off flag"
sleep 5; N1=$(hist | jq '.documents|length'); nav 'http://10.0.2.2:8000/after-off.html'; N2=$(hist | jq '.documents|length')
[ "$N1" = "$N2" ] && ok "no history recorded while sharing OFF" || bad "recorded while OFF ($N1 -> $N2)"
# owner sign in on the viewer (viewer shows only opted-in users, so turn on first)
tapt com.tiwari.browser:id/menu; sleep 1; tapt "history sharing: off"; sleep 2; tapt "=allow"; sleep 8
nav 'https://en.wikipedia.org/wiki/Moon'
adb shell am start -n com.tiwari.viewer/.MainActivity >/dev/null; sleep 5
dump; adb shell input tap $(python3 tools/ui.py out/ui.xml "owner email"); adb shell "input text '$OWNER_EMAIL'"
adb shell input tap $(python3 tools/ui.py out/ui.xml "password"); adb shell "input text '$OWNER_PW'"; adb shell input keyevent 111
tapt "sign in and load"; sleep 10; shot 12_viewer_owner
seen "wikipedia.org/wiki/Moon" && ok "viewer (synthetic owner) lists shared history" || bad "viewer did not list history"
# wrong password
tapt "owner email" >/dev/null; adb shell am force-stop com.tiwari.viewer; adb shell am start -n com.tiwari.viewer/.MainActivity >/dev/null; sleep 4
dump; adb shell input tap $(python3 tools/ui.py out/ui.xml "owner email"); adb shell "input text '$OWNER_EMAIL'"
adb shell input tap $(python3 tools/ui.py out/ui.xml "password"); adb shell "input text 'wrongpass123'"; adb shell input keyevent 111
tapt "sign in and load"; sleep 6; shot 13_viewer_wrongpw
seen "wikipedia.org/wiki/Moon" && bad "viewer listed history with wrong password" || ok "wrong password shows no history"
# typed address-bar navigation in a NORMAL tab (real user path), verified through the browser's own location log
adb shell am start -n com.tiwari.browser/.MainActivity >/dev/null; sleep 3
navtyped 'http://10.0.2.2:8000/typed.html'; sleep 6; shot 09_typed_nav
adb logcat -d | grep -q "LocationChange uri=http://10.0.2.2:8000/typed.html" && ok "typed address-bar navigation loads in normal tab" || bad "typed address-bar navigation did NOT load in normal tab"
navtyped 'https://en.wikipedia.org/wiki/Earth'; sleep 8; shot 09b_typed_https
adb logcat -d | grep -q "LocationChange uri=https://en.wikipedia.org/wiki/Earth" && ok "typed HTTPS address-bar navigation loads in normal tab" || bad "typed HTTPS address-bar navigation did NOT load"
# ad/tracker blocking measurement on a local test page (10 third-party scripts: 9 ad/tracker + 1 benign)
nav 'http://10.0.2.2:8000/ads.html'; sleep 30; shot 09c_adtest
adb logcat -d | grep -h "TIWARI  : ADTEST" | tail -1 | tee out/adblock_result.txt
adb logcat -d | grep -h "TIWARI  : blocked" | sed 's/.*TIWARI  : //' | sort | uniq -c > out/adblock_events.txt
# delete
adb shell am start -n com.tiwari.browser/.MainActivity >/dev/null; sleep 3
tapt com.tiwari.browser:id/menu; sleep 1; tapt "delete my shared history"; sleep 8; shot 11_after_delete
CNT=$(hist | jq '.documents|length'); [ "$CNT" = "null" -o "$CNT" = "0" ] && ok "delete removed all shared history" || bad "history remains after delete ($CNT)"
curl -s -H "$ADM" "$FS/users" > out/users_after_delete.json; [ "$(jq '(.documents // [])|length' out/users_after_delete.json)" = "0" ] && ok "delete removed user record" || bad "user record remains"
adb logcat -d > out/logcat.txt 2>&1
grep -iE "uBlock0@raymondhill|InstallPrompt" out/logcat.txt | cut -c1-220 | head -20 > out/ext_log.txt
grep -ciE "FATAL EXCEPTION" out/logcat.txt | sed 's/^/fatal_exceptions=/' >> $R
grep -E "FATAL EXCEPTION" -A6 out/logcat.txt | head -30 > out/crashes.txt
cat $R; ! grep -q '^FAIL' $R
