#!/bin/bash
# stagef-stub.sh SCENARIO - runs the REAL stage F block extracted from tools/emu-secure.sh against a stubbed
# adb/UI world, and checks the emitted verdicts. Scenarios: happy, nowrite, norefuse, samepid, cleanbad.
# This validates the new F decision logic (including negative branches) without a device. It is a test of the
# HARNESS, not of the app; no app claims come from it.
set -u; SC=${1:?scenario}; cd "$(dirname "$0")/../.."
ST=$(mktemp -d); trap 'rm -rf "$ST"' EXIT
mkdir -p out "$ST/files/offline" "$ST/shared_prefs"; R=out/result-stub-$SC.txt; : > $R; : > out/steps.txt
START=$SECONDS; BUDGET=570; PKG=com.tiwari.browser.one; ACT=.MainActivity; STAGES=${STAGELIST:-F}
stage_on(){ case ",${STAGELIST:-F}," in *,"$1",*) return 0;; esac; return 1; }
ok(){ echo "PASS: $1" >> $R; }; bad(){ echo "FAIL: $1" >> $R; }; nr(){ echo "NOTRUN: $1" >> $R; }
need(){ return 0; }; nap(){ :; }; chk(){ :; }
shot(){ :; }; appfg(){ return 0; }; tapt(){ return ${NOMENU:+1}0 2>/dev/null || return 0; }
dump(){ printf '<node text="%s" bounds="[0,0][10,10]" />\n' "${DUMPTEXT:-}" > out/ui.xml; return 0; }
addrtext(){ if [ "$PRIVATE" = 1 ]; then case "${ADDR:-}" in http*) echo "$ADDR";; *) echo "Private tab";; esac; else echo "${ADDR:-}"; fi; }
EVF=$ST/ev.log; : > $EVF
[ "${STALEPRIV:-}" = 1 ] && echo "pagestop success=true priv=true" >> $EVF   # stale line from "earlier activity": must never prove a later intent
ev(){ A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -c -- "$1"; }   # same transport as the harness: every poll is an adb call (drives the stub's delayed-event counter)
waitev(){ local i; for i in $(seq 1 ${2:-30}); do [ "$(ev "$1")" -ge "${3:-1}" ] && return 0; done; return 1; }   # polls like the harness (no nap in stub time) - lets DELAYEDPRIV's late pagestop land mid-wait
evlast(){ grep -- "$1" $EVF | tail -1; }
BMURLS=(); RLURLS=(); NOTETXT=""; PRIVATE=0; PIDCUR=1000; OLDPID=; TYPED=; DUMPTEXT=; ADDR=; LASTWEB=
emit_prefs(){ { echo '<map>'; echo '<set name="bookmarks">'; for u in "${BMURLS[@]:-}"; do [ -n "$u" ] && echo "<string>$u</string>"; done; echo '</set>'; echo '<set name="readlater">'; for u in "${RLURLS[@]:-}"; do [ -n "$u" ] && echo "<string>$u</string>"; done; echo '</set>'; [ -n "$NOTETXT" ] && echo "<string name=\"notes\">$NOTETXT</string>"; echo '</map>'; } > "$ST/shared_prefs/tiwari.xml"; }
pagename(){ case "$1" in *bookmarks) echo bookmarks;; *offline) echo offline;; *read-later) echo read_later;; *link-cleaner) echo linkclean;; *notes) echo notes;; *password-generator) echo passgen;; *tabs) echo tabs;; *history) echo history;; *) echo unknown;; esac; }
navtyped(){ local u=$1 pn; ADDR="$u"
  case "$u" in
    tiwari://history) if [ "$PRIVATE" = 1 ]; then [ "${NOREFUSE:-}" = 1 ] || echo "secure_private_refused page=history" >> $EVF; DUMPTEXT="Private tab"; else echo port_accepted >> $EVF; echo "doc_reply bytes=900 page=history" >> $EVF; echo "msg_ok op=ready page=history" >> $EVF; echo "pagestop success=true priv=false" >> $EVF; DUMPTEXT=$(cat "$ST/files/local_history.json" 2>/dev/null); fi; return 0;;
    tiwari://*) pn=$(pagename "$u"); [ "${NOBIND:-}" = 1 ] && return 1
      echo port_accepted >> $EVF; echo "doc_reply bytes=700 page=$pn" >> $EVF; echo "msg_ok op=ready page=$pn" >> $EVF
      case "$pn" in bookmarks) DUMPTEXT="${BMURLS[*]:-}";; offline) ls "$ST/files/offline/"* >/dev/null 2>&1 && DUMPTEXT="PRIVMARK-SAMPLE-fixture-not-real" || DUMPTEXT="";; read_later) DUMPTEXT="${RLURLS[*]:-}";; notes) DUMPTEXT="$NOTETXT";; linkclean) DUMPTEXT="Web address";; *) DUMPTEXT="$pn page";; esac
      return 0;;
    http*) LASTWEB="$u"; [ "${WEBFAIL:-}" = 1 ] && return 1
      local pv=false; [ "$PRIVATE" = 1 ] && pv=true; echo "pagestop success=true priv=$pv" >> $EVF
      if [ "$PRIVATE" = 1 ]; then [ "${PRIVLEAK:-}" = 1 ] && echo "{\"u\":\"$u\"}" >> "$ST/files/local_history.json"
      else case "$u" in *f=norm-*) [ "${NOWRITE:-}" = 1 ] || echo "{\"u\":\"$u\"}" >> "$ST/files/local_history.json";; *) echo "{\"u\":\"$u\"}" >> "$ST/files/local_history.json";; esac; fi
      case "$u" in *flink.html) DUMPTEXT="SAMPLE-fixture-not-real link";; *) [ "${WEBNOMARK:-}" = 1 ] && DUMPTEXT="generic page" || DUMPTEXT="PRIVMARK-SAMPLE-fixture-not-real";; esac
      return 0;;
  esac; return 0; }
type_in(){ local q; q=$(printf %s "$1" | sed "s/'/'\\\\''/g"); A shell "input text '$q'"; }
tapsheet(){ local l=$1
  [ "${TS_STUCK:-}" = 1 ] && return 2
  [ "${TS_OFFSCREEN:-}" = 1 ] && echo "(stub: row found after in-sheet scroll)"
  [ "${TS_NOOP:-}" = 1 ] && return 1
  tapact "$@"; }
tapact(){ local l=$1
  case "$l" in
    "Add bookmark") [ "${NOMENU:-}" = 1 ] && return 1; BMURLS+=("$LASTWEB"); emit_prefs;;
    "Save offline") echo "PRIVMARK-SAMPLE-fixture-not-real body" > "$ST/files/offline/1-1.txt";;
    "PRIVMARK-SAMPLE") : ;;
    "Delete") : ;;
    "Delete this offline copy") rm -f "$ST/files/offline/"*;;
    "Delete this note") NOTETXT=""; emit_prefs; DUMPTEXT="";;
    "Save link for later") RLURLS+=("http://10.0.2.2:8000/privmark.html?f=rlt-fixture"); emit_prefs;;
    "Move to bookmarks") BMURLS+=("${RLURLS[@]:-}"); RLURLS=(); emit_prefs;;
    "Web address") : ;;
    "Clean") if [ "${CLEANBAD:-}" = 1 ]; then DUMPTEXT="$TYPED"; else DUMPTEXT=$(printf '%s' "$TYPED" | python3 -c 'import sys; u=sys.stdin.read(); h,_,q=u.partition("?"); ks=[p for p in q.split("&") if p and not p.split("=")[0].startswith("utm_") and p.split("=")[0]!="gclid"]; print(h+("?"+"&".join(ks) if ks else ""))'); fi;;
    "Add") : ;;
    "Save") NOTETXT="$TYPED"; emit_prefs; DUMPTEXT="$TYPED";;
    "SAMPLE-fixture-not-real-F2") : ;;
    "Make a new one") : ;;
    "Copy") : ;;
    *) return 1;;
  esac; return 0; }
A(){ # adb stub modeling the REAL transport
  if [ "${DELAYEDPRIV:-}" = 1 ] && [ ! -f "$ST/delay.done" ]; then local dn; dn=$(cat "$ST/delay.ctr" 2>/dev/null || echo 0); dn=$((dn+1)); echo $dn > "$ST/delay.ctr"
    [ "$dn" -ge 4 ] && { echo "pagestop success=true priv=true" >> $EVF; touch "$ST/delay.done"; }; fi
  # adb space-joins every arg after "shell" into ONE command line, then the
  # device shell tokenizes it (honoring only the quotes that survived the join). A multi-arg sh -c payload loses its
  # quoting in the join and collapses to its first word - the run 46/47 readback bug is reproduced by this stub.
  [ "$1" = "logcat" ] && { cat $EVF; return 0; }
  [ "$1" = "shell" ] || return 0
  local CMDLINE="${*:2}"
  eval "set -- $CMDLINE"   # device-shell tokenization of the joined line (stub world: harness-fixed strings only)
  case "${1:-}" in
    input) [ "${2:-}" = "text" ] && TYPED="${3:-}"; return 0;;
    pidof) [ -n "$PIDCUR" ] && echo "$PIDCUR"; return 0;;
    wm) echo "Physical size: 768x1280"; return 0;;
    dumpsys) echo "  mCurrentFocus=Window{deadbef u0 $PKG/$ACT}"; return 0;;
    am) case "$*" in
      *force-stop*) OLDPID=$PIDCUR; PIDCUR="";;
      *SHORTCUT_PRIVATE_TAB*) ADDR=""; PIDCUR=${PIDCUR:-$((3000+RANDOM))}
        if [ "${STALEPRIV:-}" = 1 ]; then :   # failed-intent model: NO fresh pagestop AND no private UI - the pre-seeded old line must not count
        else PRIVATE=1; fi
        if [ "${STALEPRIV:-}" = 1 ]; then :
        elif [ "${DELAYEDPRIV:-}" = 1 ]; then rm -f "$ST/delay.ctr" "$ST/delay.done"   # late pagestop: file-counter in A() emits it on the ~3rd following adb call (waitev polls must catch it)
        else echo "pagestop success=true priv=true" >> $EVF; fi;;
      *SHORTCUT_NEW_TAB*) PRIVATE=0; ADDR="";;
      *TEST_CLIP_CHECK*) echo "clipboard_readback match=true chars=16" >> $EVF;;
      *"am start -n $PKG/$ACT") [ -z "$PIDCUR" ] && { if [ "${SAMEPID:-}" = 1 ]; then PIDCUR=$OLDPID; else PIDCUR=$((2000+RANDOM)); fi; [ "${RESTORE_PRIVATE:-}" = 1 ] && PRIVATE=1; };;
      *"am start"*);;
      esac; return 0;;
    run-as) [ "${RUNAS_FAIL:-}" = 1 ] && return 1
      local cmd; if [ "${3:-}" = "sh" ] && [ "${4:-}" = "-c" ]; then cmd="${5:-}"; else cmd="${*:3}"; fi
      cmd="${cmd//files\//$ST/files/}"; cmd="${cmd//shared_prefs\//$ST/shared_prefs/}"
      eval "$cmd" </dev/null; return 0;;
  esac; return 0; }
# scenario flags
case "$SC" in happy) : ;; nowrite) NOWRITE=1;; norefuse) NOREFUSE=1;; samepid) SAMEPID=1;;
  cleanbad) STAGELIST="F,FM"; CLEANBAD=1;; runasfail) STAGELIST="F,FM"; RUNAS_FAIL=1;;
  tsnoop) STAGELIST="F,FM"; TS_NOOP=1;; tsoffscreen) STAGELIST="F,FM"; TS_OFFSCREEN=1;; tsstuck) STAGELIST="F,FM"; TS_STUCK=1;;
  restoreprivate) STAGELIST="F,FM"; RESTORE_PRIVATE=1;;
  stalepriv) STALEPRIV=1;; delayedpriv) DELAYEDPRIV=1;;
  webnomark) WEBNOMARK=1;; oldstyle) OLDSTYLE=1;;
  *) echo "unknown scenario $SC"; exit 2;; esac
# baseline: one pre-existing history entry + empty prefs
echo '{"u":"http://old.example/","t":"pre","ts":1}' > "$ST/files/local_history.json"; emit_prefs
[ "${STALEPRIV:-}" = 1 ] && echo "pagestop success=true priv=true" >> $EVF   # stale line from "earlier activity": the harness baseline must absorb it, never count it as THIS intent's proof
if [ "${OLDSTYLE:-}" = 1 ]; then
  OUT=$(A shell run-as $PKG sh -c "cat files/local_history.json" 2>/dev/null)
  echo "oldstyle: multi-arg readback returned ${#OUT} bytes (0 reproduces the space-join bug: device ran 'sh -c cat' = cat with no args)"
  OUT2=$(A shell "run-as $PKG sh -c 'cat files/local_history.json'" 2>/dev/null)
  echo "oldstyle: single-arg form returned ${#OUT2} bytes (nonzero = frun quoting preserves the remote payload)"
  exit 0
fi
# extract and run the REAL stage F block
sed -n '/^# v446 stage F/,/^fi$/p' tools/emu-secure.sh > "$ST/stageF.sh"
grep -q 'v446 stage F' "$ST/stageF.sh" || { echo 'F block extraction FAILED'; exit 2; }
source "$ST/stageF.sh"
# fclean regression (run-48 bug): a payload sharing its line with the sentinel must survive; raw and parsed views must agree.
mkdir -p out
printf '{"u":"x","t":"","ts":1}__FREAD_OK__\n' > out/fclean-regression.json
fclean out/fclean-regression.json > out/fclean-regression.clean.json
grep -qF '{"u":"x","t":"","ts":1}' out/fclean-regression.clean.json || { echo "STUB SELF-TEST FAILED: fclean destroyed a same-line payload"; exit 3; }
grep -qF '"u":"x"' out/fclean-regression.json && grep -qF '"u":"x"' out/fclean-regression.clean.json || { echo "STUB SELF-TEST FAILED: raw-vs-parsed disagreement"; exit 3; }
printf '__FREAD_ABSENT__\n' > out/fclean-absent.json
[ "$(fclean out/fclean-absent.json | tr -d '\n')" = "" ] || { echo "STUB SELF-TEST FAILED: fclean leaked an ABSENT marker"; exit 3; }
[ "$(freadstate out/fclean-regression.json)" = "ok" ] && [ "$(freadstate out/fclean-absent.json)" = "absent" ] || { echo "STUB SELF-TEST FAILED: freadstate misread"; exit 3; }
rm -f out/fclean-regression.json out/fclean-regression.clean.json out/fclean-absent.json

echo "=== $SC verdicts ==="; cat $R
