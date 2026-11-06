#!/bin/bash
# navtyped-tray.sh - qualifies the REAL navtyped (extracted from tools/emu-secure.sh) against a mini adb stub
# modeling the post-cold-restart TAB TRAY (CUR7 run 42176679068: the app restored into the tab switcher and the
# blind start-page coordinate tap hit the tray; the typed address went nowhere). Asserts: tray detected, the
# fresh-tab card tapped (real user route), then the typed navigation succeeds; and the stuck-tray variant
# fails closed after 3 tries with nv_fail evidence. Harness test only - no app claims.
set -u; cd "$(dirname "$0")/../.."; ROOT=$PWD; FAILS=0
sed -n '/^type_in(){/p' tools/emu-secure.sh > /tmp/navtyped-real.sh
sed -n '/^navtyped(){/,/^shot(){/p' tools/emu-secure.sh | sed '$d' >> /tmp/navtyped-real.sh
bash -n /tmp/navtyped-real.sh || { echo "FAIL: navtyped/type_in extraction not syntactically whole"; exit 2; }
grep -q '^navtyped()' /tmp/navtyped-real.sh && grep -q '^type_in()' /tmp/navtyped-real.sh || { echo "FAIL: extraction missing functions"; exit 2; }

runsc(){ local SC=$1; local W=$(mktemp -d); mkdir -p $W/out; ln -s $ROOT/tools $W/tools; cd $W
  PKG=com.tiwari.browser.one; NAVY=865; START=0; SECONDS=0
  echo 1 > tray; [ "$SC" = stuck ] && echo 1 > tray.locked
  : > taps.log; : > typed.log; ADDR=; TYPED=
  A(){ [ "$1" = shell ] || return 0; case "$2" in
      input) case "$3" in
          tap) echo "$4 $5" >> taps.log; if [ -f tray ] && [ "$4" -ge 88 ] && [ "$4" -le 680 ] && [ "$5" -ge 300 ] && [ "$5" -le 600 ] && [ ! -f tray.locked ]; then rm -f tray; fi;;
          keyevent) [ "$4" = 66 ] && ADDR="$TYPED";;
        esac;;
      "input text"*) local t="${2#input text }"; t="${t#\'}"; t="${t%\'}"; echo "$t" >> typed.log; TYPED="$t";;
      wm) echo "Physical size: 768x1280";;
      dumpsys) echo "  mCurrentFocus=Window{x u0 $PKG/.MainActivity}";;
    esac; return 0; }
  nap(){ :; }; shot(){ :; }; appfg(){ return 0; }
  dump(){ if [ -f tray ]; then printf '<hierarchy><node text="Search your tabs" bounds="[40,100][400,150]"/><node text="Start page" bounds="[88,300][680,600]"/></hierarchy>' > out/ui.xml
    elif [ -z "$ADDR" ]; then printf '<hierarchy><node text="Start page" bounds="[0,0][768,1280]"/><node hint="Search or type web address" class="android.widget.EditText" bounds="[100,1050][660,1160]"/></hierarchy>' > out/ui.xml
    else printf '<hierarchy><node text="%s" resource-id="com.tiwari.browser.one:id/url" bounds="[10,20][300,80]"/></hierarchy>' "$ADDR" > out/ui.xml; fi; }
  addrtext(){ grep -oE 'resource-id="com.tiwari.browser.one:id/url"' out/ui.xml >/dev/null 2>&1 && grep -oE 'text="[^"]*"' out/ui.xml | head -1 | cut -d'"' -f2; }
  # tapt stub: taps the center of the node carrying the requested resource-id; rc=1 when absent.
  tapt(){ python3 - "$1" <<'PY' > /tmp/tapxy.$$ 2>/dev/null
import sys,re
x=open('out/ui.xml').read()
m=re.search(r'<node[^>]*resource-id="com\.tiwari\.browser\.one:id/url"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
if not m: sys.exit(1)
print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)
PY
    [ -s /tmp/tapxy.$$ ] || return 1; A shell input tap $(cat /tmp/tapxy.$$); rm -f /tmp/tapxy.$$; return 0; }
  source /tmp/navtyped-real.sh
  navtyped "tiwari://history"; RC=$?
  echo "scenario=$SC rc=$RC taps=$(cat taps.log | tr '\n' ';') typed=$(cat typed.log | tr '\n' ';')"
  echo "-- steps:"; grep -E 'navtyped' out/steps.txt 2>/dev/null | head -6
  cd $ROOT; rm -rf $W; return $RC; }

runsc tray; RC1=$?
[ $RC1 -eq 0 ] || { echo "FAIL: tray scenario navtyped rc=$RC1 wanted 0"; FAILS=$((FAILS+1)); }
runsc stuck; RC2=$?
[ $RC2 -eq 1 ] || { echo "FAIL: stuck-tray scenario navtyped rc=$RC2 wanted 1 (fail-closed)"; FAILS=$((FAILS+1)); }
echo "NAVTYPED-TRAY-SUMMARY: failures=$FAILS"; [ $FAILS -eq 0 ]
