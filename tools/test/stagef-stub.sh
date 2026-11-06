#!/bin/bash
# stagef-stub.sh SCENARIO - runs the REAL stage F block extracted from tools/emu-secure.sh against a stubbed
# adb/UI world, and checks the emitted verdicts. Scenarios: happy, nowrite, norefuse, samepid, cleanbad.
# This validates the new F decision logic (including negative branches) without a device. It is a test of the
# HARNESS, not of the app; no app claims come from it.
set -u; SC=${1:?scenario}; cd "$(dirname "$0")/../.."; export TIWARI_UI_STUB=1   # explicit: flat ui.py fallback exists ONLY under this stub
ST=$(mktemp -d); trap 'rm -rf "$ST"' EXIT
mkdir -p out "$ST/files/offline" "$ST/shared_prefs"; R=out/result-stub-$SC.txt; : > $R; : > out/steps.txt
START=$SECONDS; BUDGET=570; PKG=com.tiwari.browser.one; ACT=.MainActivity; STAGES=${STAGELIST:-F}
stage_on(){ case ",${STAGELIST:-F}," in *,"$1",*) return 0;; esac; return 1; }
ok(){ echo "PASS: $1" >> $R; }; bad(){ echo "FAIL: $1" >> $R; }; nr(){ echo "NOTRUN: $1" >> $R; }
badt(){ if [ "${DIAG:-1}" -eq 0 ]; then nr "$1 [release tier: diagnostic evidence unavailable by build design - NOTRUN, not a failure]"; else bad "$1"; fi; }   # harness-exact (v497)
need(){ return 0; }; nap(){ :; }; chk(){ :; }
shot(){ :; }; appfg(){ return 0; }; tapt(){ return ${NOMENU:+1}0 2>/dev/null || return 0; }
dump(){ case "${DUMPMODE:-}" in
    chrome1) if [ -f "$ST/swiped" ]; then printf '<node text="%s" bounds="[0,0][10,10]" />\n' "${DUMPTEXT:-}" > out/ui.xml; else printf '<node text="tiwari://history History Search history Export Clear - Everything" bounds="[0,0][10,10]" />\n' > out/ui.xml; fi;;   # run-51 model: page chrome renders, rows start BELOW the fold
    chrome) printf '<node text="tiwari://history History Search history Export Clear - Everything" bounds="[0,0][10,10]" />\n' > out/ui.xml;;   # rows never render (store-present + UI-absent model)
    *) [ "${DUMPFAIL:-}" = 1 ] && { rm -f out/ui.xml; return 2; }
       if [ "${LISTMODE:-}" = 1 ]; then dumplist; else printf '<node text="%s" bounds="[0,0][10,10]" />\n' "$(esc "${DUMPTEXT:-}")" > out/ui.xml; fi;; esac; return 0; }
# v461 evolving-view model: a list page renders identity chrome + filler + content rows through a swipe-advanced
# window (2 rows/screen). Real pages render controls first and rows below the fold even with ONE entry (run-51 lesson).
esc(){ printf '%s' "$1" | sed 's/&/\&amp;/g; s/"/\&quot;/g; s/</\&lt;/g'; }
listrows(){ local pn; pn=$(pagename "${ADDR:-}"); local i
  for i in $(seq 1 ${FILLER:-0}); do echo "FILLER-SAMPLE row $i"; done
  case "$pn" in
    bookmarks) local u; for u in "${BMURLS[@]:-}"; do [ -n "$u" ] && echo "$u"; done;;
    notes) [ -n "$NOTETXT" ] && echo "$NOTETXT";;
    read_later) local u; for u in "${RLURLS[@]:-}"; do [ -n "$u" ] && echo "$u"; done; [ ${#RLURLS[@]} -gt 0 ] && echo "Move to bookmarks";;
    offline) if [ "${RV:-}" = 1 ]; then echo "Back"; echo "PRIVMARK-SAMPLE-fixture-not-real body"; echo "FILLER-SAMPLE rv 1"; echo "FILLER-SAMPLE rv 2"; [ "${NODELETE:-}" = 1 ] || { [ "${OFFASK:-}" = 1 ] && echo "Delete this offline copy? The original page and Read later are not affected." || echo "Delete"; }; else ls "$ST/files/offline/"* >/dev/null 2>&1 && echo "PRIVMARK-SAMPLE-fixture-not-real"; fi;;   # RV=1 models the REAL reading view (InternalDocs: Back + article, THEN Delete below the fold) - Back/marker are WINDOWED rows now: legitimate scrolling hides them (they are corroboration, never identity); OFFASK confirm title is the REAL s_off_delete_q (strings_ui.xml:784) replacing the ask row when pending=off.del)
  esac; }
fieldnode(){ case "$(pagename "${ADDR:-}")" in
    notes) printf '<node text="Add" content-desc="" clickable="false" focusable="false" bounds="[64,631][121,669]" />\n<node text="%s" content-desc="" hint="Add" clickable="true" focusable="true" bounds="[64,681][704,1108]" />\n' "$(esc "${TYPED:-}")"
      if [ "${EDITOR:-}" = 1 ]; then printf '<node class="android.widget.EditText" text="%s" content-desc="" hint="Notes" clickable="true" focusable="true" bounds="[64,681][704,1108]" />\n<node text="Copy" content-desc="" clickable="true" focusable="true" bounds="[220,1132][320,1219]" />\n<node text="Delete" content-desc="" clickable="true" focusable="true" bounds="[64,1132][196,1219]" />\n' "$(esc "${NOTETXT:-}")"; [ "${ASK:-}" = 1 ] && printf '<node text="Delete this note?" content-desc="" clickable="true" focusable="true" bounds="[64,1240][500,1280]" />\n'; fi;;
    linkclean) printf '<node text="Web address" content-desc="" clickable="false" focusable="false" bounds="[64,671][249,709]" />\n<node text="%s" content-desc="" hint="Web address" clickable="true" focusable="true" bounds="[32,738][736,852]" />\n' "$(esc "${TYPED:-}")";; esac; }
    # REAL CUR run 42154142076 a11y shape: a NON-clickable label node (android.view.View, text only), and BELOW
    # it the clickable/focusable input with EMPTY text/cd and the label in hint= (android.widget.EditText on
    # notes; typed text lands in text=). The old FIELD selection missed it because hits are text/cd-based.
listchrome(){ case "$(pagename "${ADDR:-}")" in
    bookmarks) echo "tiwari://bookmarks Bookmarks";; notes) echo "tiwari://notes Notes Add${TYPED:+ $TYPED} Save";;
    read_later) echo "tiwari://read-later Read later";; offline) if [ "${RV:-}" = 1 ]; then echo "tiwari://offline Offline reading PRIVMARK-SAMPLE-fixture-not-real"; else echo "tiwari://offline Offline reading"; fi;; *) echo "";; esac; }
rvnode(){ [ "$(pagename "${ADDR:-}")" = offline ] && [ "${RV:-}" = 1 ] && printf '<node text="Back" content-desc="" clickable="true" focusable="true" bounds="[64,360][200,400]" />\n'; }
    # notes input field + Save button live ABOVE the scrolling rows on the real page (controls first):
    # model them in the always-rendered chrome line, not the windowed rows (window math must not shift).
dumplist(){ local chrome; chrome=$(listchrome)
  [ -z "$chrome" ] && { local fn; fn=$(fieldnode); if [ -n "$fn" ]; then { echo '<hierarchy>'; printf '<node text="%s" bounds="[0,0][10,10]" />\n' "$(esc "${DUMPTEXT:-}")"; printf '%s' "$fn"; echo '</hierarchy>'; } > out/ui.xml; else printf '<node text="%s" bounds="[0,0][10,10]" />\n' "$(esc "${DUMPTEXT:-}")" > out/ui.xml; fi; return 0; }
  local off=0 n max i y; [ -f $ST/off ] && off=$(cat $ST/off)
  { echo '<hierarchy>'
    if { [ "${LOSEID:-}" != 1 ] || [ ! -f $ST/swidlose ]; }; then printf '<node text="%s" bounds="[10,10][400,50]" />\n' "$chrome"; fi
    fieldnode
    y=100; i=0
    while IFS= read -r row; do i=$((i+1)); [ $i -le $off ] && continue; [ $i -gt $((off+2)) ] && break
      printf '<node text="%s" bounds="[10,%d][300,%d]" />\n' "$(esc "$row")" $y $((y+40)); y=$((y+60))
    done < <(listrows)
    if [ "${NEVERSTABLE:-}" = 1 ] || { [ "${UNTOP:-}" = 1 ] && [ "$off" -eq 0 ]; }; then local dc; dc=$(( $(cat $ST/dc 2>/dev/null || echo 0) + 1 )); echo $dc > $ST/dc; printf '<node text="tick %d" bounds="[10,600][300,640]" />\n' $dc; fi   # UNTOP: top region unstable, lower rows stable
    echo '</hierarchy>'; } > out/ui.xml; }
addrtext(){ if [ "$PRIVATE" = 1 ]; then case "${ADDR:-}" in http*) echo "$ADDR";; *) echo "Private tab";; esac; else echo "${ADDR:-}"; fi; }
EVF=$ST/ev.log; : > $EVF
emitraw(){ local tag=$1; shift; echo "11-05 18:00:00.000  2554  2554 I $tag: $*" >> $EVF; }   # replay: real device line shape (pad like logcat: evidence tag is unpadded in capture, pagestop tag padded)
emit(){ local tag=$1; shift; if [ "${DIAG:-1}" -eq 0 ] && [ "$tag" = "TIWARI_EVIDENCE" ]; then return 0; fi; if [ "${REPLAY:-}" = 1 ]; then case "$tag" in TIWARI) emitraw "TIWARI  " "$*";; *) emitraw "$tag" "$*";; esac; else echo "$*" >> $EVF; fi; }   # relworld: release builds emit no TestEvidence lines by build design; pagestop=TIWARI (padded, as captured); classic mode: bare message
[ "${STALEPRIV:-}" = 1 ] && emit TIWARI "pagestop success=true priv=true"   # stale line from "earlier activity": must never prove a later intent
ev(){ A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -c -- "$1"; }   # same transport as the harness: every poll is an adb call (drives the stub's delayed-event counter)
waitev(){ [ "${DIAG:-1}" -eq 0 ] && return 1; local i; for i in $(seq 1 ${2:-30}); do [ "$(ev "$1")" -ge "${3:-1}" ] && return 0; done; return 1; }   # harness-exact incl. v497 release fast-fail   # polls like the harness (no nap in stub time) - lets DELAYEDPRIV's late pagestop land mid-wait
evlast(){ A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -- "$1" | tail -1; }   # harness-exact (emu-secure.sh); replay mode routes it through the real tag filter
evp(){ A logcat -d -s TIWARI:I 2>/dev/null | grep -c -- "$1"; }   # stub: EVF is tag-agnostic; same callsite shape as the harness
BMURLS=(); RLURLS=(); NOTETXT=""; PRIVATE=0; PIDCUR=1000; OLDPID=; TYPED=; DUMPTEXT=; ADDR=; LASTWEB=
emit_prefs(){ local bl rl; bl=$(for u in "${BMURLS[@]:-}"; do [ -n "$u" ] && printf '{&quot;t&quot;:&quot;%s&quot;,&quot;u&quot;:&quot;%s&quot;},' "$u" "$u"; done); rl=$(for u in "${RLURLS[@]:-}"; do [ -n "$u" ] && printf '{&quot;t&quot;:&quot;%s&quot;,&quot;u&quot;:&quot;%s&quot;},' "$u" "$u"; done); { echo '<map>'; echo "<string name=\"bookmarks\">[${bl%,}]</string>"; echo "<string name=\"readlater\">[${rl%,}]</string>"; [ -n "$NOTETXT" ] && echo "<string name=\"notes\">$NOTETXT</string>"; echo '</map>'; } > "$ST/shared_prefs/tiwari.xml"; }   # REAL Android layout (run56): one-line string prefs, no <set>; the old <set> model is what let the awk-range counting bug hide
pagename(){ case "$1" in *bookmarks) echo bookmarks;; *offline) echo offline;; *read-later) echo read_later;; *link-cleaner) echo linkclean;; *notes) echo notes;; *password-generator) echo passgen;; *tabs) echo tabs;; *history) echo history;; *) echo unknown;; esac; }
navtyped(){ local u=$1 pn; ADDR="$u"; RV=; rm -f "$ST/off" "$ST/swidlose"   # a fresh page load starts at the top (and leaves any reading view)
  case "$u" in
    tiwari://history) if [ "$PRIVATE" = 1 ]; then [ "${NOREFUSE:-}" = 1 ] || emit TIWARI_EVIDENCE "secure_private_refused page=history"; DUMPTEXT="Private tab"; else emit TIWARI_EVIDENCE port_accepted; emit TIWARI_EVIDENCE "doc_reply bytes=900 page=history"; emit TIWARI_EVIDENCE "msg_ok op=ready page=history"; emit TIWARI "pagestop success=true priv=false"; DUMPTEXT="tiwari://history History Search history Export $(cat "$ST/files/local_history.json" 2>/dev/null)"; [ "${RESTARTED:-}" = 1 ] && [ -n "${PR_MODE:-}" ] && DUMPMODE="$PR_MODE"; [ "${RESTARTED:-}" = 1 ] && [ "${RELNOID:-}" = 1 ] && DUMPTEXT="generic page"; fi; return 0;;   # relnoid: the history page never renders its identity post-restart (release readiness poll must NOT see it)
    tiwari://*) pn=$(pagename "$u"); [ "${NOBIND:-}" = 1 ] && return 1
      emit TIWARI_EVIDENCE port_accepted; emit TIWARI_EVIDENCE "doc_reply bytes=700 page=$pn"; emit TIWARI_EVIDENCE "msg_ok op=ready page=$pn"
      case "$pn" in bookmarks) DUMPTEXT="${BMURLS[*]:-}";; offline) ls "$ST/files/offline/"* >/dev/null 2>&1 && DUMPTEXT="PRIVMARK-SAMPLE-fixture-not-real" || DUMPTEXT="";; read_later) DUMPTEXT="${RLURLS[*]:-}";; notes) DUMPTEXT="$NOTETXT";; linkclean) DUMPTEXT="Web address";; *) DUMPTEXT="$pn page";; esac
      return 0;;
    http*) LASTWEB="$u"; [ "${WEBFAIL:-}" = 1 ] && return 1
      local pv=false; [ "$PRIVATE" = 1 ] && pv=true; emit TIWARI "pagestop success=true priv=$pv"
      if [ "$PRIVATE" = 1 ]; then [ "${PRIVLEAK:-}" = 1 ] && echo "{\"u\":\"$u\"}" >> "$ST/files/local_history.json"
      else case "$u" in *f=norm-*) [ "${NOWRITE:-}" = 1 ] || echo "{\"u\":\"$u\"}" >> "$ST/files/local_history.json";; *) echo "{\"u\":\"$u\"}" >> "$ST/files/local_history.json";; esac; fi
      case "$u" in *flink.html) DUMPTEXT="SAMPLE-fixture-not-real link";; *) [ "${WEBNOMARK:-}" = 1 ] && DUMPTEXT="generic page" || DUMPTEXT="PRIVMARK-SAMPLE-fixture-not-real";; esac
      return 0;;
  esac; return 0; }
type_in(){ local q; q=$(printf %s "$1" | sed "s/'/'\\\\''/g"); A shell "input text '$q'"; }
tapfield(){ local l=$1
  [ "${FIELDMISS:-}" = 1 ] && return 1
  [ "${FIELDNOFOCUS:-}" = 1 ] && return 2
  case "$l" in "Web address"|"Add") return 0;; *) return 1;; esac; }
tapsheet(){ local l=$1
  [ "${TS_STUCK:-}" = 1 ] && return 2
  [ "${TS_OFFSCREEN:-}" = 1 ] && echo "(stub: row found after in-sheet scroll)"
  [ "${TS_NOOP:-}" = 1 ] && return 1
  tapact "$@"; }
tapact(){ local l=$1
  case "$l" in
    "More") : ;;
    "Add bookmark") [ "${NOMENU:-}" = 1 ] && return 1; BMURLS+=("$LASTWEB"); emit_prefs;;
    "Save offline") if [ "${F5NOACT:-}" = 1 ]; then :; elif [ "${F5NOREAD:-}" = 1 ]; then emit TIWARI_EVIDENCE "menu_offline_save"; emit TIWARI_EVIDENCE "offline_save_none"; else emit TIWARI_EVIDENCE "menu_offline_save"; emit TIWARI_EVIDENCE "offline_save_stored"; echo "PRIVMARK-SAMPLE-fixture-not-real body" > "$ST/files/offline/1-1.txt"; fi;;
    "PRIVMARK-SAMPLE") [ "$(pagename "${ADDR:-}")" = offline ] && { RV=1; emit TIWARI_EVIDENCE "doc_reply bytes=1313 page=offline"; emit TIWARI_EVIDENCE "msg_ok op=ready page=offline"; };;   # tapping the saved entry opens the reading view (CUR: the app serves a FRESH doc for the entry - 763B list doc -> 1313B reading-view doc)
    "Delete") [ "${EDITOR:-}" = 1 ] && { ASK=1; emit TIWARI_EVIDENCE "msg_ok op=act page=notes cls=act.other geo=16,520,200,570 ev=100,545 vp=384,503,60 sr=1"; }; [ "$(pagename "${ADDR:-}")" = offline ] && [ "${RV:-}" = 1 ] && [ "${NODELETE:-}" != 1 ] && OFFASK=1;;   # offline RV ask -> pending=off.del (InternalDocs.kt:303-304)
    "=Delete this offline copy? The original page and Read later are not affected.") [ "${OFFASK:-}" = 1 ] && { rm -f "$ST/files/offline/"*; OFFASK=; emit TIWARI_EVIDENCE "msg_ok op=act page=offline cls=act.other geo=16,404,368,455 ev=192,430 vp=384,503,484 sr=1"; };;   # v490 FULL real label; confirm only after the ask (pending gate)
    "=Delete this note?") [ "${ASK:-}" = 1 ] && { NOTETXT=""; EDITOR=; ASK=; emit_prefs; DUMPTEXT=""; emit TIWARI_EVIDENCE "msg_ok op=act page=notes cls=act.other geo=16,600,300,650 ev=150,620 vp=384,503,60 sr=1"; };;   # v490 FULL real label (s_note_delete_q); confirm only after the ask
    "Save link for later") RLURLS+=("http://10.0.2.2:8000/privmark.html?f=rlt-fixture"); emit_prefs;;
    "Move to bookmarks") case "${F7MODE:-}" in
        nomove|latemove) : ;;   # latemove: prefs still show readlater at readback1; the rb2 swap models the late commit
        loss) RLURLS=(); emit_prefs;;
        dup) BMURLS+=("${RLURLS[@]:-}"); emit_prefs;;
        *) BMURLS+=("${RLURLS[@]:-}"); RLURLS=(); emit_prefs;;
      esac
      case "${F7MODE:-}" in
        nocls) emit TIWARI_EVIDENCE "msg_ok op=act page=read_later";;   # pre-v469 build shape: no cls field at all
        wrongcls) emit TIWARI_EVIDENCE "msg_ok op=act page=read_later cls=act.rl.rm";;   # REAL emitted wrong family (index stripped, as BridgeGate emits it)
        malcls) emit TIWARI_EVIDENCE "msg_ok op=act page=read_later cls=act.other";;   # malformed/unlisted family bucket
        idxcls) emit TIWARI_EVIDENCE "msg_ok op=act page=read_later cls=act.rl.rm.0";;   # indexed class that should have been stripped
        *) emit TIWARI_EVIDENCE "msg_ok op=act page=read_later cls=act.rl.move";;   # real TEST_BUILD shape for the Move control family
      esac
      case "${F7MODE:-}" in
        badxml) printf 'GARBAGE-NOT-XML\n' > "$ST/shared_prefs/tiwari.xml";;
        nofile) rm -f "$ST/shared_prefs/tiwari.xml";;
      esac
      [ -n "${RB2MODE:-}" ] && touch "$ST/f7rb.armed";;
    "Web address") : ;;
    "Clean") if [ "${CLEANBAD:-}" = 1 ]; then DUMPTEXT="$TYPED"; else DUMPTEXT=$(printf '%s' "$TYPED" | python3 -c 'import sys; u=sys.stdin.read(); h,_,q=u.partition("?"); ks=[p for p in q.split("&") if p and not p.split("=")[0].startswith("utm_") and p.split("=")[0]!="gclid"]; print(h+("?"+"&".join(ks) if ks else ""))'); fi;;
    "Add") : ;;
    "Save") NOTETXT="$TYPED"; TYPED=; emit_prefs; DUMPTEXT="$NOTETXT"; emit TIWARI_EVIDENCE "msg_ok op=act page=notes cls=act.note.new";;
    "SAMPLE-fixture-not-real-F2") EDITOR=1; emit TIWARI_EVIDENCE "msg_ok op=act page=notes cls=act.other geo=16,444,368,513 ev=192,460 vp=384,503,0 sr=1";;   # REAL TEST_BUILD row-dispatch shape (CUR3 run 42163009884): sr=1, event inside the row rect
    "Make a new one") [ "${PGNOGEN:-}" = 1 ] && return 1;;
    "Copy") [ "${PGNOCOPY:-}" = 1 ] && return 1;;
    *) return 1;;
  esac; return 0; }
schedule(){ echo "$1|$2" >> "$ST/sched"; }   # replay: reveal this raw line once the adb-call counter reaches $1
reveal(){ [ -s "$ST/sched" ] || return 0; local n; n=$(wc -l < "$ST/calls" 2>/dev/null || echo 0); local keep=$ST/sched.keep; : > $keep
  while IFS='|' read -r at line; do if [ "$at" -le "$n" ] 2>/dev/null; then echo "$line" >> $EVF; else echo "$at|$line" >> $keep; fi; done < "$ST/sched"; mv $keep "$ST/sched"; }
A(){ # adb stub modeling the REAL transport
  if [ "${REPLAY:-}" = 1 ]; then echo x >> "$ST/calls"; reveal; fi   # replay: every adb call advances time; scheduled log lines surface by call order (before/after timing preserved)
  if [ "${DELAYEDPRIV:-}" = 1 ] && [ ! -f "$ST/delay.done" ]; then local dn; dn=$(cat "$ST/delay.ctr" 2>/dev/null || echo 0); dn=$((dn+1)); echo $dn > "$ST/delay.ctr"
    [ "$dn" -ge 4 ] && { emit TIWARI "pagestop success=true priv=true"; touch "$ST/delay.done"; }; fi
  # adb space-joins every arg after "shell" into ONE command line, then the
  # device shell tokenizes it (honoring only the quotes that survived the join). A multi-arg sh -c payload loses its
  # quoting in the join and collapses to its first word - the run 46/47 readback bug is reproduced by this stub.
  if [ "$1" = "logcat" ]; then
    if [ "${REPLAY:-}" = 1 ]; then
      local tag="" prev="" a   # REAL -s semantics: keep only lines whose TAG field matches (logcat pads short tags; the colon may be its own field)
      for a in "$@"; do [ "$prev" = "-s" ] && tag="${a%%:*}"; prev="$a"; done
      if [ -z "$tag" ]; then cat $EVF; else awk -v T="$tag" '$5 ~ /^[VDIWEA]$/ { t=$6; sub(/:$/, "", t); if (t == T) print }' $EVF; fi
    else cat $EVF; fi
    return 0
  fi
  [ "$1" = "shell" ] || return 0
  local CMDLINE="${*:2}"
  case "$CMDLINE" in
    *\'*|*\"*) local TOKS; readarray -t TOKS < <(python3 -c 'import shlex,sys
for t in shlex.split(sys.argv[1]): print(t)' "$CMDLINE"); [ ${#TOKS[@]} -gt 0 ] && set -- "${TOKS[@]}" || set --;;
    *) set -f; set -- $CMDLINE; set +f;;   # no quotes: word-split only, noglob just for this split; && | ; stay inert, never host-executed
  esac   # device-shell tokenization of the joined line, WITHOUT eval (a compound single-arg must not execute on the host - v460)
  case "${1:-}" in
    input) [ "${2:-}" = "text" ] && [ "${TYPENOWHERE:-}" != 1 ] && { TYPED="${3:-}"; [ "$(pagename "${ADDR:-}")" = linkclean ] && DUMPTEXT="Web address $TYPED"; }
      if [ "${2:-}" = "swipe" ]; then touch "$ST/swiped" "$ST/swidlose"; echo $(( $(cat $ST/swct 2>/dev/null || echo 0) + 1 )) > $ST/swct
        if [ "${LISTMODE:-}" = 1 ] && [ "${NEVERSTABLE:-}" != 1 ]; then local off n max; off=$(cat $ST/off 2>/dev/null || echo 0)
          n=$(listrows | wc -l); max=$((n-2)); [ $max -lt 0 ] && max=0
          if [ "${6:-0}" -lt "${4:-0}" ]; then [ $off -lt $max ] && echo $((off+1)) > $ST/off   # finger moves up (y2<y1): content toward bottom
          else [ $off -gt 0 ] && echo $((off-1)) > $ST/off; fi                                # finger moves down (y2>y1): content toward top
        fi
      fi; return 0;;
    pidof) [ -n "$PIDCUR" ] && echo "$PIDCUR"; return 0;;
    wm) case "${2:-}" in density) echo "Physical density: ${STUB_WMD:-320}";; *) echo "Physical size: ${STUB_WM:-768x1280}";; esac; return 0;;
    dumpsys) echo "  mCurrentFocus=Window{deadbef u0 $PKG/$ACT}"; return 0;;
    am) case "$*" in
      *force-stop*) OLDPID=$PIDCUR; PIDCUR="";;
      *SHORTCUT_PRIVATE_TAB*) ADDR=""; PIDCUR=${PIDCUR:-$((3000+RANDOM))}
        if [ "${REPLAY:-}" = 1 ]; then local cn; cn=$(wc -l < "$ST/calls")
          case "$SC" in
            replayfresh) PRIVATE=1; schedule $((cn+1)) "$REAL_PS1"; schedule $((cn+2)) "$REAL_PS2";;   # the two ACTUAL run-50 priv=true lines land right after THIS intent
            replaystale) : ;;   # open fails to produce anything: only the pre-seeded OLD lines exist - baseline must absorb them
            replaydelayed) PRIVATE=1; schedule $((cn+20)) "$REAL_PS1"; schedule $((cn+21)) "$REAL_PS2";;   # lands AFTER the 6-poll identity window: must not count
            replaywrongtag) PRIVATE=1; schedule $((cn+1)) "${REAL_PS1/ I TIWARI  :/ I TIWARI_EVIDENCE:}"; schedule $((cn+2)) "${REAL_PS2/ I TIWARI  :/ I TIWARI_EVIDENCE:}";;   # run-50 inversion reversed: same bytes, evidence tag -> evp must stay blind
            replaymissing) : ;;   # nothing ever lands: identity must stay unproven
            replayconcurrent) schedule $((cn+1)) "${REAL_PS1/ 2554  2554 I/ 2600  2600 I}";;   # PRIVATE stays 0: a FOREIGN private load (pid 2600) lands in the window - count alone would "prove" identity
          esac
        elif [ "${STALEPRIV:-}" = 1 ]; then :   # failed-intent model: NO fresh pagestop AND no private UI - the pre-seeded old line must not count
        else PRIVATE=1; fi
        if [ "${REPLAY:-}" = 1 ]; then :
        elif [ "${STALEPRIV:-}" = 1 ]; then :
        elif [ "${DELAYEDPRIV:-}" = 1 ]; then rm -f "$ST/delay.ctr" "$ST/delay.done"   # late pagestop: file-counter in A() emits it on the ~3rd following adb call (waitev polls must catch it)
        else emit TIWARI "pagestop success=true priv=true"; fi;;
      *SHORTCUT_NEW_TAB*) PRIVATE=0; ADDR="";;
      *TEST_CLIP_CHECK*) [ "${NOCLIP:-}" = 1 ] || emit TIWARI_EVIDENCE "clipboard_readback match=true chars=16";;
      *"am start -n $PKG/$ACT") [ -z "$PIDCUR" ] && { if [ "${SAMEPID:-}" = 1 ]; then PIDCUR=$OLDPID; else PIDCUR=$((2000+RANDOM)); fi; [ "${RESTORE_PRIVATE:-}" = 1 ] && PRIVATE=1; RESTARTED=1; [ "${PR_LOSE:-}" = 1 ] && echo '{"u":"http://old.example/","t":"pre","ts":1}' > "$ST/files/local_history.json"; };;   # prlost: the restart LOSES the visit, baseline preserved
      *"am start"*);;
      esac; return 0;;
    run-as) [ "${RUNAS_FAIL:-}" = 1 ] && return 1
      local cmd; if [ "${3:-}" = "sh" ] && [ "${4:-}" = "-c" ]; then cmd="${5:-}"; else cmd="${*:3}"; fi
      cmd="${cmd//files\//$ST/files/}"; cmd="${cmd//shared_prefs\//$ST/shared_prefs/}"
      if [ -n "${RB2MODE:-}" ] && [ -f "$ST/f7rb.armed" ]; then case "$cmd" in *shared_prefs/tiwari.xml*)
        local rbct; rbct=$(( $(cat $ST/rbct 2>/dev/null || echo 0) + 1 )); echo $rbct > $ST/rbct
        if [ "$rbct" -eq 2 ]; then case "$RB2MODE" in   # second armed readback: the state a later sample would see
            loss) RLURLS=(); BMURLS=(); emit_prefs;;
            dup) RLURLS=("http://10.0.2.2:8000/privmark.html?f=rlt-fixture"); BMURLS=("http://10.0.2.2:8000/privmark.html?f=rlt-fixture"); emit_prefs;;
            fit) RLURLS=(); BMURLS=("http://10.0.2.2:8000/privmark.html?f=rlt-fixture"); emit_prefs;;
          esac; fi;;
      esac; fi
      eval "$cmd" </dev/null; return 0;;
  esac; return 0; }
# scenario flags
case "$SC" in happy) : ;; relworld) DIAG=0;; relnoid) DIAG=0; RELNOID=1;; nowrite) NOWRITE=1;; norefuse) NOREFUSE=1;; samepid) SAMEPID=1;;
  cleanbad) STAGELIST="F,FM"; CLEANBAD=1; LISTMODE=1;; runasfail) STAGELIST="F,FM"; RUNAS_FAIL=1; LISTMODE=1;; f5noact) STAGELIST="F,FM"; F5NOACT=1; LISTMODE=1;; f6noentry) STAGELIST="F,FM"; TYPENOWHERE=1; LISTMODE=1;; f5noread) STAGELIST="F,FM"; F5NOREAD=1; LISTMODE=1;;
  tsnoop) STAGELIST="F,FM"; TS_NOOP=1; LISTMODE=1;; tsoffscreen) STAGELIST="F,FM"; TS_OFFSCREEN=1; LISTMODE=1;; tsstuck) STAGELIST="F,FM"; TS_STUCK=1; LISTMODE=1;;
  restoreprivate) STAGELIST="F,FM"; RESTORE_PRIVATE=1; LISTMODE=1;;
  sfbelow) STAGELIST="F,FM"; LISTMODE=1; FILLER=3;;        # target below the fold: real scrolling must expose it
  sfexhaust) STAGELIST="F,FM"; LISTMODE=1; FILLER=3;;      # post-delete absence: evolution THEN stability = genuine exhaustion
  sfdumpfail) STAGELIST="F,FM"; LISTMODE=1; DUMPFAIL=1;;   # dump rc=2 mid-scan
  sfidlose) STAGELIST="F,FM"; LISTMODE=1; FILLER=2; LOSEID=1;;   # identity chrome vanishes after a swipe: stop, rc=3
  sfbound) STAGELIST="F,FM"; LISTMODE=1; FILLER=2; NEVERSTABLE=1;;   # never-stable feed: swipe bound WITHOUT exhaustion, rc=3
  sfdestructive) STAGELIST="F,FM"; LISTMODE=1; FILLER=3; LOSEID=1;;   # identity lost after scroll: destructive Move/Delete taps must not run
  sfuntop) STAGELIST="F,FM"; LISTMODE=1; FILLER=4; UNTOP=1;;
  sf5unstable) STAGELIST="F,FM"; LISTMODE=1; NEVERSTABLE=1;;   # reading view never stabilizes: swipe budget without stability = unqualified, NOT absence
  sf5absent) STAGELIST="F,FM"; LISTMODE=1; NODELETE=1;;        # reading view genuinely lacks Delete: stability reached = exhaustion-verified absence   # top region never stabilizes: finding stays valid, post-delete absence must be inconclusive
  stalepriv) STALEPRIV=1;; delayedpriv) DELAYEDPRIV=1;;
  replay*) REPLAY=1; : > "$ST/sched"; : > "$ST/calls"
    REAL_PS1='11-05 17:59:36.945  2554  2554 I TIWARI  : pagestop success=true priv=true'   # verbatim archived run-50 line (GH 42078268683, pid 2554)
    REAL_PS2='11-05 17:59:37.438  2554  2554 I TIWARI  : pagestop success=true priv=true'   # verbatim archived run-50 line
    [ "$SC" = replaystale ] && { echo "$REAL_PS1" >> $EVF; echo "$REAL_PS2" >> $EVF; };;   # old lines from EARLIER activity, present before the intent
  f4nogen) STAGELIST="F,FM"; FMSUB=F4; PGNOGEN=1;;        # generate control missing: controls-not-found FAIL branch
  f4nocopy) STAGELIST="F,FM"; FMSUB=F4; PGNOCOPY=1;;       # Copy control missing: controls-not-found FAIL branch
  f4noclip) STAGELIST="F,FM"; FMSUB=F4; NOCLIP=1;;         # Copy tapped but no matching clipboard readback: FAIL branch
  f7move) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1;;
  f7wrongcls) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=wrongcls;;
  f7nocls) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=nocls;;
  f7malcls) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=malcls;;
  f7idxcls) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=idxcls;;
  f7still) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=nomove;;
  f7loss) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=loss;;
  f7dup) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=dup;;
  f7loss2) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; RB2MODE=loss;;
  f7dup2) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; RB2MODE=dup;;
  f7late) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=latemove; RB2MODE=fit;;
  f7badxml) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=badxml;;
  f7nofile) STAGELIST="F,FM"; FMSUB=F7; LISTMODE=1; F7MODE=nofile;;
  webnomark) WEBNOMARK=1;; oldstyle) OLDSTYLE=1;;
  prscroll) PR_MODE=chrome1;; prgap) PR_MODE=chrome;; prlost) PR_LOSE=1;;   # run-51 post-restart readback models
  *) echo "unknown scenario $SC"; exit 2;; esac
# baseline: one pre-existing history entry + empty prefs
echo '{"u":"http://old.example/","t":"pre","ts":1}' > "$ST/files/local_history.json"; emit_prefs
[ "${STALEPRIV:-}" = 1 ] && emit TIWARI "pagestop success=true priv=true"   # stale line from "earlier activity": the harness baseline must absorb it, never count it as THIS intent's proof
if [ "${OLDSTYLE:-}" = 1 ]; then
  OUT=$(A shell run-as $PKG sh -c "cat files/local_history.json" 2>/dev/null)
  echo "oldstyle: multi-arg readback returned ${#OUT} bytes (0 reproduces the space-join bug: device ran 'sh -c cat' = cat with no args)"
  OUT2=$(A shell "run-as $PKG sh -c 'cat files/local_history.json'" 2>/dev/null)
  echo "oldstyle: single-arg form returned ${#OUT2} bytes (nonzero = frun quoting preserves the remote payload)"
  exit 0
fi
# extract and run the REAL stage F block AND the REAL top-level scroll helpers (v461: rc127 is no longer
# a tolerated qualification - the fixtures must run the actual scrolfind/taexpose code against evolving views)
sed -n '/^# v446 stage F/,/^fi$/p' tools/emu-secure.sh > "$ST/stageF.sh"
grep -q 'v446 stage F' "$ST/stageF.sh" || { echo 'F block extraction FAILED'; exit 2; }
sed -n '/^# v459: bounded scroll readbacks/,/^# end-of-scroll-helpers$/p' tools/emu-secure.sh > "$ST/helpers.sh"
grep -q '^scrolfind()' "$ST/helpers.sh" && grep -q '^taexpose()' "$ST/helpers.sh" && grep -q '^sctopseek()' "$ST/helpers.sh" && grep -q '^taground()' "$ST/helpers.sh" && grep -q '^editorwait()' "$ST/helpers.sh" && grep -q '^geom()' "$ST/helpers.sh" && grep -q '^swp()' "$ST/helpers.sh" && [ "$(grep -cE '^[a-z0-9_]+\(\)' "$ST/helpers.sh")" = 7 ] || { echo 'scroll-helper extraction FAILED'; exit 2; }   # exactly the 3 helpers, no overrun
# stub grounding: the synthetic windowed dumps have no WebView subtree, so act-mode grounding can never resolve
# here; presence (substring, '=' stripped) is the stub's visibility model. Real-CUR fixture regressions pin the
# REAL act-mode semantics in ui-map.sh and tapact-glue.sh. Must be defined BEFORE the F block is sourced: the
# extracted block executes at source time and the real taexpose/editorwait call taground.
source "$ST/helpers.sh"
taground(){ local n="$1"; case "$n" in =*) n="${n#=}"; grep -oE '(text|content-desc)="[^"]*"' out/ui.xml | cut -d'"' -f2 | grep -qxF -- "$n";; *) grep -qiF -- "$n" out/ui.xml;; esac; }   # v490: EXACT-AWARE - '=' means exact text/cd equality, mirroring ui.py exact-mode hit detection (the CUR4 false-fail class: partial '=' labels can never match real confirm titles). AFTER helpers.sh (whose real taground would clobber this), BEFORE stageF.sh (the F block executes at source time)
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

if [ "${REPLAY:-}" = 1 ]; then
  echo "replay-selfcheck: priv=true pagestops: evp=$(evp "pagestop success=true priv=true") ev=$(ev "pagestop success=true priv=true") raw_evf_lines=$(wc -l < $EVF)"
fi
echo "stub-state: swct=$(cat $ST/swct 2>/dev/null || echo 0) rlrows=${#RLURLS[@]} bmrows=${#BMURLS[@]} notetxt=${NOTETXT:+set}"
echo "=== $SC verdicts ==="; cat $R
if [ "$SC" = relworld ]; then RW=0
  grep -q '^FAIL:' $R && { echo "RELWORLD-VIOLATION: an evidence-silent world produced a FAIL (false-FAIL class)"; grep '^FAIL:' $R; RW=1; }
  grep -q '^NOTRUN: check 12 (F refusal)' $R || { echo "RELWORLD-VIOLATION: F refusal did not degrade to NOTRUN"; RW=1; }
  grep -q '^PASS: check 12 (F3 nonpersistence)' $R || { echo "RELWORLD-VIOLATION: F3 nonpersistence must PASS on release via positive rendered-identity readiness (v498)"; RW=1; }
  grep -q '^PASS: check 12 (F refusal)' $R && { echo "RELWORLD-VIOLATION: evidence-dependent refusal PASSed without evidence (false-PASS class)"; RW=1; }

  grep -q '^PASS: check 12 (F3 control)' $R || { echo "RELWORLD-VIOLATION: UI-derived F3 control must STILL PASS on release (over-degradation)"; RW=1; }
  grep -q '^PASS: check 12 (F3 readback)' $R || { echo "RELWORLD-VIOLATION: F3 readback must STILL PASS via histui_rel on release (over-degradation)"; RW=1; }
  echo "RELWORLD-SUMMARY: violations=$RW"; [ $RW -eq 0 ] || exit 4
fi
if [ "$SC" = relnoid ]; then RW=0
  grep -q '^FAIL:' $R && { echo "RELNOID-VIOLATION: an evidence-silent no-identity world produced a FAIL"; RW=1; }
  grep -q '^NOTRUN: check 12 (F3 nonpersistence)' $R || { echo "RELNOID-VIOLATION: no rendered identity must keep F3 nonpersistence NOTRUN (never a verdict from absence)"; RW=1; }
  grep -q '^PASS: check 12 (F3 nonpersistence)' $R && { echo "RELNOID-VIOLATION: nonpersistence PASSed without rendered identity (false-PASS class)"; RW=1; }
  echo "RELNOID-SUMMARY: violations=$RW"; [ $RW -eq 0 ] || exit 4
fi
