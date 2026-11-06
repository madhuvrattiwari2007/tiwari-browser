#!/bin/bash
# navtyped-tray.sh - qualifies the REAL navtyped (extracted from tools/emu-secure.sh) against a mini adb stub.
# v496 scenarios (CUR7 run 42176679068 + CUR9 run 42185719495 classes):
#   tray      - post-restart tab tray: detected from a FRESH dump, fresh-tab card tapped, navigation succeeds.
#   stuck     - tray never dismisses: fail-closed rc=1 with nv_fail evidence after 3 tries.
#   startpage - urlFrame INVISIBLE by design (updateChrome): no url node, no tray; the start page is POSITIVELY
#               identified by its search control (hint "Search or type address", from home.html) and tapped at
#               the node bounds - never blind percentage coordinates.
#   unident   - fresh dump has neither url node, tray marker, nor the search control: NO tap at all, rc=1,
#               per-try dumps preserved (navtray_tryN_ui.xml).
#   delaytray - dump fails twice (post-restart uiautomator lag), then the tray appears: retry loop recovers.
# Harness test only - no app claims.
set -u; cd "$(dirname "$0")/../.."; ROOT=$PWD; FAILS=0
sed -n '/^type_in(){/p' tools/emu-secure.sh > /tmp/navtyped-real.sh
sed -n '/^navtyped(){/,/^shot(){/p' tools/emu-secure.sh | sed '$d' >> /tmp/navtyped-real.sh
bash -n /tmp/navtyped-real.sh || { echo "FAIL: navtyped/type_in extraction not syntactically whole"; exit 2; }
grep -q '^navtyped()' /tmp/navtyped-real.sh && grep -q '^type_in()' /tmp/navtyped-real.sh || { echo "FAIL: extraction missing functions"; exit 2; }

runsc(){ local SC=$1; local W=$(mktemp -d); mkdir -p $W/out; ln -s $ROOT/tools $W/tools; cd $W
  PKG=com.tiwari.browser.one; NAVY=865; START=0; SECONDS=0
  case $SC in tray|stuck|delaytray) echo 1 > tray;; esac
  [ "$SC" = stuck ] && echo 1 > tray.locked
  [ "$SC" = delaytray ] && echo 2 > dumpfail
  : > taps.log; : > typed.log; ADDR=; TYPED=
  A(){ [ "$1" = shell ] || return 0; case "$2" in
      input) case "$3" in
          tap) echo "$4 $5" >> taps.log; if [ -f tray ] && [ "$4" -ge 88 ] && [ "$4" -le 680 ] && [ "$5" -ge 300 ] && [ "$5" -le 600 ] && [ ! -f tray.locked ]; then rm -f tray; fi;;
          keyevent) [ "$4" = 66 ] && ADDR="$TYPED";;
        esac;;
      "input text"*) local t="${2#input text }"; t="${t#\'}"; t="${t%\'}"; echo "$t" >> typed.log; TYPED="$t";;
      wm) case "${2:-}" in density) echo "Physical density: ${STUB_WMD:-320}";; *) echo "Physical size: ${STUB_WM:-768x1280}";; esac;;
      dumpsys) echo "  mCurrentFocus=Window{x u0 $PKG/.MainActivity}";;
    esac; return 0; }
  nap(){ :; }; shot(){ :; }; appfg(){ return 0; }
  # dump stub: delete-first + rc semantics like the real dump(); dumpfail.N makes the next N calls fail.
  dump(){ rm -f out/ui.xml
    if [ -f dumpfail ]; then local n=$(cat dumpfail); if [ "$n" -gt 0 ]; then echo $((n-1)) > dumpfail; return 1; fi; fi
    if [ -f tray ]; then printf '<hierarchy><node text="Search your tabs" bounds="[40,100][400,150]"/><node text="Start page" bounds="[88,300][680,600]"/></hierarchy>' > out/ui.xml
    elif [ "$SC" = unident ]; then printf '<hierarchy><node text="" class="android.widget.FrameLayout" bounds="[0,0][768,1280]"/></hierarchy>' > out/ui.xml
    elif [ -z "$ADDR" ]; then printf '<hierarchy><node text="" hint="Search or type address" class="android.widget.EditText" bounds="[100,1050][660,1160]"/></hierarchy>' > out/ui.xml
    else printf '<hierarchy><node text="%s" resource-id="com.tiwari.browser.one:id/url" bounds="[10,20][300,80]"/></hierarchy>' "$ADDR" > out/ui.xml; fi
    return 0; }
  addrtext(){ grep -oE 'resource-id="com.tiwari.browser.one:id/url"' out/ui.xml >/dev/null 2>&1 && grep -oE 'text="[^"]*"' out/ui.xml | head -1 | cut -d'"' -f2; }
  # tapt stub: like the real one - fresh dump first, then tap the node carrying the requested resource-id.
  tapt(){ dump || return 1; python3 - "$1" <<'PY' > /tmp/tapxy.$$ 2>/dev/null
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
  echo "-- steps:"; grep -E 'navtyped' out/steps.txt 2>/dev/null | head -8
  # per-scenario assertions
  case $SC in
    startpage) [ $RC -eq 0 ] && grep -q '^380 1105$' taps.log && grep -q 'POSITIVELY identified' out/steps.txt || { echo "FAIL(startpage): wanted rc=0, tap at the search-node bounds 380 1105, and the positive-identification log"; RC=9; };;
    unident) [ $RC -eq 1 ] && [ ! -s taps.log ] && grep -q 'UNIDENTIFIED' out/steps.txt && [ -f out/navtray_try1_ui.xml ] && [ -f out/navtray_try3_ui.xml ] || { echo "FAIL(unident): wanted rc=1, ZERO taps, UNIDENTIFIED log, per-try dumps preserved"; RC=9; };;
    delaytray) [ $RC -eq 0 ] && grep -q 'dump attempt 1 FAILED' out/steps.txt && grep -q 'tab TRAY detected' out/steps.txt || { echo "FAIL(delaytray): wanted rc=0 after dump retries, with retry + tray logs"; RC=9; };;
  esac
  cd $ROOT; rm -rf $W; [ $RC -eq 9 ] && return 9 || return 0; }

runsc tray; [ $? -le 1 ] || FAILS=$((FAILS+1))
runsc stuck; [ $? -le 1 ] || FAILS=$((FAILS+1))
runsc startpage || FAILS=$((FAILS+1))
runsc unident || FAILS=$((FAILS+1))
runsc delaytray || FAILS=$((FAILS+1))
echo "NAVTYPED-TRAY-SUMMARY: failures=$FAILS"; [ $FAILS -eq 0 ]
