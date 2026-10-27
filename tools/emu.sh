#!/bin/bash
# Test-only. Runs inside the Android emulator job against a LOCAL Firebase emulator. No real accounts or data.
mkdir -p out; R=out/result.txt; : > $R
FS="http://localhost:8080/v1/projects/tiwari-browser/databases/(default)/documents"
ADM="Authorization: Bearer owner"
ok(){ echo "PASS: $1" >> $R; }; bad(){ echo "FAIL: $1" >> $R; }
shot(){ adb exec-out screencap -p > out/$1.png; }
dump(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>&1; }
tapt(){ for i in 1 2 3 4 5; do dump; if XY=$(python3 tools/ui.py out/ui.xml "$1"); then adb shell input tap $XY; echo "tap '$1'" >> out/steps.txt; return 0; fi; sleep 2; done; echo "NOT FOUND '$1'" >> out/steps.txt; return 1; }
seen(){ dump; grep -qi -- "$1" out/ui.xml; }
nav(){ tapt com.tiwari.browser:id/url; adb shell input keyevent 123; adb shell input keyevent $(printf '67 %.0s' $(seq 1 90)); adb shell "input text '$1'"; adb shell input keyevent 66; sleep 6; }
hist(){ curl -s -H "$ADM" "$FS/users/$UID_B/history?pageSize=100"; }
API=$(adb shell getprop ro.build.version.sdk | tr -d '\r'); REL=$(adb shell getprop ro.build.version.release | tr -d '\r'); echo "device sdk=$API release=$REL" >> $R
adb install -r browser/build/outputs/apk/debug/browser-debug.apk > out/install_browser.txt 2>&1 && ok "browser installed" || bad "browser install"
adb install -r viewer/build/outputs/apk/debug/viewer-debug.apk > out/install_viewer.txt 2>&1 && ok "viewer installed" || bad "viewer install"
adb shell pm grant com.tiwari.browser android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb logcat -c
adb shell am start -n com.tiwari.browser/.MainActivity >/dev/null; sleep 45; shot 01_launch
pidof_b=$(adb shell pidof com.tiwari.browser | tr -d '\r'); [ -n "$pidof_b" ] && ok "browser running after launch" || bad "browser not running"
# first-run popup appears by itself, before any collection
seen "share history with tiwari ji" && ok "consent popup appears automatically on first opening" || bad "no automatic popup"
seen "Don't allow" && seen "Allow" && ok "popup has Allow and Don't allow" || bad "popup buttons"
shot 02_first_run_popup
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
nav 'https://en.wikipedia.org/wiki/Moon'; shot 07_visit_wikipedia
nav 'http://10.0.2.2:8000/page.html?token=SECRETTOKEN123&q=hello#frag'
nav 'http://10.0.2.2:8000/reset/abcDEF123456789xyz'
nav 'http://10.0.2.2:8000/login/verify.html?otp=998877'
nav 'http://10.0.2.2:8000/checkout.html?card=4111111111111111'
nav 'http://user:pw1234@10.0.2.2:8000/page.html'
# private tab
tapt com.tiwari.browser:id/menu; sleep 1; tapt "new private tab"; sleep 8
nav 'https://en.wikipedia.org/wiki/Sun'; shot 08_private
tapt com.tiwari.browser:id/menu; sleep 1; tapt "back to normal tab"; sleep 8
H=$(hist); echo "$H" | jq -r '.documents[]?.fields.url.stringValue' > out/shared_urls.txt
grep -qx "https://en.wikipedia.org/wiki/Moon" out/shared_urls.txt && ok "public Wikipedia article shared automatically (exact link)" || bad "wikipedia article not shared"
[ "$(grep -c . out/shared_urls.txt)" = "1" ] && ok "only that one link was auto-shared (local, login, reset, checkout, user:pass pages: none)" || bad "unexpected auto-shared records: $(grep -c . out/shared_urls.txt)"
for bad_s in SECRETTOKEN123 "q=hello" frag abcDEF123456789xyz "?" login reset verify checkout 4111 998877 pw1234 10.0.2.2 Sun; do grep -qF -- "$bad_s" out/shared_urls.txt && bad "leak of '$bad_s' in auto-shared URLs" || ok "no '$bad_s' in auto-shared URLs"; done
grep -q "wiki/Sun" out/shared_urls.txt && bad "private tab URL shared" || ok "private tab not shared"
# manual share (B): preview shows exact cleaned link; sensitive page refused
nav 'http://10.0.2.2:8000/page.html?token=SECRETTOKEN123&q=hello#frag'
tapt com.tiwari.browser:id/menu; sleep 1; tapt "share this page link"; sleep 3; shot 09_manual_preview
seen "10.0.2.2:8000/page.html" && ok "preview shows the exact link" || bad "preview missing link"
seen "SECRETTOKEN123" && bad "preview shows the token" || ok "preview has no query token"
tapt "=share link"; sleep 8
hist | jq -r '.documents[]?.fields.url.stringValue' > out/shared_urls2.txt
grep -qx "http://10.0.2.2:8000/page.html" out/shared_urls2.txt && ok "manual share sent the cleaned link" || bad "manual share missing"
grep -qE "SECRETTOKEN123|hello|frag" out/shared_urls2.txt && bad "manual share leaked query" || ok "manual share has no query or fragment"
nav 'http://10.0.2.2:8000/login/verify.html?otp=998877'
M1=$(hist | jq '.documents|length'); tapt com.tiwari.browser:id/menu; sleep 1; tapt "share this page link"; sleep 3; shot 10_manual_refused; sleep 2; M2=$(hist | jq '.documents|length')
[ "$M1" = "$M2" ] && ok "login-looking page refused for manual share" || bad "login page was shared"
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
# delete
adb shell am start -n com.tiwari.browser/.MainActivity >/dev/null; sleep 3
tapt com.tiwari.browser:id/menu; sleep 1; tapt "delete my shared history"; sleep 8; shot 11_after_delete
CNT=$(hist | jq '.documents|length'); [ "$CNT" = "null" -o "$CNT" = "0" ] && ok "delete removed all shared history" || bad "history remains after delete ($CNT)"
[ "$(curl -s -H "$ADM" "$FS/users" | jq '.documents|length')" = "null" ] && ok "delete removed user record" || bad "user record remains"
adb logcat -d > out/logcat.txt 2>&1
grep -iE "uBlock0@raymondhill|InstallPrompt" out/logcat.txt | cut -c1-220 | head -20 > out/ext_log.txt
grep -ciE "FATAL EXCEPTION" out/logcat.txt | sed 's/^/fatal_exceptions=/' >> $R
grep -E "FATAL EXCEPTION" -A6 out/logcat.txt | head -30 > out/crashes.txt
cat $R; ! grep -q '^FAIL' $R
