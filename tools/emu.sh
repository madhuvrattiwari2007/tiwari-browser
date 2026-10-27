#!/bin/bash
# Runs inside the emulator. Test-only: no real accounts, no real browsing data.
A="adb shell"
APK=browser/build/outputs/apk/debug/browser-debug.apk
mkdir -p out
adb install -r $APK > out/install.txt 2>&1
adb logcat -c
$A am start -n com.tiwari.browser/.MainActivity > out/start.txt 2>&1
sleep 60
adb exec-out screencap -p > out/1_launch.png
tap() { # tap element by resource-id or text
  $A uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>&1
  python3 - "$1" <<'P' > /tmp/xy
import sys,re
t=sys.argv[1]
d=open('out/ui.xml').read()
for m in re.finditer(r'<node[^>]*>',d):
    n=m.group(0)
    if f'resource-id="{t}"' in n or f'text="{t}"' in n or f'text="{t}' in n:
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n)
        x1,y1,x2,y2=map(int,b.groups()); print((x1+x2)//2,(y1+y2)//2); break
P
  read X Y < /tmp/xy && $A input tap $X $Y && echo "tapped $1 at $X $Y" >> out/steps.txt || echo "NOT FOUND $1" >> out/steps.txt
}
tap com.tiwari.browser:id/menu; sleep 2
adb exec-out screencap -p > out/2_menu.png
tap "History sharing: OFF"; sleep 2
adb exec-out screencap -p > out/3_consent.png
$A uiautomator dump /sdcard/c.xml >/dev/null 2>&1; adb pull /sdcard/c.xml out/consent_ui.xml >/dev/null 2>&1
tap "No, keep off"; sleep 1
adb exec-out screencap -p > out/4_after_no.png
adb logcat -d > out/logcat.txt 2>&1
grep -iE "uBlock|WebExtension|extension" out/logcat.txt | head -40 > out/ext_log.txt
grep -c . out/logcat.txt > out/logcat_lines.txt
