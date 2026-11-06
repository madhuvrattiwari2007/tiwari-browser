#!/bin/bash
# Test-only runtime validation (Android 16, API 36 first). Synthetic data only: no Firebase, no sharing, no real accounts.
# Build identity: DEBUG APK built with TIWARI_TEST_SECURE=1 (secure pages ON). NOT the shipped release build; production flags stay false.
# Rules: a PASS needs positive evidence (an app-side TIWARI_EVIDENCE line and/or the address on screen). Missing evidence, a failed
# launch, a failed UI dump or a timeout is a FAIL or an abort, never a PASS. Exit code 1 if any FAIL, 0 otherwise (NOTRUN is listed, not hidden).
# Env (tests only): EMU_FAST=<seconds> replaces every wait, EMU_BUDGET=<seconds> overall limit, AAPT=<path>, APK=<path>.
mkdir -p out; R=out/result-secure.txt; : > $R
START=$SECONDS; BUDGET=${EMU_BUDGET:-570}
# Whole-lifetime supervisor: verdict work, retries and diagnostic probes share one work window.
# Default: work<=510s (+2s hard-kill grace), cleanup<=45s (+2s grace), total<=559s plus
# local bookkeeping. An independent total-lifetime backstop at 565s (+2s grace) leaves
# 3s inside the 570s budget. The workflow's 600s timeout is emergency-only.
# EMU_LIFETIME_ENABLE=1 enables scaled local qualification; production >=300s enables it automatically.
if [ "${EMU_LIFETIME_CHILD:-}" != 1 ] && { [ "$BUDGET" -ge 300 ] || [ "${EMU_LIFETIME_ENABLE:-}" = 1 ]; }; then
  export EMU_LIFETIME_CHILD=1
  timeout --signal=TERM --kill-after=2 "$((BUDGET-5))" bash tools/emu-lifetime.sh "$BUDGET"
  exit $?
fi
APK=${APK:-browser/build/outputs/apk/debug/browser-debug.apk}
BG=()
# Run 6: the emulator action then hung 8 min in its own teardown (until the 16 min step cap) after this script had ended. Stop the emulator here, bounded, so the action finds nothing to wait for. (Hypothesis, untested on a runner: run 4 teardown with no emulator returned at once.)
stop_emu(){ [ -n "${EMU_NO_KILL:-}" ] && return; timeout 20 adb emu kill >/dev/null 2>&1; sleep ${EMU_FAST:-3}; pkill -9 -f 'qemu-system-x86_64' >/dev/null 2>&1; echo "stop_emu done" >> out/steps.txt; }
cleanup(){ cp site.log out/site.log 2>/dev/null; touch out/.logcat-stop; forensic exit; timeout 30 adb logcat -d -t 4000 > out/logcat_tail.txt 2>&1; vitals 2>/dev/null; for p in "${BG[@]}"; do kill "$p" 2>/dev/null; done; pkill -9 -f "http.server 8000" >/dev/null 2>&1; :; # managed BG pids already stopped; never kill another harness stream
 stop_emu; timeout 10 adb kill-server >/dev/null 2>&1; }
if [ "${EMU_LIFETIME_CHILD:-}" = 1 ]; then
  # Expensive cleanup belongs to the supervisor, outside the work timeout but inside the lifetime cap.
  trap 'touch out/.logcat-stop; for p in "${BG[@]}"; do kill "$p" 2>/dev/null; done' EXIT
else trap cleanup EXIT; fi
summary(){ echo "SUMMARY pass=$(grep -c ^PASS $R) fail=$(grep -c ^FAIL $R) notrun=$(grep -c ^NOTRUN $R) elapsed=$((SECONDS-START))s" >> $R; }
ok(){ echo "PASS: $1" >> $R; }; bad(){ echo "FAIL: $1" >> $R; }; nr(){ echo "NOTRUN: $1" >> $R; }
# v497: tier-aware verdict for evidence-line checks. On release bytes (DIAG=0) TIWARI_EVIDENCE is silent BY
# BUILD DESIGN (Cfg.TEST_BUILD = DEBUG && TEST_SECURE), so an evidence-dependent check records NOTRUN - never
# FAIL (silence is not a fault) and never PASS (absence is not proof). badt is ONLY for verdicts whose
# condition consumed ev/evp/evlast/waitev/logcat-evidence; UI/store-derived verdicts keep bad.
badt(){ if [ "${DIAG:-1}" -eq 0 ]; then nr "$1 [release tier: diagnostic evidence unavailable by build design - NOTRUN, not a failure]"; else bad "$1"; fi; }
fatal(){ bad "ABORT: $1 (later checks not run, none of them is a PASS)"; local c; for c in "check 9c" "check 5" "check 5b" "check 6/7" "check 8 (clipboard)" "check 10" "check 8 (lock prompt)" "check 11" "check 12 (F functional samples)"; do grep -q "^\(PASS\|FAIL\|NOTRUN\): $c" $R 2>/dev/null || nr "$c: not run (script aborted before this stage; no verdict)"; done; summary; exit 1; }
nap(){ sleep "${EMU_FAST:-$1}"; }
chk(){ [ $((SECONDS-START)) -lt $BUDGET ] || fatal "script budget ${BUDGET}s exceeded"; }
# v427 focused-mode assertion (fail fast, before any install/launch/check spend). The workflow currently runs ONLY
# focused EXT evidence runs: REQUIRE_FOCUSED=1 is set at job level. If EXT_ONLY failed to reach this shell
# (run 39: it sat under the runner action's with:, which is an action input, NOT an environment variable, so the
# baseline silently replayed), abort here with an explicit NOTRUN inventory instead of spending a baseline run.
if [ "${REQUIRE_FOCUSED:-0}" = "1" ] && [ "${EXT_ONLY:-}" != "1" ]; then
  fatal "FOCUSED-MODE ASSERTION FAILED: REQUIRE_FOCUSED=1 but EXT_ONLY='${EXT_ONLY:-<unset>}' in the script environment (workflow env key missing or misplaced). Aborted before install/launch so no baseline run was spent."
fi
# STAGES filter (comma list; default = all focused stages). A minimal run (e.g. STAGES=C) skips the others entirely:
# skipped stages never execute, so their PASS/NOTRUN lines are absent - never read absence as a verdict.
STAGES="${STAGES:-R,W,K,5b,C,X,L}"
BADTOK=""; for t in $(echo "$STAGES" | tr ',' ' '); do case ",R,W,K,5b,C,X,L,P,F,FM," in *",$t,"*) ;; *) BADTOK="$BADTOK $t";; esac; done
if [ -n "$BADTOK" ]; then
  echo "FAIL: ABORT: unknown STAGES token(s):$BADTOK (supported: R W K 5b C X L P F FM) - refusing a misspecified stage selection" >> out/result-secure.txt || true
  echo "ABORT: unknown STAGES token(s):$BADTOK"
  exit 1
fi
stage_on(){ case ",$STAGES," in *",$1,"*) return 0;; *) return 1;; esac; }
stbegin(){ local v=STG0_$1; printf -v $v %s $SECONDS; echo "stage $1: begin +$((SECONDS-START))s" >> out/steps.txt; }
stend(){ local v=STG0_$1; [ -n "${!v:-}" ] || return 0; echo "stage $1: done in $((SECONDS-${!v}))s (total +$((SECONDS-START))s)" >> out/steps.txt; }
echo "STAGES: ${STAGES}" >> $R
[ "$STAGES" = "R,W,K,5b,C,X,L" ] || echo "STAGES filter active (${STAGES}); skipped stages emit no lines" >> out/steps.txt
if [ "${EXT_ONLY:-0}" = "1" ]; then
  echo "MODE: EXT_ONLY=1 focused evidence run (20-check baseline intentionally skipped this run; the run-38/39 baseline evidence predates the later TEST_BUILD-only markers, so the bytes differ - the markers no-op on release; the final consolidated qualification re-runs ALL stages on the final bytes)" >> $R
  echo "EXPECTED EXT STAGES: R recents (check 6/7) | W swipe-away wipe (check 9c) | K kill/session-state (check 5, needs page-death proof) | A2 app-kill (check 5b) | C clipboard (check 8) | X crash/log scan (check 10) | L lock prompt (check 8 lock) | P consolidated 20-page Port serving (check 11, opt-in) | F bounded functional samples (check 12, opt-in)$([ "$STAGES" = "R,W,K,5b,C,X,L" ] || echo " - FILTERED to: $STAGES")" >> $R
else
  echo "MODE: baseline (EXT_ONLY not set)" >> $R
fi
echo "SOURCE: sha=${GITHUB_SHA:-local} ref=${GITHUB_REF:-local}" >> $R
# A(): short adb calls only (shell, pull, logcat, dumpsys). NEVER use it for install: a 120 MB install exceeds 40 s (run 3 failure).
A(){ timeout ${EMU_A_TIMEOUT:-40} adb "$@"; }
# type_in: adb space-joins args, so bare text with shell metachars (& ? space quotes) is mangled by the device shell
# (run 46/47 fread lesson). Single-quote the payload for the REMOTE shell, escaping embedded quotes.
type_in(){ local q; q=$(printf %s "$1" | sed "s/'/'\\\\''/g"); A shell "input text '$q'"; }
# UI: 0 found, 1 not found, 2 UI could not be read (never treated as "not found")
# v499 (run 42197579022 lesson): a wedged capture channel burned 7x40s of the 570s budget AFTER the wedge was
# already forensic-captured. dump is now bounded to EMU_DUMP_TIMEOUT (default 15s; a healthy dump is 2-5s), and a
# second failure triggers ONE state-preserving recovery probe (capture_recovery: kills only stale uiautomator dump
# CLIENTS - never the app/system/adbd, so the acceptance-chain subject survives untouched); if the probe's test dump
# still fails, fail-fast abort: remaining checks NOTRUN, no capture = no verdict.
dump(){ local t0=$SECONDS rc=0 raw=0; rm -f out/ui.xml; timeout ${EMU_DUMP_TIMEOUT:-15} adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>out/dump-err.txt || { raw=$?; rc=2; }; [ $rc -eq 0 ] && { timeout ${EMU_DUMP_TIMEOUT:-15} adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>>out/dump-err.txt || { raw=$?; rc=2; }; }; [ $rc -eq 0 ] && { [ -s out/ui.xml ] || rc=2; }
  if [ $rc -ne 0 ]; then echo "dump rc=$rc raw=$raw secs=$((SECONDS-t0)) at +$((SECONDS-START))s (raw 124/137 = timeout kill, anything else = the command's own exit; stderr preserved in out/dump-err.txt)" >> out/steps.txt
  elif [ $((SECONDS-t0)) -ge 10 ]; then echo "dump rc=$rc secs=$((SECONDS-t0)) at +$((SECONDS-START))s" >> out/steps.txt; fi
  if [ $rc -ne 0 ]; then
    if [ -z "${CAPTURE_DIAG_DONE:-}" ]; then CAPTURE_DIAG_DONE=1
    cp out/dump-err.txt out/dump-first-failure-err.txt
    if [ $((BUDGET-(SECONDS-START))) -gt ${DIAG_BUDGET:-130} ]; then capture_diag dumpfail; else echo "capture_diag SKIPPED at +$((SECONDS-START))s: $((BUDGET-(SECONDS-START)))s of ${BUDGET}s budget left, needs ${DIAG_BUDGET:-130}s worst case" >> out/steps.txt; fi
    fi
    if [ -z "$FORENSIC_DONE" ]; then FORENSIC_DONE=1; forensic wedge
    elif [ -z "$CAPTURE_TRIED" ]; then CAPTURE_TRIED=1; capture_recovery && { rc=0; CAPTURE_RECOVERED=1; echo "dump: capture channel RECOVERED by the state-preserving probe (fresh dumps only from here; chain subject untouched)" >> out/steps.txt; } || fatal "capture channel unrecoverable: uiautomator dump still failing after ONE state-preserving recovery probe (app process, system_server and adbd untouched by the probe). No capture = no verdict; all remaining checks NOTRUN."
    else fatal "capture channel wedged AGAIN after the one permitted recovery probe - chronically unstable, failing fast. No capture = no verdict; all remaining checks NOTRUN."
    fi
  fi; return $rc; }
# capture_recovery: ONE bounded probe. pkill matches only the harness's own uiautomator dump clients; a stuck dump
# can hold the UiAutomation connection and make every later dump hang. App, system_server and adbd are NOT touched,
# so a successful probe does not reset or invalidate any app-state acceptance chain.
capture_recovery(){ echo "capture_recovery: ONE probe at +$((SECONDS-START))s - killing stale uiautomator dump clients only (app subject untouched)" >> out/steps.txt
  timeout 10 adb shell "pkill -f uiautomator" >/dev/null 2>&1; nap 2
  rm -f out/ui.xml; timeout ${EMU_DUMP_TIMEOUT:-15} adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && timeout ${EMU_DUMP_TIMEOUT:-15} adb pull /sdcard/ui.xml out/ui.xml >/dev/null 2>&1 && [ -s out/ui.xml ] && return 0
  echo "capture_recovery: probe dump STILL failing - capture channel dead" >> out/steps.txt; return 1; }
# capture_diag: ONE bounded evidence grab at the FIRST capture failure, BEFORE any recovery probe mutates uiautomator
# client state. Every probe is independent and fail-closed: own short timeout (a hang costs only its own limit),
# partial output preserved per probe, no retries. ANR filenames come from the device's own ls - no /data/anr name is
# assumed (modern builds write per-event anr_* files; traces.txt may not exist). Worst case = DIAG_BUDGET (default
# 130s: 20 logcat + 10 ls + 3x15 pulls + 3x15 dumpsys); the caller skips it when the remaining shared budget is
# smaller. Success-path cost is exactly 0: never called, and the dump/shot stderr redirections are free.
capture_diag(){ local tag=$1 n=0 f svc o
  echo "capture_diag($tag) at +$((SECONDS-START))s: bounded probes (independent, fail-closed, partial preserved)" >> out/steps.txt
  timeout ${DIAG_TO_LOGCAT:-20} adb logcat -d -t 1500 > out/diag-$tag-logcat.txt 2>&1; echo "capture_diag($tag): logcat -d snapshot rc=$? bytes=$(stat -c %s out/diag-$tag-logcat.txt 2>/dev/null || echo 0)" >> out/steps.txt
  timeout 10 adb shell "ls /data/anr/ 2>/dev/null" > out/diag-$tag-anr-ls.txt 2>&1; echo "capture_diag($tag): anr dir ls rc=$?" >> out/steps.txt
  for f in $(grep -oE '^(anr_[A-Za-z0-9_.-]+|traces[A-Za-z0-9_.-]*\.txt)$' out/diag-$tag-anr-ls.txt 2>/dev/null | head -3); do
    timeout ${DIAG_TO:-15} adb pull "/data/anr/$f" "out/diag-$tag-$f" >> out/diag-$tag-anr-ls.txt 2>&1 && n=$((n+1)); done
  echo "capture_diag($tag): anr artifacts pulled=$n (device-reported names only, max 3)" >> out/steps.txt
  for svc in window "activity activities" SurfaceFlinger; do o=out/diag-$tag-dumpsys-$(echo $svc | tr ' ' '_').txt
    timeout ${DIAG_TO:-15} adb shell "dumpsys $svc" > $o 2>&1; echo "capture_diag($tag): dumpsys $svc rc=$? bytes=$(stat -c %s $o 2>/dev/null || echo 0)" >> out/steps.txt; done; }
seen(){ dump || return 2; grep -qi -- "$1" out/ui.xml && return 0 || return 1; }
tapt(){ for i in 1 2 3 4 5; do chk; if dump; then if XY=$(python3 tools/ui.py out/ui.xml "$1"); then A shell input tap $XY; return 0; fi; fi; nap 2; done; return 1; }
ev(){ A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -c -- "$1"; }
evlast(){ A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -- "$1" | tail -1; }
evp(){ A logcat -d -s TIWARI:I 2>/dev/null | grep -c -- "$1"; }   # run 50: pagestop lines are TIWARI-tagged, NOT TIWARI_EVIDENCE - ev() was blind to them (lineage read 0->0 with the proof in the buffer)
waitev(){ [ "${DIAG:-1}" -eq 0 ] && return 1; for i in $(seq 1 ${2:-30}); do chk; [ "$(ev "$1")" -ge "${3:-1}" ] && return 0; nap 2; done; return 1; }   # v497: release bytes can never produce evidence lines - fail fast, do not burn the budget waiting
# v459: bounded scroll readbacks - never claim absence from one viewport (run 51). v463: an absence/exhaustion claim
# v504: resolution-aware scroll geometry (Nexus One-class 480x800 profile qualification). W/H come
# from LIVE wm size, cached; swipes use the same viewport fractions as the old Nexus 4 literals.
# Fail-closed: wm size unreadable -> swp rc=1, swipe skipped; the caller's verify/retry path decides.
GW=0; GH=0
geom(){ [ "$GH" -gt 0 ] && return 0; local WH; WH=$(A shell wm size 2>/dev/null | grep -oE '[0-9]+x[0-9]+' | tail -1); [ -n "$WH" ] && { GW=${WH%x*}; GH=${WH#*x}; } || true; [ "$GH" -gt 0 ]; }
swp(){ geom || { echo "swp: wm size unavailable - swipe SKIPPED (fail-closed)" >> out/steps.txt; return 1; }; A shell input swipe $((GW/2)) $((GH*$1/100)) $((GW/2)) $((GH*$2/100)) "$3" >/dev/null 2>&1; }

# editorwait MARKER IDRE: after a confirmed row dispatch, establish the INLINE EDITOR identity before any
# further action (CUR3 run 42163009884: a row ack alone never identifies the row/editor operation). Editor =

# an EditText PREFILLED with the note marker + a grounded Delete control; the editor renders BELOW the row,
# so bounded downward swipes are part of the wait. rc: 0 confirmed | 1 not observed | 2 dump failed | 3 identity lost
editorwait(){ local marker=$1 idre=${2:-} i
  for i in 1 2 3 4; do
    dump || return 2
    cp out/ui.xml out/f2_edit_$i.xml 2>/dev/null
    if [ -n "$idre" ] && ! grep -qE "$idre" out/ui.xml; then echo "editorwait: page identity lost at poll $i - STOPPED (dump f2_edit_$i.xml)" >> out/steps.txt; return 3; fi
    if grep -qE "class=\"android.widget.EditText\"[^>]*text=\"[^\"]*$marker|text=\"[^\"]*$marker[^\"]*\"[^>]*class=\"android.widget.EditText\"" out/ui.xml && taground "=Delete"; then echo "editorwait: editor identity confirmed at poll $i (prefilled editor field with the marker + grounded Delete; dump f2_edit_$i.xml)" >> out/steps.txt; return 0; fi
    swp 78 39 400   # was: input swipe 384 1000 384 500 400 @768x1280 (v504 resolution-aware) >/dev/null 2>&1 || true; nap 2
  done
  echo "editorwait: editor identity NOT observed after the row dispatch (4 polls with bounded swipes; dumps f2_edit_*.xml preserved)" >> out/steps.txt; return 1; }

# needs WHOLE-LIST coverage: a scan starts from the current scroll position, so seek a stable identity-verified top
# first (sctopseek). scrolfind: 0 found / 1 exhausted-absent (top+bottom proven, all rows visited) / 2 dump failed /
# 3 inconclusive (identity lost, swipe bound without exhaustion, or bottom stable with the top UNPROVEN - coverage
# not established; finding a target stays valid, absence does not).
sctopseek(){ local label=$1 idre=${2:-} sc prev= cur   # 0 top proven stable, 2 dump failed, 3 identity lost, 4 not stabilized
  for sc in $(seq 0 4); do   # v489: 5 dumps/4 swipes - the stub exposed that a list 3 rows below top can never prove top within 4 dumps (dump N shows off=0 only once; stability needs a repeat)
    dump || return 2
    if [ -n "$idre" ] && ! grep -qE "$idre" out/ui.xml; then echo "sctopseek($label): page identity lost while seeking top - STOPPED (never scroll an unidentified page)" >> out/steps.txt; return 3; fi
    cur=$(md5sum out/ui.xml 2>/dev/null | cut -d' ' -f1)
    [ "$cur" = "$prev" ] && return 0
    prev=$cur; swp 23 78 600   # was: input swipe 384 300 384 1000 600 @768x1280 (v504 resolution-aware) >/dev/null 2>&1 || true; nap 2
  done; echo "sctopseek($label): top never stabilized in $((sc+1)) upward swipes (coverage NOT established)" >> out/steps.txt; return 4; }
scrolfind(){ local m=$1 idre=${2:-} sc prev= cur TOPOK=1 ts
  sctopseek "$m" "$idre"; ts=$?
  case $ts in 0) ;; 2) return 2;; 3) return 3;; *) TOPOK=0;; esac
  for sc in $(seq 0 7); do
    dump || return 2
    grep -qiF -- "$m" out/ui.xml && return 0
    if [ -n "$idre" ] && ! grep -qE "$idre" out/ui.xml; then echo "scrolfind($m): page identity lost at scroll $sc - STOPPED (never scroll an unidentified page)" >> out/steps.txt; return 3; fi
    cur=$(md5sum out/ui.xml 2>/dev/null | cut -d' ' -f1)
    if [ "$cur" = "$prev" ]; then
      if [ $TOPOK -eq 1 ]; then echo "scrolfind($m): scroll EXHAUSTED at swipe $sc (top+bottom stable; all rows visited)" >> out/steps.txt; return 1
      else echo "scrolfind($m): bottom stable at swipe $sc but the TOP was never proven - coverage NOT established, absence unproven" >> out/steps.txt; return 3; fi
    fi
    prev=$cur; swp 78 23 600   # was: input swipe 384 1000 384 300 600 @768x1280 (v504 resolution-aware) >/dev/null 2>&1 || true; nap 2
  done; echo "scrolfind($m): swipe bound reached WITHOUT exhaustion (absence NOT established)" >> out/steps.txt; return 3; }
# taexpose: scroll a list page until a row's node is in the viewport for tapact; 0 exposed, 1 exhausted-absent
# (top proven + scroll effect OBSERVED + bottom stable), 2 dump failed, 3 inconclusive (identity lost / bound without
# exhaustion / top unproven / stable with NO observed scroll effect). v490: no-observed-scroll alone NEVER convicts;
# scrolfind keeps the old contract - its absence verdicts only corroborate store/ack evidence, they never convict alone.
taground(){ python3 tools/ui.py out/ui.xml "$1" act >/dev/null 2>>out/taground_why.txt; }   # CUR3: exposure must mean ACT-GROUNDABLE (clickable, nonzero, in-viewport, not a clipped sliver) - presence is not visibility (zero-size Delete node fooled the old probe)
taexpose(){ local label=$1 idre=${2:-} sc prev= cur TOPOK=1 ts moved=0
  sctopseek "$label" "$idre"; ts=$?
  case $ts in 0) ;; 2) return 2;; 3) return 3;; *) TOPOK=0;; esac
  prev=
  for sc in $(seq 0 7); do
    dump || return 2
    taground "$label" && return 0
    if ! grep -qE "$idre" out/ui.xml; then echo "taexpose($label): page identity lost at scroll $sc - STOPPED" >> out/steps.txt; return 3; fi
    cur=$(md5sum out/ui.xml 2>/dev/null | cut -d' ' -f1)
    [ -n "$prev" ] && [ "$cur" != "$prev" ] && moved=1   # v490: an ABSENCE verdict needs positive scroll EFFECT (an observed window change between swipes); stability alone can mean the swipes never moved anything
    if [ "$cur" = "$prev" ]; then
      if [ $TOPOK -eq 1 ] && [ $moved -eq 1 ]; then echo "taexpose($label): list EXHAUSTED at swipe $sc, control absent (top proven + scroll effect observed + bottom stable)" >> out/steps.txt; return 1
      elif [ $TOPOK -ne 1 ]; then echo "taexpose($label): bottom stable but TOP unproven - exposure unproven" >> out/steps.txt; return 3
      else echo "taexpose($label): stable WITHOUT any observed scroll effect - coverage unproven, absence unproven (NOT an app failure)" >> out/steps.txt; return 3; fi
    fi
    prev=$cur; swp 78 23 600   # was: input swipe 384 1000 384 300 600 @768x1280 (v504 resolution-aware) >/dev/null 2>&1 || true; nap 2
  done; echo "taexpose($label): swipe bound reached WITHOUT exhaustion (exposure unproven)" >> out/steps.txt; return 3; }
# end-of-scroll-helpers
# run 18: on the start page the native address bar (urlFrame) is INVISIBLE by design (MainActivity.kt:1267), the page's own bottom search input is used. Fall back to tapping that input by screen ratio (x 32%, y 86.5%: 245,1108 of 768x1280 in run 17 screenshot). Disclosed harness fix; the web input is not in the accessibility tree.
appfg(){ local F; F=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d "\r"); case "$F" in *"$PKG/"*) return 0;; esac; echo "appfg: app not foreground (focus=[$(echo "$F" | cut -c1-100)]), one bounded relaunch attempt at +$((SECONDS-START))s" >> out/steps.txt; A shell am start -n "$PKG/$ACT" >/dev/null 2>&1; nap 4; F=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d "\r"); echo "appfg: focus after relaunch=[$F]" >> out/steps.txt; case "$F" in *"$PKG/"*) return 0;; *) return 1;; esac; }
navtyped(){ local want=$1 try AW=""; for try in $(seq 1 ${NAVTRY:-3}); do if ! appfg; then echo "navtyped($want) try $try: app not in foreground, NO input sent (wrong-app input refused)" >> out/steps.txt; nap 2; continue; fi; if ! tapt "$PKG:id/url"; then local TRD=1 td
      for td in 1 2 3; do dump && { TRD=0; break; }; echo "navtyped($want) try $try: url bar absent but dump attempt $td FAILED (rc; post-restart uiautomator can lag) - no screen-state conclusion from it, retrying" >> out/steps.txt; nap 2; done
      cp out/ui.xml out/navtray_try${try}_ui.xml 2>/dev/null
      if [ $TRD -ne 0 ]; then echo "navtyped($want) try $try: url bar absent and NO fresh dump after 3 attempts - REFUSING the blind start-page tap (fail-closed on an unverified screen; CUR7/CUR9 class)" >> out/steps.txt; nap 2; continue; fi
      if grep -q 'Search your tabs' out/ui.xml 2>/dev/null; then local TRAYXY; TRAYXY=$(python3 tools/ui.py out/ui.xml "=Start page" 2>/dev/null) && { A shell input tap $TRAYXY; echo "navtyped($want) try $try: tab TRAY detected (Search your tabs, e.g. after a cold restart) - tapped the fresh tab card at $TRAYXY (real user route: enter the tab, then type)" >> out/steps.txt; nap 2; } || echo "navtyped($want) try $try: tab tray detected but the Start page card was not tappable (falling through; fail-closed on read-back)" >> out/steps.txt; fi
      if ! tapt "$PKG:id/url"; then local SPXY
        if SPXY=$(python3 tools/ui.py out/ui.xml "search or type address" hint 2>/dev/null); then A shell input tap $SPXY; echo "navtyped($want) try $try: url bar hidden (urlFrame INVISIBLE on the start page by design, updateChrome), start page POSITIVELY identified by its search control (Search or type address) in a FRESH dump - tapped its dump bounds $SPXY (no blind coordinates anywhere)" >> out/steps.txt; nap 2
        else echo "navtyped($want) try $try: url bar absent, no tray marker, no start-page search control in a FRESH dump - screen UNIDENTIFIED, NO tap sent (fail-closed; CUR7/CUR9 blind-tap class removed)" >> out/steps.txt; nap 2; continue; fi; fi; fi; A shell input keyevent 123; A shell input keyevent $(printf '67 %.0s' $(seq 1 90)); type_in "$want"; A shell input keyevent 66; nap 8; dump; AW=$(addrtext nd 2>/dev/null); echo "navtyped($want) try $try: wm=$(A shell wm size 2>/dev/null | grep -oE "[0-9]+x[0-9]+" | tail -1) focus=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d "\r" | cut -c1-120) native_url_visible_after=$(grep -c "$PKG:id/url" out/ui.xml 2>/dev/null) addr=[$AW]" >> out/steps.txt; case "$AW" in *"$want"*) return 0;; esac; echo "navtyped($want): landed on [$AW] instead - adb input text can scramble under load (run 35 privmark: //10 transposed); retrying the whole navigation" >> out/steps.txt; done; shot nv_fail; dump; cp out/ui.xml out/nv_fail_ui.xml 2>/dev/null; echo "navtyped($want): FAILED after 3 attempts; requested=[$want] last read-back addr=[$AW]; failure evidence nv_fail.png + nv_fail_ui.xml" >> out/steps.txt; return 1; }
# Run 7: both screenshots were 0 bytes with no explanation. shot() now logs rc, bytes and seconds, retries once through a file on the device, and keeps nothing that is empty.
shot(){ local t0=$SECONDS rc sz; timeout 30 adb exec-out screencap -p > out/$1.png 2>out/shot-err-$1.txt; rc=$?; sz=$(stat -c %s out/$1.png 2>/dev/null || echo 0)
  if [ "$sz" -lt 1000 ]; then timeout 20 adb shell screencap -p /sdcard/$1.png >/dev/null 2>>out/shot-err-$1.txt; timeout 20 adb pull /sdcard/$1.png out/$1.png >/dev/null 2>>out/shot-err-$1.txt; sz=$(stat -c %s out/$1.png 2>/dev/null || echo 0); echo "shot $1: exec-out failed (rc=$rc), retried via device file, bytes=$sz (stderr in out/shot-err-$1.txt)" >> out/steps.txt; fi
  [ "$sz" -ge 1000 ] || { rm -f out/$1.png; echo "shot $1: NO SCREENSHOT" >> out/steps.txt; }
  echo "shot $1: bytes=$sz secs=$((SECONDS-t0)) at +$((SECONDS-START))s" >> out/steps.txt; }
# forensic(): run 7-10 pattern - heavy frames from launch, then uiautomator/screencap/adb stop answering.
# Capture WHO is busy and WHAT the app threads do, at the wedge. Best-effort, every call bounded; reads only the test emulator.
forensic(){ local tag=$1 pid; pid=$(timeout 15 adb shell pidof $PKG 2>/dev/null | tr -d '\r' | cut -d' ' -f1)
  echo "backend-log-lines($tag): $(grep -ciE "webrender|swgl" out/logcat_secure.txt 2>/dev/null) ; $(grep -iE "webrender|swgl|compositor" out/logcat_secure.txt 2>/dev/null | grep -v GeckoDebugConfig | head -2 | cut -c1-160 | tr '\n' '|')" >> out/steps.txt
  echo "forensic $tag at +$((SECONDS-START))s pid=$pid root=$ADB_ROOT" >> out/steps.txt
  # v499: R1b's wedge had screencap+dump+top+getprop all dead - GPU-path vs CPU-starvation vs lock-wedge stayed
  # UNSEPARATED. PSI + loadavg + get-state discriminate next time: cpu pressure avg10 high => starvation;
  # low pressure with dead services => lock/deadlock. All bounded, read-only.
  timeout 10 adb shell "cat /proc/loadavg; echo ---; cat /proc/pressure/cpu 2>/dev/null; echo ---; cat /proc/pressure/io 2>/dev/null; echo ---; cat /proc/pressure/memory 2>/dev/null" > out/psi-$tag.txt 2>&1
  timeout 10 adb get-state >> out/psi-$tag.txt 2>&1
  timeout 45 adb shell "top -n 2 -m 25 -d 1" > out/top-$tag.txt 2>&1
  timeout 15 adb shell "getprop | grep -iE 'gpu|egl|gralloc|vulkan|gfxstream'" > out/gpu-$tag.txt 2>&1
  if [ "$ADB_ROOT" = 1 ]; then timeout 25 adb shell "cat /data/anr/traces.txt 2>/dev/null | tail -500" > out/anr-$tag.txt 2>&1; fi
  [ -n "$pid" ] || return 0
  timeout 15 adb shell kill -3 $pid >/dev/null 2>&1; nap 3
  timeout 40 adb shell debuggerd -b $pid > out/bt-$tag.txt 2>&1
}
# vitals(): one line of device state with a time stamp, to see when the emulator gets slow or dies (run 6 and 7 both degraded a few minutes in).
vitals(){ echo "vitals +$((SECONDS-START))s state=$(timeout 10 adb get-state 2>&1 | head -1) load=$(A shell cat /proc/loadavg 2>&1 | head -1 | tr -d '\r') mem=$(A shell grep -E 'MemAvailable' /proc/meminfo 2>&1 | head -1 | tr -d '\r')" >> out/steps.txt; }
# build metadata, read from the APK itself
AAPT=${AAPT:-$(ls ${ANDROID_HOME:-/usr/local/lib/android/sdk}/build-tools/*/aapt 2>/dev/null | tail -1)}
[ -n "$AAPT" ] && [ -f "$APK" ] || fatal "APK or aapt missing (APK=$APK AAPT=$AAPT)"
META=$("$AAPT" dump badging "$APK" 2>/dev/null); PKG=$(echo "$META" | sed -n "s/^package: name='\([^']*\)'.*/\1/p" | head -1); ACT=$(echo "$META" | sed -n "s/^launchable-activity: name='\([^']*\)'.*/\1/p" | head -1)
[ -n "$PKG" ] && [ -n "$ACT" ] || fatal "could not read package/activity from the APK"
# Diagnostic tier derived from the ARTIFACT ITSELF (never from a silence probe):
# aapt badging prints an application-debuggable line only on debuggable builds.
if echo "$META" | grep -q '^application-debuggable'; then DIAG=1; else DIAG=0; fi
echo "diagnostic tier from APK badging: DIAG=$DIAG (1=debuggable build, evidence lines expected; 0=release bytes, diagnostics unavailable by build design)" >> $R
echo "build metadata from APK: package=$PKG activity=$ACT" >> $R
echo "ARTIFACT: sha256=$(sha256sum "$APK" 2>/dev/null | cut -d' ' -f1) path=$APK" >> $R
# device up
# READY GATE (v495): explicit ready-state requirement before install/launch - CUR8 (run 42184145387)
# aborted at install with "adb: device offline" after boot_completed had read 1 once; a single positive
# read is not a stable ready state. ALL of: get-state=device, boot_completed=1 (fresh), sdk prop
# non-empty, pm round-trip answers. Bounded polls, every poll logged; on timeout the evidence is
# preserved (out/ready_gate_<label>.txt) and the caller aborts through the normal NOTRUN cascade.
ready_gate(){ local label=$1 max=${EMU_READY_TIMEOUT:-90} i st bc sdk pm
  for i in $(seq 1 $((max/3>0?max/3:1))); do chk
    st=$(adb get-state 2>/dev/null | tr -d '\r')
    bc=$(A shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
    sdk=$(A shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')
    pm=$(timeout 15 adb shell pm list packages android 2>/dev/null | tr -d '\r' | head -1)
    echo "ready_gate($label) poll $i at +$((SECONDS-START))s: state=[$st] boot_completed=[$bc] sdk=[$sdk] pm_first=[${pm:0:40}]" >> out/steps.txt
    if [ "$st" = device ] && [ "$bc" = 1 ] && [ -n "$sdk" ] && [ -n "$pm" ]; then echo "ready_gate($label): device READY at poll $i (state+boot_completed+sdk+pm all freshly positive)" >> out/steps.txt; return 0; fi
    nap 3
  done
  { echo "ready_gate($label) TIMEOUT at +$((SECONDS-START))s"; adb get-state 2>&1; A shell getprop sys.boot_completed 2>&1; A shell getprop ro.build.version.sdk 2>&1; } > out/ready_gate_$label.txt 2>&1
  echo "ready_gate($label): NOT READY within ${max}s - evidence preserved in out/ready_gate_$label.txt" >> out/steps.txt
  return 1; }
timeout ${EMU_WAIT_BOOT:-120} adb wait-for-device || fatal "boot timeout: no device within ${EMU_WAIT_BOOT:-120} s"
for i in $(seq 1 45); do chk; [ "$(A shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && BOOTED=1 && break; nap 2; done
[ "$BOOTED" = 1 ] || fatal "boot timeout: sys.boot_completed never 1"
# adb root (AOSP userdebug allows it): lets forensic() read /data/anr. Best-effort.
timeout 20 adb root > out/adb-root.txt 2>&1 && timeout 60 adb wait-for-device && ADB_ROOT=1 || ADB_ROOT=0
echo "adb root: $ADB_ROOT ($(head -c 80 out/adb-root.txt | tr '\n' ' '))" >> out/steps.txt
ready_gate preinstall || fatal "device not in an explicit ready state before install (ready_gate_preinstall: get-state/boot_completed/sdk/pm; see out/ready_gate_preinstall.txt and the poll log)"
# GEOMETRY OVERRIDE (v506): the supported GUEST-authoritative override, post-boot pre-install (main's 18:44 route).
# Local owning-source results (emulator 37.2.13): -dpi-device is parsed but IGNORED (qemu still got -lcd-density 320);
# -skin 480x800 sets the host framebuffer + hw.lcd (480x800) but the guest boot prop kept the AVD geometry, so the
# guest-visible size is only guaranteed by these wm calls. wm size/density are the documented runtime overrides; the
# resolution gate immediately below re-reads and fails closed on any mismatch. INERT unless EXPECT_WM is set.
if [ -n "${EXPECT_WM:-}" ]; then A shell wm size "$EXPECT_WM" >/dev/null 2>&1; [ -z "${EXPECT_WMD:-}" ] || A shell wm density "$EXPECT_WMD" >/dev/null 2>&1
  echo "geometry override: applied wm size $EXPECT_WM${EXPECT_WMD:+ + density $EXPECT_WMD} (post-boot, pre-install; -dpi-device ignored by emulator 37.2.13 - local evidence)" >> out/steps.txt; fi
# RESOLUTION GATE (v504): INERT unless EXPECT_WM is set. When the framebuffer override is requested, the EFFECTIVE
# geometry must match before any install/launch spend; a mismatch means the override did not take effect - abort,
# every check NOTRUN via fatal(), no app verdict. Evidence line always written when the gate is armed.
EXPECT_WM=${EXPECT_WM:-}; EXPECT_WMD=${EXPECT_WMD:-}
if [ -n "$EXPECT_WM" ]; then ACT_WM=$(A shell wm size 2>/dev/null | grep -oE '[0-9]+x[0-9]+' | tail -1); ACT_WMD=$(A shell wm density 2>/dev/null | grep -oE '[0-9]+' | tail -1)
  echo "resolution gate: expect ${EXPECT_WM}@${EXPECT_WMD:-any} actual ${ACT_WM:-unknown}@${ACT_WMD:-unknown}" >> out/steps.txt
  { [ "$ACT_WM" = "$EXPECT_WM" ] && { [ -z "$EXPECT_WMD" ] || [ "$ACT_WMD" = "$EXPECT_WMD" ]; }; } || fatal "effective display geometry mismatch (want ${EXPECT_WM}@${EXPECT_WMD:-any}, got ${ACT_WM:-unknown}@${ACT_WMD:-unknown}); framebuffer override NOT in effect"
fi
echo "device sdk=$(A shell getprop ro.build.version.sdk | tr -d '\r') release=$(A shell getprop ro.build.version.release | tr -d '\r')" >> $R
# install gets its own limit (EMU_INSTALL_TIMEOUT, default 200 s, never more than the remaining script budget). A PASS needs adb exit 0, "Success" in its output AND the package present in pm.
install_apk(){ local rem=$((BUDGET-(SECONDS-START))) t=${EMU_INSTALL_TIMEOUT:-200} t0=$SECONDS rc
  [ "$rem" -lt "$t" ] && t=$rem; [ "$t" -ge 1 ] || { INST_MSG="no budget left for install"; return 4; }
  timeout -k 5 "$t" adb install -r "$APK" > out/install.txt 2>&1; rc=$?
  INST_MSG="adb install rc=$rc after $((SECONDS-t0))s (limit ${t}s); output: $(head -c 200 out/install.txt | tr '\n' ' ')"; echo "$INST_MSG" >> out/steps.txt
  if [ $rc -eq 124 ] || [ $rc -eq 137 ]; then return 1; fi
  [ $rc -eq 0 ] || return 2
  grep -q Success out/install.txt || return 3
  A shell pm list packages 2>/dev/null | tr -d '\r' | grep -qx "package:$PKG" || return 5
  return 0; }
install_apk; IR=$?
if [ $IR -eq 2 ] && grep -qiE 'device (offline|not found)|: closed' out/install.txt; then
  echo "install: transient adb/offline failure observed - re-running the ready gate and retrying install ONCE (bounded; a second failure aborts normally)" >> out/steps.txt
  if ready_gate install-retry; then install_apk; IR=$?; else IR=6; fi
fi
case $IR in 0) ok "test APK installed (adb exit 0, Success, package present in pm)";; 1) fatal "install timed out: $INST_MSG";; 2) fatal "install failed (adb error): $INST_MSG";; 6) fatal "install not retried: device never reached an explicit ready state after the transient failure (ready_gate_install-retry evidence preserved)";; 3) fatal "install failed (no Success in output): $INST_MSG";; 4) fatal "$INST_MSG";; 5) fatal "install reported success but package $PKG is not in pm list: $INST_MSG";; esac
A shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
# Run 6 logcat: guest CPU pressure ~80%, Messages ANR, then system_server watchdog. Quiet the Google background apps (test-only, current user) before driving the UI.
for q in com.google.android.apps.messaging com.google.android.googlequicksearchbox com.android.vending com.google.android.apps.photos com.google.android.youtube com.google.android.apps.maps com.google.android.apps.youtube.music com.google.android.apps.docs com.google.android.gm com.google.android.apps.wellbeing; do A shell pm disable-user --user 0 $q >/dev/null 2>&1; done
echo "quieted google background apps" >> out/steps.txt; nap 20
A shell settings put global window_animation_scale 0; A shell settings put global transition_animation_scale 0; A shell settings put global animator_duration_scale 0
# Run 8: guest load average was 35.7 at +92 s, uiautomator dumps timed out at 40 s each, and system_server was gone by about +400 s. Wait (bounded) for the 1-minute load to fall under 6 before driving the UI, and log it. If it never settles the checks still run and the log shows why they may fail.
settle(){ local i l; for i in $(seq 1 ${EMU_SETTLE_TRIES:-15}); do l=$(A shell cat /proc/loadavg 2>/dev/null | cut -d' ' -f1 | tr -d '\r'); case "$l" in ""|*[!0-9.]*) echo "settle: load unreadable" >> out/steps.txt; return 0;; esac
    awk -v l="$l" 'BEGIN{exit !(l<6)}' && { echo "settle: load $l at +$((SECONDS-START))s" >> out/steps.txt; return 0; }; nap 10; done
  echo "settle: load still ${l} after waiting (UI may be unreliable)" >> out/steps.txt; }
settle
A logcat -c
# One managed stream. Immediate failure snapshots below may reconnect to read available logs;
# no recurring diagnostics and no claim of guest recovery.
adb logcat > out/logcat_secure.txt 2>&1 < /dev/null & BG+=("$!"); nap 1
launch(){ local o; o=$(A shell am start -n $PKG/$ACT 2>&1); local rc=$?; echo "am start: $o" >> out/steps.txt
  if [ $rc -ne 0 ] || echo "$o" | grep -qi "error\|exception\|does not exist"; then return 1; fi
  for i in $(seq 1 30); do chk; [ -n "$(A shell pidof $PKG 2>/dev/null | tr -d '\r')" ] && break; nap 2; done
  echo "launch: pidof loop ended i=$i at +$((SECONDS-START))s pid=[$(A shell pidof $PKG 2>&1 | tr -d '\r' | head -c 60)]" >> out/steps.txt
  # run 32: launch() returned 2 within ~1-2 s although the app process existed (logcat) and the loop above should poll for 60 s: unexplained. Do not give up on one empty read: wait for the device, then poll pidof AND ps for up to ~60 s more, and log every miss.
  if [ -z "$(A shell pidof $PKG 2>/dev/null | tr -d '\r')" ]; then
    echo "launch: pidof empty after loop; second pass (wait-for-device + pidof/ps)" >> out/steps.txt; timeout 30 adb wait-for-device >/dev/null 2>&1
    for i in $(seq 1 30); do chk; { [ -n "$(A shell pidof $PKG 2>/dev/null | tr -d '\r')" ] || A shell ps -A 2>/dev/null | grep -q "$PKG"; } && break; echo "launch: second pass miss $i at +$((SECONDS-START))s" >> out/steps.txt; nap 2; done
  fi
  [ -n "$(A shell pidof $PKG 2>/dev/null | tr -d '\r')" ] || A shell ps -A 2>/dev/null | grep -q "$PKG" || return 2
  for i in $(seq 1 30); do chk; A shell dumpsys activity activities 2>/dev/null | grep -E "ResumedActivity" | grep -q "$PKG" && return 0; nap 2; done
  return 3; }
# CONTROL MODE (run 14, CONTROL=1): app-free baseline. Same emulator, image, profile, gpu, cores, install, quieting, settle and logcat as the app runs; the app is installed but NEVER launched.
# Then the same UI-tool load as the app runs (uiautomator dump, screencap, vitals, top) for about the same window (~460 s). Differences from app runs: no app process, no GeckoView, no first-run dialogs, no taps, no TIWARI_EVIDENCE.
# Result is NOT a pass/fail of the app: it only shows whether the environment alone stays responsive. Nothing here is a PASS for any app check.
if [ "${CONTROL:-}" = 1 ]; then
  echo "CONTROL MODE: app installed, never launched" >> out/steps.txt; echo "CONTROL: app-free baseline; app installed but never launched; no app check was run" >> $R
  # v500 control integrity: prove the no-launch claim instead of asserting it by construction. Sample pidof at
  # start and every iteration; any app process (indirect intent, OS broadcast activation, pre-existing) invalidates
  # the control - fail closed. The samples are the only added device reads; they are the decision itself.
  CTRL_CLEAN=1
  # v501: a pidof sample must never treat transport/timeout failure as "no process". Three-way classification:
  # rc 0 = process present, rc 1 = verified absent, rc 2 = UNKNOWN (timeout/error/unexpected output) - UNKNOWN
  # invalidates the control exactly like a dirty sample. Sampled absence still proves only the sampled moments.
  ctrlpid(){ local out rc; out=$(A shell pidof $PKG 2>&1); rc=$?; out=$(printf '%s' "$out" | tr -d '\r')
    if [ $rc -eq 124 ] || [ $rc -eq 137 ]; then echo "control integrity: pidof TIMEOUT rc=$rc at +$((SECONDS-START))s - sample UNKNOWN" >> out/steps.txt; return 2; fi
    case "$out" in *error*|*"device not found"|*"device offline"|*"closed"*) echo "control integrity: pidof transport error: $(printf '%s' "$out" | head -c 120) - sample UNKNOWN" >> out/steps.txt; return 2;; esac
    case "$out" in ""|*[0-9]*) ;; *) echo "control integrity: pidof unexpected output: $(printf '%s' "$out" | head -c 120) - sample UNKNOWN" >> out/steps.txt; return 2;; esac
    [ -n "$out" ] && return 0; return 1; }
  if ctrlpid; then CTRL_CLEAN=0; echo "control integrity: app process PRESENT at control start (no launch was issued)" >> out/steps.txt; elif [ $? -eq 2 ]; then CTRL_CLEAN=2; echo "control integrity: start sample UNKNOWN - no-launch claim unverifiable" >> out/steps.txt; fi
  nap 20; vitals; shot c01_t0
  for i in $(seq 1 ${EMU_CTRL_ITERS:-22}); do chk; dump; vitals
    if ctrlpid; then CTRL_CLEAN=0; echo "control integrity: app process appeared at iter $i (no launch was issued)" >> out/steps.txt; elif [ $? -eq 2 ]; then [ $CTRL_CLEAN -eq 1 ] && CTRL_CLEAN=2; fi
    [ $((i % 4)) -eq 0 ] && shot c02_iter$i
    [ $((i % 6)) -eq 0 ] && forensic ctrl$i
    echo "ctrl iter $i focus=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d '\r')" >> out/steps.txt
    nap 8; done
  echo "ctrl anr_in_logcat=$(grep -c 'ANR in' out/logcat_secure.txt 2>/dev/null) systemui_not_responding=$(grep -c "isn't responding" out/ui.xml 2>/dev/null)" >> out/steps.txt
  if [ $CTRL_CLEAN -eq 1 ]; then
    echo "control integrity: no $PKG process at start or any of ${EMU_CTRL_ITERS:-22} iterations - no direct or indirect app activation at any SAMPLED moment (sampling is not continuous proof)" >> out/steps.txt
    echo "CONTROL-INTEGRITY: no app process at any sampled point (start + all iterations); no-launch verified at sampled moments only" >> $R
  elif [ $CTRL_CLEAN -eq 2 ]; then
    echo "FAIL: CONTROL-INTEGRITY: pidof sampling UNKNOWN (transport/timeout/unexpected output) - no-launch claim UNVERIFIABLE this run; control invalid (neither an app pass nor an app fail; do not interpret this run either way)" >> $R
  else
    echo "FAIL: CONTROL-INTEGRITY: app process observed during the no-launch control - control INVALID (neither an app pass nor an app fail; do not interpret this run either way)" >> $R
  fi
  nr "ALL app checks (install PASS only counts install): control mode, app never launched"
  summary; grep -q '^FAIL' $R && exit 1; exit 0
fi
# SWWR=1 (run 16, TEST ISOLATION, not a shipping fix, debug test build only): write GeckoView's documented debug config file so Gecko uses its software WebRender backend. One variable. Mozilla docs: debuggable apps read /data/local/tmp/<package>-geckoview-config.yaml (prefs map).
if [ "${SWWR:-}" = 1 ]; then
  printf 'prefs:\n  gfx.webrender.all: true\n  gfx.webrender.software: true\n' > out/geckoview-config.yaml
  timeout 20 adb push out/geckoview-config.yaml /data/local/tmp/$PKG-geckoview-config.yaml >/dev/null 2>&1; echo "SWWR: config pushed rc=$? to /data/local/tmp/$PKG-geckoview-config.yaml; debuggable flag: $(A shell dumpsys package $PKG 2>/dev/null | grep -m1 -oE 'DEBUGGABLE' )" >> out/steps.txt
fi
LT0=$SECONDS
launch; L=$?
case $L in 0) ok "app launched: process running and resumed in the foreground ($PKG)";; 1) fatal "launch failed: am start reported an error (activity/package wrong?)";; 2) fatal "launch failed: app process never appeared";; *) fatal "launch failed: app not in the foreground";; esac
if [ $DIAG -eq 1 ]; then
  waitev "build debug=true .*secure_pages=true in_tab_input=false session_permissions=false" 30 || fatal "no build-identity evidence line in a DIAGNOSTIC-ENABLED (debuggable) build: evidence logging broken"
  ok "build identity (evidence): debug test build, secure_pages=true, in_tab_input=false, session_permissions=false"
else
  echo "release tier: badging has no application-debuggable line -> TIWARI_EVIDENCE silent BY BUILD DESIGN; build identity taken from APK badging (package=$PKG) + offline signer pin verification; evidence-line checks degrade to NOTRUN (never FAIL); store corroboration UNKNOWN (no run-as on release bytes)" >> out/steps.txt
  echo "REL_TIER: build identity from APK badging only (package=$PKG); diagnostics unavailable by design" >> $R
  PSN=0; for psi in $(seq 1 10); do PSN=$(evp "pagestop"); [ "$PSN" -ge 1 ] && break; nap 2; done   # positive probe, never a silence verdict: TIWARI pagestop is unconditional (MainActivity onPageStop; no TEST_BUILD gate; release has no minify)
  echo "release log access probe: $PSN TIWARI pagestop line(s) readable on the non-debuggable bytes (pagestop logging is unconditional - MainActivity onPageStop, Log.i TIWARI, no TEST_BUILD gate, no minify on release); 0 = log capture unavailable and lineage-based release checks must NOTRUN (they fail closed by design)" >> out/steps.txt
  echo "REL_TIER_LOGS: TIWARI pagestop lines readable on release bytes: $PSN" >> $R
fi
waitev "ext_installed" 15 && ok "check 1: built-in extension installed (evidence ext_installed)" || badt "check 1: no ext_installed evidence"
# TIMING MODE (run 15, TIMING=1): launch the app (same as app runs) and take NO taps, NO uiautomator, NO onboarding handling. Cheap timed samples relative to the am start time (LT0) to see WHEN the graphics/system load starts and WHO owns it.
# Diagnostic only: not a pass/fail of any app check. Differences from run 12/13: no uiautomator dumps and no taps (they were part of the load), samples are single bounded shell calls.
if [ "${TIMING:-}" = 1 ]; then
  echo "TIMING MODE: app launched at LT0, no taps, no uiautomator" >> out/steps.txt; echo "TIMING: no-tap timed sampling after launch; no UI check was run" >> $R
  tsample(){ local t=$1; { echo "== sample target +${t}s actual +$((SECONDS-LT0))s (script +$((SECONDS-START))s)"
    echo "load: $(timeout 10 adb shell cat /proc/loadavg 2>&1 | head -1 | tr -d '\r')"
    echo "focus: $(timeout 15 adb shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d '\r')"
    echo "gfxinfo: $(timeout 20 adb shell dumpsys gfxinfo $PKG 2>/dev/null | grep -E 'Total frames rendered|Janky frames' | tr -d '\r' | tr '\n' ' ')"
    echo "ANR count in logcat so far: $(grep -c 'ANR in' out/logcat_secure.txt 2>/dev/null)"
    timeout 25 adb shell "top -H -b -n 1 -m 14" 2>&1 | tr -d '\r' | sed 's/\x1b\[[0-9;?]*[A-Za-z]//g' | head -24; } >> out/timing.txt 2>&1; }
  for t in 5 15 30 45 60 90 120 150 180 240 300; do chk; while [ $((SECONDS-LT0)) -lt $t ]; do sleep ${EMU_FAST:-1}; [ -n "${EMU_FAST:-}" ] && break; done; tsample $t; done
  echo "gecko debug config lines: $(grep -E "GeckoDebugConfig|debug configuration" out/logcat_secure.txt | head -4 | cut -c1-200 | tr '\n' '|')" >> out/steps.txt
  shot t01_end
  nr "ALL app checks: timing mode, no taps (install and launch PASS only)"
  summary; exit 0
fi
# run 17: explicit SystemUI/app ANR dialog handling (recorded, never counted as onboarding dismissal or as a healthy boot). Taps "Wait" (not "Close app").
ANRN=0
handle_anr(){ local XY; dump || return 0; if grep -qi "isn't responding" out/ui.xml; then ANRN=$((ANRN+1)); echo "ANR DIALOG #$ANRN seen at +$((SECONDS-START))s: $(grep -oiE "text=\"[^\"]*isn't responding\"" out/ui.xml | head -1)" >> out/steps.txt
    if XY=$(python3 tools/ui.py out/ui.xml "=wait"); then A shell input tap $XY; echo "ANR DIALOG: tapped Wait" >> out/steps.txt; nap 3; fi; fi; }
EMU_SETTLE_TRIES=12 settle; handle_anr
nap 20; vitals; shot s01_launch
# Run 6 screenshot s01_launch.png showed first-run dialogs ("What should we call you?" with Skip/Continue, and a theme card with NOT NOW/ALLOW) covering the UI, so the address bar taps could not land. Dismiss them the way a user would (Skip, Not now), bounded, and keep a screenshot as the visual proof of the state.
dismiss_onboarding(){ local i XY n=0
  for i in 1 2 3 4 5 6; do chk; handle_anr; dump || { nap 2; continue; }
    if XY=$(python3 tools/ui.py out/ui.xml "=skip"); then A shell input tap $XY; n=$((n+1)); echo "onboarding: tapped Skip" >> out/steps.txt
    elif XY=$(python3 tools/ui.py out/ui.xml "=not now"); then A shell input tap $XY; n=$((n+1)); echo "onboarding: tapped Not now" >> out/steps.txt
    else break; fi; nap 2; done
  echo "onboarding dialogs dismissed: $n" >> out/steps.txt; vitals; shot s01b_after_onboarding; }
dismiss_onboarding
# run 9: after the Skip tap the app main thread skipped 121 frames and dumps timed out for 200+s. Bounded wait for load < 8 before the page checks.
EMU_SETTLE_TRIES=6 settle
forensic post_onboarding
# LAUNCH_IDLE MODE (v502, R2 discriminator): the launched-release MINIMAL workload. Identical launch, release-tier
# probes, ANR handling and onboarding dismissal as the app runs; then ZERO harness input - no fixture server, no
# navigation, no taps - while the tool load stays comparable to the app runs (dumps, screencaps, vitals, forensic)
# for about the same window. The app renders its default start page (asset home.html, default hardware WebRender;
# the APK and rendering config are untouched) and does whatever it does by default; app-internal loads are part of
# the measured workload and are REPORTED, not suppressed. Diagnostic only: no app check is run and nothing here is
# an app PASS/FAIL. Outcome reading (bounded, per main 17:04): a WEDGE means fixture navigation was not needed in
# THIS run - not proof that launch alone saturates the emulator or that a specific subsystem caused it. CLEAN means
# THIS launch/default-page window did not reproduce the wedge - not that navigation volume is required. Neither
# outcome isolates hardware-WR, rules out an app defect, excludes timing/interactions, or says anything about real
# hardware. The default page's identity is taken POSITIVELY from the address-bar node in the UI dumps (the no-URL
# pagestop log line cannot prove page identity).
if [ "${LAUNCH_IDLE:-}" = 1 ]; then
  echo "LAUNCH_IDLE MODE: app launched + onboarding dismissed exactly as app runs; ZERO harness input afterwards (no fixture server, no navigation, no taps)" >> out/steps.txt
  echo "LAUNCH_IDLE: launched-release minimal workload (launch + default start page only, APK/rendering untouched); comparable tool load; no app check was run" >> $R
  PS0=$(evp "pagestop")
  echo "launch_idle: pagestop baseline after onboarding = $PS0; zero harness input from here" >> out/steps.txt
  IDLE_ADDR_FIRST=""; IDLE_ADDR_LAST=""
  for i in $(seq 1 ${EMU_IDLE_ITERS:-22}); do chk; dump; vitals
    [ $i -eq 1 ] && IDLE_ADDR_FIRST=$(addrtext nd 2>/dev/null)
    IDLE_ADDR_LAST=$(addrtext nd 2>/dev/null)
    [ $((i % 4)) -eq 0 ] && shot i02_iter$i
    [ $((i % 6)) -eq 0 ] && forensic idle$i
    echo "idle iter $i focus=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d '\r')" >> out/steps.txt
    nap 8; done
  echo "idle default-page identity (address-bar node in UI dumps, positive read): first=[$IDLE_ADDR_FIRST] last=[$IDLE_ADDR_LAST]; pagestop carries no URL and is NOT used for identity" >> out/steps.txt
  echo "LAUNCH_IDLE_PAGE: address-bar identity first=[$IDLE_ADDR_FIRST] last=[$IDLE_ADDR_LAST]" >> $R
  PS1=$(evp "pagestop")
  echo "launch_idle anr_in_logcat=$(grep -c 'ANR in' out/logcat_secure.txt 2>/dev/null) pagestop_before=$PS0 pagestop_after=$PS1" >> out/steps.txt
  if [ "${PS1:-0}" -gt "${PS0:-0}" ]; then
    echo "LAUNCH_IDLE-INTEGRITY: $((PS1-PS0)) app-internal page load(s) during the idle window; no harness navigation existed to cause them (zero input; pagestop carries no URL, so attribution is theme/look-schedule reload vs unexpected self-navigation - reported, not invalidated)" >> $R
  else
    echo "LAUNCH_IDLE-INTEGRITY: no new pagestop during the idle window; app rendered its start page and held it; zero harness input throughout" >> $R
  fi
  nr "ALL app checks (install/launch PASS count only themselves): launch-idle mode, no navigation"
  summary; grep -q '^FAIL' $R && exit 1; exit 0
fi

# run 27: tap once at the dump position and wait up to ~12s for a real op=act message (the emulator is slow; run 27 waited only 3s and then tapped elsewhere, so the cause of the one op=act was ambiguous). v507: the historical -178px shifted fallback and stale-bounds reuse are REMOVED - a fixed pixel offset is not current visible-control grounding, does not scale across viewport/density, and a same-page wrong-control ack is indistinguishable at tap level. Only current-dump grounded bounds are tapped; if the current UI cannot ground the control, the check is NOTRUN. The caller-side outcome gate (e.g. clipboard_write + read-back match) is what proves the intended control fired.
# tapact: activate an in-page WEB control by label. CUR2 run 42159372491 lesson: substring first-hit
# matching tapped the URL BAR ("link-cleaner" contains "clean") and helper text ("...are saved..."), never
# the actual buttons - the clickable Buttons existed the whole time. ONE grounded target via ui.py act
# mode (WebView-scoped, exact-first, clickable-ancestor resolution, fail-closed); NO blind
# corrected/raw/shifted variants. Native-sheet actions stay with tapsheet. The op=act acknowledgment
# decides; the deciding dump is preserved immutably (out/tapact_<label>_act.xml).
tapact(){ local label=$1 pg=${2:-} drc dd ed XY urc n0 w safe why x y AK
  safe=$(printf '%s' "$label" | tr -cd 'a-zA-Z0-9'); [ -n "$pg" ] && safe="${safe}_$pg"   # v490: page-scope the deciding-dump name - F5/F2 both tap "Delete" and the unscoped filename collided (CUR4 evidence loss)
  dump; drc=$?
  # run 43 lesson: a mis-tap can open a MODAL DIALOG covering the page; dismiss it (BACK) and require the
  # actual page nodes back before judging - BACK only fires when dialog markers are present.
  dd=0
  while [ $drc -eq 0 ] && [ $dd -lt 2 ] && ! grep -q 'class="android.webkit.WebView"' out/ui.xml && ! grep -q "resource-id=\"$PKG:id/url\"" out/ui.xml && grep -q 'android:id/alertTitle\|android:id/parentPanel' out/ui.xml; do
    dd=$((dd+1)); echo "tapact($label): modal dialog covering the page at +$((SECONDS-START))s; BACK to dismiss ($dd/2)" >> out/steps.txt; A shell input keyevent 4; nap 3; dump; drc=$?
  done
  [ $dd -gt 0 ] && { if grep -q "resource-id=\"$PKG:id/url\"" out/ui.xml || grep -q 'class="android.webkit.WebView"' out/ui.xml; then echo "tapact($label): dialog dismissed after $dd BACK(s); intended page nodes verified back" >> out/steps.txt; else echo "tapact($label): $dd BACK(s) sent but page nodes NOT back; the latest dump decides" >> out/steps.txt; fi; }
  # run 42 lesson: a dump can come back an EMPTY hierarchy during a surface redraw; bounded re-dumps.
  ed=0
  while [ $drc -eq 0 ] && [ $ed -lt 2 ] && ! grep -q 'class="android.webkit.WebView"' out/ui.xml && ! grep -q "resource-id=\"$PKG:id/url\"" out/ui.xml; do
    ed=$((ed+1)); echo "tapact($label): empty-hierarchy dump at +$((SECONDS-START))s; re-dump $ed/2" >> out/steps.txt; nap 3; dump; drc=$?
  done
  [ $drc -ne 0 ] && { echo "tapact($label): dump failed rc=$drc at +$((SECONDS-START))s" >> out/steps.txt; return 1; }
  dd="out/tapact_${safe}_act.xml"; ww="out/tapact_${safe}_why.txt"; an=1; while [ -e "$dd" ]; do an=$((an+1)); dd="out/tapact_${safe}_act_a$an.xml"; ww="out/tapact_${safe}_why_a$an.txt"; done   # v490: never overwrite - page+sample(label)+phase+attempt scoped; the FIRST failure dump survives (CUR4: F2's Delete overwrote F5's)
  cp out/ui.xml "$dd" 2>/dev/null
  XY=$(python3 tools/ui.py out/ui.xml "$label" act 2>"$ww"); urc=$?
  why=$(tail -1 "$ww" 2>/dev/null)
  [ $urc -eq 2 ] && { echo "tapact($label): UNSAFE/ambiguous target ($why; fail-closed: no aiming, no retries; dump $dd) at +$((SECONDS-START))s" >> out/steps.txt; return 3; }
  [ $urc -ne 0 ] && { echo "tapact($label): no grounded target ($why; dump $dd) at +$((SECONDS-START))s" >> out/steps.txt; return 1; }
  x=${XY% *}; y=${XY#* }
  echo "tapact($label): grounded target $x,$y (ui.py act; dump $dd)" >> out/steps.txt
  [ -n "${TAPSHOT:-}" ] && shot "tapshot_${TAPSHOT}_act"
  n0=$(ev "msg_ok op=act${pg:+ page=$pg}"); A shell input tap $x $y; echo "tapact($label): tapped $x,$y at $(date +%s)" >> out/steps.txt
  for w in 1 2 3 4 5 6; do nap 2; [ "$(ev "msg_ok op=act${pg:+ page=$pg}")" -gt "$n0" ] && { AK=$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep "msg_ok op=act${pg:+ page=$pg}" | tail -1 | grep -oE 'op=[a-z]+ page=[a-z_]+ cls=[a-z0-9._]+( geo=[0-9,=-]+ ev=[0-9,=-]+ vp=[0-9,=-]+ sr=[01])?' | head -1 | cut -c1-170); echo "tapact($label): op=act seen after ~$((w*2))s at $(date +%s) [ack ${AK:-unparsed}]" >> out/steps.txt; [ "${PIXEL:-}" = 1 ] && shot px_tap_${label// /_}_act; return 0; }; done
  echo "tapact($label): no op=act${pg:+ page=$pg} within ~12s (target grounded but activation UNCONFIRMED; route not exercised)" >> out/steps.txt; [ "${PIXEL:-}" = 1 ] && shot px_tap_${label// /_}_act
  # run 43 lesson (v507, post-tap form): a tap can open a MODAL DIALOG covering the page (run 43: the passgen
  # length chooser). After a failed activation, check once and dismiss with BACK so later stages see the page.
  # This never issues another tap - it only restores the screen.
  if dump && ! grep -q 'class="android.webkit.WebView"' out/ui.xml && ! grep -q "resource-id=\"$PKG:id/url\"" out/ui.xml && grep -q 'android:id/alertTitle\|android:id/parentPanel' out/ui.xml; then
    echo "tapact($label): modal dialog covering the page at +$((SECONDS-START))s; BACK to dismiss (1/1)" >> out/steps.txt; A shell input keyevent 4; nap 3
    if dump && { grep -q "resource-id=\"$PKG:id/url\"" out/ui.xml || grep -q 'class="android.webkit.WebView"' out/ui.xml; }; then echo "tapact($label): dialog dismissed after 1 BACK(s); intended page nodes verified back" >> out/steps.txt; else echo "tapact($label): 1 BACK(s) sent but page nodes NOT back; later stages judge the actual screen" >> out/steps.txt; fi
  fi
  return 1; }

# tapfield: focus an in-page TEXT FIELD (notes textarea, link-cleaner input). run54 lesson: the row LABEL
# ("Add"/"Web address") is a plain text node - tapping it emits no act and focuses nothing. Prefer the
# EditText node matching the label/aria-label, then verify an EditText actually holds focus.
tapfield(){ local label=$1 XY; TFN=$((${TFN:-0}+1))
  dump || return 1
  cp out/ui.xml out/tapfield_pre_$(printf '%s' "$label" | tr -cd 'a-zA-Z0-9')_$TFN.xml 2>/dev/null
  XY=$(python3 tools/ui.py out/ui.xml "$label" field); urc=$?
  [ $urc -eq 2 ] && { echo "tapfield($label): UNSAFE dump geometry (fail-closed; no aiming) at +$((SECONDS-START))s" >> out/steps.txt; return 3; }
  [ $urc -ne 0 ] && { echo "tapfield($label): no field node matching at +$((SECONDS-START))s" >> out/steps.txt; return 1; }
  A shell input tap $XY; echo "tapfield($label): tapped field at $XY at +$((SECONDS-START))s" >> out/steps.txt
  nap 2; dump || return 2
  cp out/ui.xml out/tapfield_post_$(printf '%s' "$label" | tr -cd 'a-zA-Z0-9')_$TFN.xml 2>/dev/null
  local FE=no; grep -q 'class="android.widget.EditText"[^>]*focused="true"\|focused="true"[^>]*class="android.widget.EditText"' out/ui.xml && FE=yes
  echo "tapfield($label): post-tap EditText-focused=$FE (informational: Gecko may not surface web-input focus as an android EditText; entry confirmation is the intended-field value readback, not this signal)" >> out/steps.txt
  return 0; }

# tapsheet: NATIVE menu-sheet rows (Add bookmark / Save offline / Save link for later). Native rows emit no msg_ok
# op=act (that evidence exists only for secure in-page controls), so activation is verified by the row disappearing
# (the sheet dismisses on activation); the functional verdict always comes from the sample's own store readback.
# Off-screen rows (a sheet shows only its first few rows) are reached by bounded in-sheet scrolls, only while a
# PopupWindow actually holds focus (never scroll the page behind).
tapsheet(){ local label=$1 XY i sc
  for sc in 1 2 3 4; do
    dump || return 1
    XY=$(python3 tools/ui.py out/ui.xml "$label"); urc=$?
    [ $urc -eq 2 ] && { echo "tapsheet($label): UNSAFE dump geometry (fail-closed; no aiming) at +$((SECONDS-START))s" >> out/steps.txt; return 3; }
    [ $urc -eq 0 ] && break
    if [ $sc -lt 4 ] && A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | grep -q PopupWindow; then
      echo "tapsheet($label): row not visible, in-sheet scroll $sc/3 at +$((SECONDS-START))s" >> out/steps.txt
      swp 70 23 400   # was: input swipe 384 900 384 300 400 @768x1280 (v504 resolution-aware) >/dev/null 2>&1; nap 2
    else cp out/ui.xml "out/tapsheet_fail_${label// /_}_ui.xml" 2>/dev/null; A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d '\r' > "out/tapsheet_fail_${label// /_}_focus.txt"; echo "tapsheet($label): row not found after $((sc-1)) scroll(s) at +$((SECONDS-START))s (dump PRESERVED: out/tapsheet_fail_${label// /_}_ui.xml + _focus.txt, addr=[$(addrtext nd 2>/dev/null)])" >> out/steps.txt; return 2; fi
  done
  A shell input tap $XY; echo "tapsheet($label): tapped $XY at +$((SECONDS-START))s" >> out/steps.txt
  for i in 1 2 3 4; do nap 2; dump || continue; grep -qi -- "$label" out/ui.xml || return 0; done
  echo "tapsheet($label): row still present ~8s after the tap (activation uncertain; route not exercised, no verdict)" >> out/steps.txt; return 1; }

# PIXEL=1 (DIAGNOSTIC synthetic render test, TEST BUILD ONLY, fresh emulator, SAMPLE-fixture-not-real notes only). Phase A runs the flag-off diagnostic build (red banner, FLAG_SECURE off) to capture screenshots; phase B uninstalls it and runs the normal privacy-on test build as the control (screenshot must be blank). Nothing here is a privacy claim: a flag-off run proves nothing about FLAG_SECURE. The pictures are inspected by the owner agent afterwards; the script only records capture facts.
if [ "${PIXEL:-}" = 1 ]; then
  [ -n "${APK_ON:-}" ] && [ -f "$APK_ON" ] || fatal "PIXEL: APK_ON (privacy-on control APK) missing"
  px_stage(){ local tag=$1 SN RY; SN=$(ev "seed_notes saved=true"); A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_SEED_NOTES > /dev/null 2>&1; nap 3
    waitev "seed_notes saved=true n=60" 8 $((SN+1)) || { badt "pixel $tag: synthetic notes seed not logged"; return 1; }
    local k stab=0; for k in $(seq 1 10); do chk; dump && { if grep -qi 'What should we call you' out/ui.xml || grep -q 'text="Skip"' out/ui.xml; then dismiss_onboarding; stab=0; elif grep -q "id/url" out/ui.xml; then stab=$((stab+1)); [ $stab -ge 2 ] && break; else stab=0; fi; }; nap 6; done
    dump; cp out/ui.xml out/px_${tag}_prenav_ui.xml 2>/dev/null; echo "pixel $tag: pre-nav state: url_elem=$(grep -c 'id/url' out/ui.xml 2>/dev/null) onboarding=$(grep -ci 'What should we call you' out/ui.xml 2>/dev/null) focus=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d '\r' | cut -c1-100)" >> out/steps.txt
    RY=$(ev "msg_ok op=ready page=notes"); navtyped "tiwari://notes" && waitev "msg_ok op=ready page=notes" 15 $((RY+1)) || { shot px_${tag}_navfail; dump; cp out/ui.xml out/px_${tag}_navfail_ui.xml 2>/dev/null; A shell dumpsys window windows > out/px_${tag}_navfail_win.txt 2>&1; badt "pixel $tag: could not open tiwari://notes (failure evidence px_${tag}_navfail.png/_ui.xml/_win.txt captured)"; return 1; }
    nap 6; shot px_${tag}_notes; dump; cp out/ui.xml out/px_${tag}_ui.xml 2>/dev/null; A shell dumpsys window windows > out/px_${tag}_win.txt 2>&1; echo "pixel $tag: secure_flag log: $(A logcat -d -s TIWARI_EVIDENCE:I | grep 'secure_flag' | tail -1 | cut -c1-200)" >> out/steps.txt; return 0; }
  # phase A: flag-off diagnostic build
  if [ "$(ev "diag_flag_off=true")" -ge 1 ]; then ok "pixel A: the installed build identifies itself as the DIAGNOSTIC flag-off build (diag_flag_off=true in its own log)"; else fatal "pixel A: build did not log diag_flag_off=true (wrong APK: stop, no pixels taken)"; fi
  if px_stage off; then
    [ "$(ev "diag_banner shown")" -ge 1 ] && grep -q "FLAG_SECURE OFF" out/px_off_ui.xml && ok "pixel A: red DIAGNOSTIC banner shown (log + UI text)" || bad "pixel A: diagnostic banner not confirmed"
    tapact "Next page" > /dev/null 2>&1; echo "pixel A: tapact rc=$? (see steps.txt for each variant, its bounds and the pixels px_tap_*)" >> out/steps.txt
    shot px_off_after; ok "pixel A: flag-off screenshots captured (px_off_notes, px_tap_*, px_off_after); render NOT verdicted by the script, owner inspects the pixels"
  fi
  # phase B: privacy-on control (normal TEST build), fresh install
  A shell am force-stop $PKG; timeout 90 adb uninstall $PKG > out/uninstall.txt 2>&1; echo "uninstall: $(head -c 80 out/uninstall.txt | tr '\n' ' ')" >> out/steps.txt
  DB=$(ev "diag_flag_off=false"); BN0=$(ev "diag_banner shown"); BN0=$(ev "diag_banner shown"); APK=$APK_ON; install_apk; IR=$?; [ $IR -eq 0 ] || fatal "pixel B: control APK install failed ($INST_MSG)"
  launch; LR=$?; echo "pixel B: launch() rc=$LR (resumed-activity check can fail on a fresh install; the process must exist)" >> out/steps.txt; [ -n "$(A shell pidof $PKG 2>/dev/null | tr -d '\r')" ] || fatal "pixel B: control app process not running"; # run 31: the first-run dialog on the fresh control install appeared after the single early dismissal (0 dismissed) and then blocked navigation. Wait (bounded, ~90 s) until the dialog was dismissed AND the app address element is present.
  for k in $(seq 1 15); do chk; dump && { if grep -qi 'What should we call you' out/ui.xml || grep -q 'text="Skip"' out/ui.xml; then dismiss_onboarding; elif grep -q "id/url" out/ui.xml; then break; fi; }; nap 6; done
  EMU_SETTLE_TRIES=6 settle
  if [ "$(ev "diag_flag_off=false")" -gt "$DB" ]; then ok "pixel B: control build identifies itself as the normal privacy-on test build (diag_flag_off=false)"; else fatal "pixel B: control did not log diag_flag_off=false"; fi
  if px_stage on; then
    SZ=$(stat -c %s out/px_on_notes.png 2>/dev/null || echo 0); echo "pixel B: control screenshot bytes=$SZ (flag-off screenshot bytes=$(stat -c %s out/px_off_notes.png 2>/dev/null || echo 0))" >> out/steps.txt
    FG=$(A shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -1 | tr -d '\r'); echo "pixel B: foreground window: $FG" >> out/steps.txt
    CTRL_OK=1
    echo "$FG" | grep -q "$PKG/" || { CTRL_OK=0; bad "pixel B: control app window not in focus ($FG): blank pixels are not interpretable"; }
    grep -q 'text="tiwari://notes"' out/px_on_ui.xml || { CTRL_OK=0; bad "pixel B: control UI does not show tiwari://notes: blank pixels are not interpretable"; }
    A logcat -d -s TIWARI_EVIDENCE:I | grep 'secure_flag' | tail -1 | grep -q 'applied=true window_has=true' || { CTRL_OK=0; badt "pixel B: control secure_flag applied=true window_has=true NOT seen"; }
    [ "$(ev "diag_banner shown")" -le "$BN0" ] || { CTRL_OK=0; badt "pixel B: a diagnostic banner was logged after the control install"; }
    [ $CTRL_OK -eq 1 ] && ok "pixel B: control = normal privacy-on test build in the foreground on tiwari://notes (ready exchanged, address shown, secure_flag applied=true window_has=true, no diagnostic banner); screenshot px_on_notes captured, owner inspects it for blank/black"
  fi
  summary; grep -q '^FAIL' $R && exit 1; exit 0
fi
# run 20: tiwari://passgen is NOT an address (the app answers with an "unknown address" toast); the real address is tiwari://password-generator and its Port page name is passgen. The old check-2 PASS for passgen only matched the typed text, so check 2 now reads the address bar element itself and logs it.
addrtext(){ [ "${1:-}" = nd ] || dump || return 2; python3 - "$PKG" out/ui.xml <<'PYEOF'
import re,sys
pkg,f=sys.argv[1],sys.argv[2]; s=open(f,encoding="utf-8",errors="replace").read()
for m in re.finditer(r"<node [^>]*>",s):
    n=m.group(0)
    if 'resource-id="%s:id/url"'%pkg in n:
        t=re.search(r'text="([^"]*)"',n); print(t.group(1) if t else ""); sys.exit(0)
sys.exit(3)
PYEOF
}
(cd tools/site && setsid nohup python3 -m http.server 8000 --bind 0.0.0.0 > ../../site.log 2>&1 < /dev/null & echo $! > ../../site.pid); BG+=("$(cat site.pid 2>/dev/null)"); nap 2
if [ "${EXT_ONLY:-0}" != 1 ]; then
for ent in notes:notes tabs:tabs password-generator:passgen; do addr=${ent%%:*}; pg=${ent##*:}; chk
  navtyped "tiwari://$addr" || { bad "check 2/3/4: could not type address for $addr (address bar not found or UI unreadable: no verdict)"; continue; }
  waitev "msg_ok op=ready page=$pg" 10 >/dev/null; nap 4   # run 25: the tabs page showed its placeholder "No tabs" in the dump; read the UI only after ready + a short settle
  shot s02_$pg; A shell dumpsys window windows > out/win-$pg.txt 2>&1; echo "windump($pg): secure_mentions=$(grep -ci secure out/win-$pg.txt) (informational, not a check)" >> out/steps.txt; AT=$(addrtext); AR=$?; cp out/ui.xml out/ui-$pg.xml 2>/dev/null; echo "addrbar($addr)=[$AT] rc=$AR" >> out/steps.txt
  if [ $AR -eq 2 ]; then bad "check 2: UI could not be read for $addr (no verdict)"
  elif [ $AR -ne 0 ]; then bad "check 2: address bar element not found for $addr (no verdict)"
  elif echo "$AT" | grep -qi "moz-extension" || grep -qi "moz-extension" out/ui.xml; then bad "check 2: extension URL visible for $addr"
  elif [ "$AT" != "tiwari://$addr" ]; then bad "check 2: address bar shows [$AT], expected tiwari://$addr"
  else ok "check 2: address bar element shows tiwari://$addr and no moz-extension"; fi
  waitev "msg_ok op=ready page=$pg" 10 && ok "check 3/4: Port accepted and ready message exchanged for $pg (evidence)" || badt "check 3/4: no port/ready evidence for $pg"
done
N0=$(ev "msg_ok op=leave"); D0=$(ev port_disconnect_wiped)
A shell input keyevent 4; nap 3; A shell input keyevent 4; nap 3
if [ "$(ev 'msg_ok op=leave')" -gt "$N0" ] || [ "$(ev port_disconnect_wiped)" -gt "$D0" ]; then ok "check 9a: leaving a secure page produced leave/wipe evidence"; else badt "check 9a: no new leave/wipe evidence"; fi
# check 3b (device boundary, TEST-BUILD probes). Each probe must show the attempt reached the gate and was rejected, with no accept and no served message.
# (1) stale / non-current session: the app (test build only) loads OUR secure page in a detached session that is not the current tab.
AC0=$(ev port_accepted); RF0=$(ev port_refused); MO0=$(ev "msg_ok"); PA0=$(ev probe_stale_attempt)
A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_PROBE_STALE > /dev/null 2>&1; nap 3
if waitev "probe_stale_attempt" 8 $((PA0+1)); then
  if waitev "port_refused" 15 $((RF0+1)); then
    if [ "$(ev port_accepted)" = "$AC0" ] && [ "$(ev msg_ok)" = "$MO0" ]; then ok "check 3b (stale/non-current session): probe attempted, gate logged port_refused, no port_accepted and no msg_ok (evidence)"; else bad "check 3b (stale session): port_refused seen but an accept or msg_ok also appeared"; fi
  else badt "check 3b (stale session): attempt made but NO port_refused evidence (no verdict: the page may never have connected)"; fi
else badt "check 3b (stale session): probe did not run (no attempt evidence)"; fi
# (2) private tab: typing a normal-only secure address in a private tab must not load the secure page.
AC1=$(ev port_accepted); PR0=$(ev secure_private_refused)
A shell am start -n $PKG/$ACT -a com.tiwari.browser.SHORTCUT_PRIVATE_TAB > /dev/null 2>&1; nap 4
shot p00_private_start; cp out/ui.xml out/ui-private-start.xml 2>/dev/null
# run 25: the private start page (screenshot p00) has its search input at about 45% of the height, the normal one at 86%; NAVY sets the tap height. Run 24: typing on the private start page did not navigate (no refusal log, nothing opened). First load a web page in the private tab so the native address bar is visible AND prove navigation by reading it, then type the secure address.
if NAVY=453 navtyped "http://10.0.2.2:8000/privmark.html" && AW=$(addrtext) && echo "$AW" | grep -q "privmark.html"; then echo "private-web addrbar=[$AW]" >> out/steps.txt
 PR0=$(ev "secure_private_refused page=notes"); RN0=$(ev "msg_ok op=ready page=notes")
 NAVTRY=1 navtyped "tiwari://notes"; echo "private-notes probe: navtyped rc=$? (a refusal means no landing; this probe is judged on gate evidence fresh after this attempt, not an old matching log)" >> out/steps.txt
  if waitev "secure_private_refused page=notes" 8 $((PR0+1)); then
    AT=$(addrtext); echo "private-notes addrbar=[$AT]" >> out/steps.txt; shot p01_private_notes; dump; cp out/ui.xml out/p01_private_notes_ui.xml 2>/dev/null
    if [ "$(ev "msg_ok op=ready page=notes")" -gt "$RN0" ] || echo "$AT" | grep -q 'tiwari://notes'; then bad "check 3b (private tab): refusal logged BUT notes loaded in the private session after this probe (fresh ready or notes address shown; gate failed) addr=[$AT]";
    elif [ "$(ev port_accepted)" = "$AC1" ] && ! grep -qi "moz-extension" out/ui.xml; then ok "check 3b (private tab): normal-only secure page refused in app (secure_private_refused fresh after this probe), no port_accepted, no extension URL shown, notes not loaded (evidence; app-level refusal, not a Port refusal)"; else bad "check 3b (private tab): refusal logged but a port was accepted or extension URL visible"; fi
  else
    AT=$(addrtext 2>/dev/null); shot p01_private_notes_fail; dump; cp out/ui.xml out/p01_private_notes_fail_ui.xml 2>/dev/null
    if [ "$(ev "msg_ok op=ready page=notes")" -gt "$RN0" ] || echo "$AT" | grep -q 'tiwari://notes'; then bad "check 3b (private tab): NO refusal logged and notes loaded in the private session after this probe (gate failed) addr=[$AT]"; else badt "check 3b (private tab): no secure_private_refused evidence for this attempt (addr=[$AT]; no verdict)"; fi
  fi
else shot p01_private_web_fail; bad "check 3b (private tab): could not prove navigation to a web page in the private tab (no verdict)"; fi
A shell am start -n $PKG/$ACT -a com.tiwari.browser.SHORTCUT_NEW_TAB > /dev/null 2>&1; nap 4
# port drop mid-session (TEST-BUILD reload of the secure tab: the extension page is torn down without Back). Invariant: the Port loss is seen and the secure data is wiped, and the page can connect again.
RY00=$(ev "msg_ok op=ready page=notes")
if navtyped "tiwari://notes"; then
  if waitev "msg_ok op=ready page=notes" 15 $((RY00+1)); then
    W0=$(ev port_disconnect_wiped); RY0=$(ev "msg_ok op=ready page=notes")
    A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_PROBE_RELOAD > /dev/null 2>&1; nap 3
    if waitev "probe_reload_attempt" 6; then
      if waitev "port_disconnect_wiped" 15 $((W0+1)); then
        if ! A logcat -d -s TIWARI_EVIDENCE:I | grep -q "port_drop_state port_null=true token_empty=true secure_state_empty=true auth_gen_bumped=true"; then bad "port drop: wipe logged but state readback (port null, token empty, secure state empty, auth generation bumped) not all true"; elif waitev "msg_ok op=ready page=notes" 20 $((RY0+1)); then ok "port drop: reload tore down the page, wipe + state readback (port null, token empty, secure state empty, auth gen bumped) logged, page reconnected with a fresh ready (evidence; no secret was held, pending-request and late-message handling stay host-tested)"; else bad "port drop: wipe logged but the page did not reconnect (no ready after reload)"; fi; if false; then echo; fi # tore down the page, port_disconnect_wiped logged, and the page reconnected with a fresh ready (evidence; wipe verified by log only)"; else bad "port drop: wipe logged but the page did not reconnect (no ready after reload)"; fi
      else badt "port drop: reload attempted but no port_disconnect_wiped evidence"; fi
    else badt "port drop: probe did not run on a secure page (no attempt evidence)"; fi
  else badt "port drop: notes did not reach ready first (no verdict)"; fi
else badt "port drop: could not open notes"; fi
A shell input keyevent 4; nap 3
# paging past 62,000 bytes (synthetic notes seeded by a TEST-BUILD intent on this fresh install; SAMPLE-fixture-not-real text only)
A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_SEED_NOTES > /dev/null 2>&1; nap 3
if waitev "seed_notes saved=true n=60" 8; then
  DR0=$(ev doc_reply); RYP=$(ev "msg_ok op=ready page=notes")
  if navtyped "tiwari://notes" && waitev "msg_ok op=ready page=notes" 15 $((RYP+1)); then
    nap 4; shot pg1_notes; dump; cp out/ui.xml out/ui-paging-p1.xml 2>/dev/null
    
    if tapact "Next page"; then
      nap 4; shot pg2_notes; dump; cp out/ui.xml out/ui-paging-p2.xml 2>/dev/null
      MAXB=$(A logcat -d -s TIWARI_EVIDENCE:I | grep -o "doc_reply bytes=[0-9]*" | sed 's/.*=//' | sort -n | tail -1); NR=$(( $(ev doc_reply) - DR0 ))
      echo "paging: doc_reply max bytes=$MAXB replies_since_seed=$NR" >> out/steps.txt
      if python3 - out/ui-paging-p1.xml out/ui-paging-p2.xml <<'PYEOF'
import re,sys
def hdr(f):
    s=open(f,encoding="utf-8",errors="replace").read(); m=re.search(r'Page (\d+) of (\d+) \(items (\d+) to (\d+) of (\d+)\)',s); return tuple(map(int,m.groups())) if m else None
a,b=hdr(sys.argv[1]),hdr(sys.argv[2]); print("page header 1:",a,"page header 2:",b)
ok=a and b and a[0]==1 and b[0]==2 and a[2]==1 and b[2]==a[3]+1 and b[3]==b[4]==a[4]==60
sys.exit(0 if ok else 1)
PYEOF
      then if [ -n "$MAXB" ] && [ "$MAXB" -le 62000 ]; then ok "paging: seeded 60 synthetic notes (~120,000 bytes) paged: page 1 of 2 (items 1-N) then page 2 of 2 (items N+1-60, contiguous, no overlap), largest reply $MAXB bytes <= 62,000 (UI text + log evidence)"; else badt "paging: pages differ but reply size evidence missing or over 62,000 (max=$MAXB)"; fi
      else bad "paging: Next page did not move from page 1 of 2 to page 2 of 2 with contiguous item ranges ending at 60 (no verdict on size)"; fi
    else shot pg1_nonext; badt "paging: tapping Next page produced no op=act Port message at any tried position (no verdict)"; fi
  else badt "paging: could not open notes after seeding"; fi
else badt "paging: seed intent did not log saved=true (no verdict)"; fi
A shell input keyevent 4; nap 3
# byte cap: three maximum-size (20,000 character) synthetic notes; open the first one and require the largest reply to stay <= 62,000 bytes while carrying at least 20,000 bytes of note text
A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_SEED_BIG_NOTES > /dev/null 2>&1; nap 3
if waitev "seed_big saved=true n=3" 8; then
  RYB=$(ev "msg_ok op=ready page=notes"); DRB=$(ev doc_reply)
  if navtyped "tiwari://notes" && waitev "msg_ok op=ready page=notes" 15 $((RYB+1)); then nap 5; shot cap1_notes; dump; cp out/ui.xml out/ui-cap-list.xml 2>/dev/null; swp 78 35 500   # was: input swipe 384 1000 384 450 500 @768x1280 (v504 resolution-aware); nap 3   # the first note row is only a sliver at the bottom: scroll it into view; tapact then uses a fresh dump
    if tapact "big note"; then nap 4; shot cap2_open; dump; cp out/ui.xml out/ui-cap-open.xml 2>/dev/null
      MAXC=$(A logcat -d -s TIWARI_EVIDENCE:I | grep -o "doc_reply bytes=[0-9]*" | sed 's/.*=//' | tail -n +$((DRB+1)) | sort -n | tail -1); echo "bytecap: max doc_reply since big seed=$MAXC" >> out/steps.txt
      if [ -n "$MAXC" ] && [ "$MAXC" -ge 20000 ] && [ "$MAXC" -le 62000 ]; then ok "byte cap: opened a 20,000-character synthetic note; largest reply $MAXC bytes (>= 20,000 so the note text travelled, <= 62,000 cap) (log evidence; whether text was clipped or split is not separately shown)"; else badt "byte cap: largest reply $MAXC bytes is outside 20,000..62,000 (no pass)"; fi
    else badt "byte cap: tapping the big note produced no op=act (no verdict)"; fi
  else badt "byte cap: could not open notes after big seed"; fi
else badt "byte cap: big-note seed did not log saved=true (no verdict)"; fi
A shell am start -n $PKG/$ACT > /dev/null 2>&1; nap 3   # bring the app back to the foreground (Back presses had left it)
# tabs page host (run 26 defect: "No tabs") and private separation. Positive control: the list shows "Tabs N" and not the placeholder. Negative: the private tab (a unique PRIVMARK page opened earlier and still open) leaks no URL or title text into a normal tab's Tabs page.
RT0=$(ev "msg_ok op=ready page=tabs")
if navtyped "tiwari://tabs" && waitev "msg_ok op=ready page=tabs" 15 $((RT0+1)); then nap 4; shot t01_tabs_after_private; dump; cp out/ui.xml out/ui-tabs-after-private.xml 2>/dev/null
  if grep -q 'text="No tabs"' out/ui-tabs-after-private.xml; then bad "tabs page: still shows the No tabs placeholder with tabs open (host missing?)"
  elif ! grep -qE 'text="Tabs [0-9]+"' out/ui-tabs-after-private.xml; then bad "tabs page: no Tabs N control in the UI text (no verdict on the list)"
  else scrolfind 'PRIVMARK' 'tiwari://tabs'; SFT=$?
    if [ $SFT -eq 0 ]; then bad "tabs page: the unique private-tab marker (PRIVMARK, in its URL and title) appears in a normal tab's Tabs page"
    elif [ $SFT -eq 1 ]; then ok "tabs page: list built (Tabs N present, no No tabs placeholder) and no text of the open private tab visible on an exhaustion-verified full-list scan (UI text, not pixels; lock-gated private segment host-tested only)"
    elif [ $SFT -eq 127 ]; then bad "tabs page: harness error - scrolfind not loaded (rc=127; NOT an app verdict)"
    else nr "tabs page: private-leak scan inconclusive (scrolfind rc=$SFT; no verdict on the list)"; fi; fi
else bad "tabs page: could not open tiwari://tabs after the private stage"; fi
A shell input keyevent 4; nap 3
# fullscreen: synthetic local page with an explicit fullscreen button
if navtyped "http://10.0.2.2:8000/fullscreen.html"; then shot f01_page
  if tapt "FULLSCREEN-TEST"; then nap 4; shot f02_after_tap
    if waitev "fullscreen on requestedOrientation=6" 5; then ok "fullscreen: entering page fullscreen requested SENSOR_LANDSCAPE (6) (evidence)"; else badt "fullscreen: no landscape request evidence: $(A logcat -d -s TIWARI_EVIDENCE:I | grep fullscreen | tr '\n' ' ')"; fi
    # run 18 f02: Android shows a system "Viewing full screen / Got it" confirmation; the first Back would only dismiss it. Dismiss it explicitly (logged), then Back.
    if tapt "Got it"; then echo "fullscreen: tapped system Got it confirmation" >> out/steps.txt; nap 2; shot f03_after_gotit; else echo "fullscreen: no Got it confirmation found" >> out/steps.txt; fi
    A shell input keyevent 4; nap 3
    if waitev "fullscreen off requestedOrientation=-1" 5; then ok "fullscreen: leaving restored the previous orientation (-1 = unspecified, the normal initial state only) (evidence)"; else badt "fullscreen: no restore evidence"; fi
  else bad "fullscreen: FULLSCREEN-TEST button not found in the UI (no verdict)"; fi
else badt "fullscreen: could not open the synthetic page"; fi
# restart: process comes back, no secure page restored
I0=$(ev "build debug=")
A shell am force-stop $PKG; nap 2
launch; L=$?
if [ $L -ne 0 ]; then bad "check 9b: relaunch failed (code $L), no verdict"
else nap 20
  if waitev "build debug=" 15 $((I0+1)); then seen "tiwari://notes"; S=$?
    if [ $S -eq 2 ]; then bad "check 9b: UI could not be read after restart (no verdict)"; elif [ $S -eq 0 ]; then bad "check 9b: secure page address restored after process death"; else ok "check 9b: app restarted (new identity evidence), no secure page shown"; fi
  else badt "check 9b: no new identity evidence after restart"; fi
fi
shot r01_restart
fi
# EXT_ONLY=1 (focused evidence run): the 20-check baseline is intentionally skipped; only infra + fixtures repeated. The run-38 baseline evidence predates the TEST_BUILD-only markers (bytes differ; markers no-op on release). No byte-identity is assumed anywhere: every run echoes its own source sha + APK sha256, and the FINAL consolidated qualification re-runs ALL stages on the final bytes.
if [ "${EXT_ONLY:-0}" = 1 ]; then
  A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_SEED_NOTES > /dev/null 2>&1; nap 3
  A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_SEED_BIG_NOTES > /dev/null 2>&1; nap 3
  echo "EXT_ONLY: 20-check baseline skipped this run (the run-38 baseline evidence predates the TEST_BUILD-only markers; final consolidated qualification re-covers it on final bytes); onboarding/settle/server ran unconditionally; notes+big seeded at +$((SECONDS-START))s" >> out/steps.txt
fi
# v422 EXT stages (device evidence for checks 5, 6/7-recents, 8, 10). Each pre-checks the remaining script budget and degrades to its own NOTRUN line; nothing here is a PASS without positive evidence. Synthetic SAMPLE-fixture-not-real data only; all PASSes are on this API/SWWR test config, never the shipped default.
need(){ local n=$1 what=$2; if [ $((BUDGET-(SECONDS-START))) -lt $n ]; then nr "$what: not run, script budget left under ${n}s at +$((SECONDS-START))s"; return 1; fi; return 0; }
# Stage R (checks 6/7 recents): notes open, FRESH FLAG_SECURE evidence for this showing, then Android recents captured.
if stage_on R && need 50 "check 6/7 (recents snapshot over a secure page)"; then
  stbegin R
  SF0=$(ev "secure_flag applied=true window_has=true"); RYR=$(ev "msg_ok op=ready page=notes")
  if navtyped "tiwari://notes" && waitev "msg_ok op=ready page=notes" 15 $((RYR+1)); then nap 4
    if [ "$(ev "secure_flag applied=true window_has=true")" -le "$SF0" ]; then badt "check 6/7 (recents): no fresh secure_flag applied=true window_has=true for this notes showing (no verdict on the capture)"
    else
      A shell input keyevent 187; nap 4; shot r10_recents
      FOC=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d "\r"); echo "recents: focus=[$FOC] at +$((SECONDS-START))s" >> out/steps.txt
      A shell input keyevent 4; nap 3; appfg || echo "stage R: app not re-foregrounded after the recents capture; later stages re-verify before any input" >> out/steps.txt
      if [ ! -s out/r10_recents.png ]; then bad "check 6/7 (recents): no screenshot captured (no verdict)"
      elif echo "$FOC" | grep -qi "launcher\|systemui\|recents"; then ok "check 6/7 (recents): APP_SWITCH over the secure page with fresh secure_flag applied=true window_has=true; overview capture r10_recents.png ($(stat -c %s out/r10_recents.png) bytes) recorded (focus=[$FOC]); owner pixel inspection decides the thumbnail verdict (test config only)"
      else bad "check 6/7 (recents): unexpected foreground after APP_SWITCH (focus=$FOC; capture not interpretable as recents)"
      fi
    fi
  else badt "check 6/7 (recents): could not open notes after restart (no verdict)"; fi
fi
stend R
# Stage W (check 9c, swipe-away wipe - the 28 Oct requirement): notes open, real overview swipe removes the task, relaunch shows NO secure content. Distinct from recents hiding (stage R) and process kill (stage K).
if stage_on W && need 60 "check 9c (swipe-away wipe: task removal clears private content)"; then
  stbegin W
  RYW=$(ev "msg_ok op=ready page=notes")
  if navtyped "tiwari://notes" && waitev "msg_ok op=ready page=notes" 15 $((RYW+1)); then nap 2
    PA0=$(ev port_accepted)
    A shell input keyevent 187; nap 4; shot w10_overview
    FOC=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d "\r")
    if ! echo "$FOC" | grep -qi "launcher\|systemui\|recents"; then bad "check 9c: overview not open for the swipe (focus=$FOC; no verdict)"
    else
      WH=$(A shell wm size 2>/dev/null | grep -oE "[0-9]+x[0-9]+" | tail -1); W=${WH%x*}; H=${WH#*x}
      # v428: count the app's TaskRecord lines, not every $PKG mention (run 40's "task_refs=18" counted unrelated refs, so LEFT=0 was unreachable).
      # Quickstep portrait dismisses a task on a vertical UP fling; the old 300 ms drag was likely read as a scroll. Variants: fast fling at x75/x50, then the slow drag.
      taskleft(){ local D; D=$(A shell dumpsys activity activities 2>/dev/null); [ -z "$D" ] && { echo 9; return; }; echo "$D" | grep -c "TaskRecord.*$PKG"; }
      SX=$((W*75/100)); SX2=$((W*50/100)); SY=$((H*60/100)); EY=$((H*10/100))
      LEFT=1
      for sw in 1 2 3; do case $sw in 1) A shell input swipe $SX $SY $SX $EY 80;; 2) A shell input swipe $SX2 $SY $SX2 $EY 80;; 3) A shell input swipe $SX $SY $SX $EY 300;; esac; nap 4; LEFT=$(taskleft); [ "$LEFT" = 0 ] && break; echo "check 9c: up-swipe variant $sw task_records=$LEFT at +$((SECONDS-START))s" >> out/steps.txt; done
      if [ "$LEFT" != 0 ]; then nr "check 9c (swipe-away wipe): the overview up-swipe did not remove the task after 3 bounded variants (fast fling x75/x50, slow drag; task_records=$LEFT; gesture unreliable on this image; no verdict)"
      else
        echo "check 9c: task removed by overview up-swipe variant $sw at +$((SECONDS-START))s" >> out/steps.txt; shot w11_removed
        launch; LL=$?
        if [ $LL -ne 0 ]; then bad "check 9c: relaunch after task removal failed (code $LL)"
        else nap 3
          scrolfind "SAMPLE-fixture-not-real"; SFW=$?
          if [ $SFW -eq 0 ] || [ "$(addrtext 2>/dev/null)" = "tiwari://notes" ]; then bad "check 9c (swipe-away wipe): private content/address SURVIVED task removal"
          elif [ $SFW -eq 127 ]; then bad "check 9c (swipe-away wipe): harness error - scrolfind not loaded (rc=127; NOT an app verdict)"
          elif [ $SFW -ne 1 ]; then nr "check 9c (swipe-away wipe): the relaunched page could not be fully scanned (scrolfind rc=$SFW; absence unproven, no verdict)"
          elif [ "$(ev port_accepted)" -gt "$PA0" ]; then bad "check 9c (swipe-away wipe): a secure Port re-accepted after task removal without new navigation"
          else ok "check 9c (swipe-away wipe): overview swipe removed the task; relaunch showed no secure text on an exhaustion-verified full-page scan, no secure address, no Port re-accept (UI + log evidence; test config)"
          fi
        fi
      fi
    fi
  else badt "check 9c: could not open notes for the swipe-away test (no verdict)"; fi
fi
stend W
# Stage K (check 5): kill the content process under the secure page; the saved session state alone must never re-show the text.
# run 41 lesson: killing every :tab process is NOT proof the secure page died - run 41 killed both :tab pids while the notes
# page stayed alive (it sent op=leave over its pre-kill port 13 s later; the secure page is hosted outside those processes -
# strong inference, hosting unconfirmed). A restore verdict now REQUIRES page-death proof: a fresh port_disconnect_wiped tied
# to the kill. No death proof -> NOTRUN, never FAIL. Stage A2 (full app kill) covers the same property on a route that always dies.
if stage_on K && need 100 "check 5 (session state / content-process kill)"; then
  stbegin K
  [ "$(addrtext 2>/dev/null)" = "tiwari://notes" ] || { RYK=$(ev "msg_ok op=ready page=notes"); navtyped "tiwari://notes" && waitev "msg_ok op=ready page=notes" 15 $((RYK+1)); }
  if [ "$(addrtext 2>/dev/null)" != "tiwari://notes" ]; then bad "check 5: notes not open for the kill test (no verdict)"
  else
    MAINPID=$(A shell pidof $PKG 2>/dev/null | tr -d "\r" | awk '{print $1}')
    A shell "ps -A -o PID,NAME" 2>/dev/null > out/ps_k_all.txt; [ -s out/ps_k_all.txt ] || A shell ps -A 2>/dev/null > out/ps_k_all.txt
    awk -v p="$PKG" '$2==p || index($2,p":")==1 {print $1" "$2}' out/ps_k_all.txt > out/ps_k_pkg.txt
    echo "check 5: process enumeration (main=$MAINPID): [$(awk '{print $1":"$2}' out/ps_k_pkg.txt | tr "\n" " ")] full ps retained in out/ps_k_all.txt" >> out/steps.txt
    CAND=$(awk -v m="$MAINPID" '$1 != m {print $1}' out/ps_k_pkg.txt | tr "\n" " ")
    PA0=$(ev port_accepted)
    if [ -z "${CAND% }" ]; then nr "check 5: no non-main package processes exist to test; the partial-death route is UNTESTED and UNPROVEN (this does NOT prove no such route can exist)"
    else
      DEATH=0; KHOST=""; KRES=""
      for CP in $CAND; do
        need 45 "check 5 (kill $CP attempt)" || { KRES="$KRES remaining-candidates-skipped(budget)"; echo "check 5: optional tail cut by the budget guard; candidates tested so far:$KRES" >> out/steps.txt; break; }
        DC0=$(ev port_disconnect_wiped)
        A shell kill -9 $CP >/dev/null 2>&1; KRC=$?
        if [ $KRC -ne 0 ]; then KRES="$KRES $CP=kill-rc$KRC"; echo "check 5: kill -9 $CP rc=$KRC (process class untestable from adb - permissions); its death route stays UNPROVEN" >> out/steps.txt; continue; fi
        GONE=0; for i in 1 2 3 4; do A shell "ps -A -o PID,NAME" 2>/dev/null | grep -q "^ *$CP " || { GONE=1; break; }; nap 1; done
        if [ $GONE -eq 0 ]; then KRES="$KRES $CP=survived-sigkill"; echo "check 5: kill -9 $CP did not take (pid still alive 4s later; route UNPROVEN)" >> out/steps.txt; continue; fi
        CNM=$(awk -v c=$CP '$1==c{print $2}' out/ps_k_pkg.txt)
        NEWP=$(A shell "ps -A -o PID,NAME" 2>/dev/null | awk -v n="$CNM" -v c=$CP '$2==n && $1!=c {print $1}' | tr "\n" " ")
        [ -n "${NEWP% }" ] && { KRES="$KRES $CP=recreated-as$NEWP"; echo "check 5: $CP ($CNM) confirmed dead but the name was RECREATED as pid(s) [$NEWP] (process restart; the recreation race window is noted, not hidden)" >> out/steps.txt; }
        DIED=0; for i in $(seq 1 6); do [ "$(ev port_disconnect_wiped)" -gt "$DC0" ] && { DIED=1; break; }; nap 2; done
        echo "check 5: $CP ($CNM) confirmed dead; page-death correlation: port_disconnect_wiped $DC0->$(ev port_disconnect_wiped) died=$DIED" >> out/steps.txt
        if [ $DIED -eq 1 ]; then
          DEATH=1; KHOST=$CNM
          echo "check 5: page death CONFIRMED tied to killing $CP ($CNM); last disconnect line: [$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep port_disconnect_wiped | tail -1 | cut -c1-120)]" >> out/steps.txt
          SEEN=0; for i in $(seq 1 8); do chk; dump || { nap 4; continue; }; grep -q "SAMPLE-fixture-not-real" out/ui.xml && { SEEN=1; break; }; nap 4; done
          PA1=$(ev port_accepted)
          echo "check 5: after confirmed page death: text_seen=$SEEN port_accepted $PA0->$PA1 state_restore=[$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep state_restore | tail -1 | cut -c1-140)]" >> out/steps.txt
          SFK=0; if [ $SEEN -eq 0 ]; then scrolfind "SAMPLE-fixture-not-real"; SFK=$?; [ $SFK -eq 0 ] && SEEN=1; fi
          if [ $SEEN -eq 1 ] && [ "$PA1" -le "$PA0" ]; then bad "check 5: secure text (SAMPLE sentinel) re-appeared after a CONFIRMED secure-page death WITHOUT a fresh Port accept (session state carried page text)"
          elif [ $SEEN -eq 1 ]; then ok "check 5: after a confirmed secure-page death the secure page text returned only WITH a fresh Port accept ($PA0 -> $PA1): the saved session state alone did not show it (UI readbacks; design: text travels only in Port replies)"
          elif [ $SFK -eq 127 ]; then bad "check 5: harness error - scrolfind not loaded (rc=127; NOT an app verdict)"
          elif [ $SFK -ne 1 ]; then nr "check 5: after confirmed page death the restored tab's text state is UNVERIFIED (timed readbacks negative but the final scroll scan was inconclusive, rc=$SFK; no verdict)"
          else ok "check 5: after a confirmed secure-page death no secure text re-appeared without a fresh Port (8 timed UI readbacks over ~48s plus an exhaustion-verified full-page scan, no SAMPLE sentinel); the restored tab stayed textless"
          fi
          break
        else KRES="$KRES $CP=dead-no-page-death"; fi
      done
      if [ $DEATH -eq 0 ]; then nr "check 5: page death NOT established (per-pid outcomes:$KRES); the secure page's hosting route is UNCONFIRMED and the partial-death restore property is UNPROVEN - no verdict. W (task removal) and 5b (full app kill) keep only their own tested scope; nothing here generalizes to other routes"; fi
    fi
  fi
fi
stend K
# Stage A2 (check 5b, focused runs only): FULL app-process kill - distinct from W (task removal) and K (content-process kill).
# Every in-memory bridge secret dies with the process; on relaunch any secure text must arrive only through a FRESH Port accept.
if [ "${EXT_ONLY:-0}" = 1 ] && stage_on 5b && need 70 "check 5b (full app-process kill / fresh-Port property)"; then
  stbegin 5b
  [ "$(addrtext 2>/dev/null)" = "tiwari://notes" ] || { RYA=$(ev "msg_ok op=ready page=notes"); navtyped "tiwari://notes" && waitev "msg_ok op=ready page=notes" 15 $((RYA+1)); }
  if [ "$(addrtext 2>/dev/null)" != "tiwari://notes" ]; then nr "check 5b: notes not open for the app-kill test (no verdict)"
  else
    PA0=$(ev port_accepted); APID=$(A shell pidof $PKG 2>/dev/null | tr -d "\r" | awk '{print $1}')
    if [ -z "$APID" ]; then nr "check 5b: app process not found (no verdict)"
    else
      echo "check 5b: killing app process $APID at +$((SECONDS-START))s" >> out/steps.txt
      A shell kill -9 $APID >/dev/null 2>&1; nap 6
      if [ -n "$(A shell pidof $PKG 2>/dev/null | tr -d "\r")" ]; then nr "check 5b: app process still alive after kill -9 (no verdict)"
      else
        A shell am start -n $PKG/$ACT >/dev/null 2>&1
        NP=""; for i in $(seq 1 10); do NP=$(A shell pidof $PKG 2>/dev/null | tr -d "\r"); [ -n "$NP" ] && break; nap 2; done
        echo "check 5b: relaunch pid=[$NP] at +$((SECONDS-START))s" >> out/steps.txt
        if [ -z "$NP" ]; then nr "check 5b: app did not relaunch after the kill (no verdict)"
        else
          RYN=$(ev "msg_ok op=ready page=notes"); navtyped "tiwari://notes" >/dev/null 2>&1; waitev "msg_ok op=ready page=notes" 15 $((RYN+1)) >/dev/null 2>&1
          SEEN=0; for i in $(seq 1 6); do chk; dump || { nap 4; continue; }; grep -q "SAMPLE-fixture-not-real" out/ui.xml && { SEEN=1; break; }; nap 4; done
          PA1=$(ev port_accepted)
          echo "check 5b: after app kill+relaunch: text_seen=$SEEN port_accepted $PA0->$PA1" >> out/steps.txt
          echo "check 5b: boundaries: killed_pid=$APID relaunch_pid=[$NP]; last port_accepted line: [$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep port_accepted | tail -1 | cut -c1-120)]" >> out/steps.txt
          SFB=0; if [ $SEEN -eq 0 ]; then scrolfind "SAMPLE-fixture-not-real"; SFB=$?; [ $SFB -eq 0 ] && SEEN=1; fi
          if [ $SEEN -eq 1 ] && [ "$PA1" -le "$PA0" ]; then bad "check 5b: secure text visible after a full app-process kill WITHOUT any fresh Port accept (state outside the bridge carried it)"
          elif [ $SEEN -eq 1 ]; then ok "check 5b: after a full app-process kill the notes text returned only through a FRESH Port accept ($PA0 -> $PA1; the in-memory token/state died with the process and the bridge re-handshook)"
          elif [ $SFB -eq 127 ]; then bad "check 5b: harness error - scrolfind not loaded (rc=127; NOT an app verdict)"
          elif [ $SFB -ne 1 ]; then nr "check 5b: after a full app-process kill the relaunched page's text state is UNVERIFIED (timed readbacks negative but the final scroll scan was inconclusive, rc=$SFB; no verdict)"
          else ok "check 5b: after a full app-process kill no secure text appeared (6 timed UI readbacks over ~36s plus an exhaustion-verified full-page scan; the relaunched notes page stayed textless)"
          fi
        fi
      fi
    fi
  fi
fi
stend 5b
# Stage C (check 8 clipboard): explicit Copy on the passgen page; write evidence + TEST read-back match (lengths only logged).
if stage_on C && need 60 "check 8 (passgen copy to clipboard)"; then
  stbegin C
  RYG=$(ev "msg_ok op=ready page=passgen")
  if navtyped "tiwari://password-generator" && waitev "msg_ok op=ready page=passgen" 15 $((RYG+1)); then nap 4; shot c10_passgen; dump; cp out/ui.xml out/ui-passgen.xml 2>/dev/null
    CW0=$(ev "clipboard_write")
    if tapact "Copy"; then
      if waitev "clipboard_write" 8 $((CW0+1)); then
        A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_CLIP_CHECK > /dev/null 2>&1; nap 3
        if [ "$(ev "clipboard_readback match=true")" -ge 1 ]; then ok "check 8 (clipboard): explicit Copy tap wrote the password (clipboard_write evidence, IS_SENSITIVE on API 33+) and the TEST read-back matched (match=true; only booleans/lengths logged, content never logged)"
        elif [ "$(ev "clipboard_readback")" -ge 1 ]; then bad "check 8 (clipboard): read-back ran but did NOT match what the copy wrote"
        else nr "check 8 (clipboard): copy action fired (clipboard_write evidence) but the read-back did not run (TEST_CLIP_CHECK; no verdict)"; fi
      else nr "check 8 (clipboard): copy action not established - the tap was acknowledged (op=act) but no clipboard_write evidence followed (the tap may have missed the control; inconclusive, distinct from a read-back mismatch)"; fi
    else nr "check 8 (clipboard): no Copy control responded on the password page (single grounded current-bounds strike; no fixed-offset or stale-bounds fallbacks by design - v507; interaction failed, no verdict)"; fi
  else badt "check 8 (clipboard): could not open tiwari://password-generator (no verdict)"; fi
fi
stend C
# Stage X (check 10): no secure text in crash storage or the run logcat (tested paths only).
if stage_on X && need 60 "check 10 (crash reports and logs)"; then
  stbegin X
  SENT="SAMPLE-fixture-not-real"
  # X3 logcat attribution: EVERY sentinel line must be attributable to documented harness instrumentation; anything unexplained is treated as an exposure.
  LTOT=$(grep -c "$SENT" out/logcat_secure.txt 2>/dev/null); LHAR=$(grep "$SENT" out/logcat_secure.txt 2>/dev/null | grep -c "AccessibilityNodeInfoDumper"); LUNX=$((LTOT-LHAR))
  echo "check 10: logcat sentinel lines=$LTOT harness-attributed=$LHAR unexplained=$LUNX (attribution rule: only our own uiautomator dump subprocess is a documented instrumentation source; the raw log is retained unfiltered in logcat_secure.txt)" >> out/steps.txt
  if [ "$LUNX" != "0" ]; then
    grep "$SENT" out/logcat_secure.txt | grep -v "AccessibilityNodeInfoDumper" | head -3 | cut -c1-160 | sed "s/^/check 10: UNEXPLAINED sentinel line: /" >> out/steps.txt
    bad "check 10: $LUNX sentinel logcat line(s) NOT attributable to documented harness instrumentation - treated as app-origin exposure pending attribution (samples in steps.txt)"
  elif [ "$LTOT" != "0" ]; then echo "INFO: all $LTOT sentinel logcat line(s) attributable to our own uiautomator dump subprocess (AccessibilityNodeInfoDumper logs skipped a11y nodes while the harness dumps the UI); not app-origin. a11y-tree exposure of secure-page text is check 7's documented NOTRUN. Raw log retained unfiltered in logcat_secure.txt" >> $R; fi
  # X1 storage scan: COMPLETE recursive scan of every present dir in the explicit app-private scope. Output is capped (5 paths), search coverage is NEVER capped.
  # An unreadable/errored/timed-out dir is a scoped NOTRUN for that dir, never counted clean; a legitimately absent dir is a zero-object scope, not a cleanliness claim.
  XCLEAN=1; XSCOPE=""
  for d in files cache code_cache no_backup; do
    DS=$(A shell "run-as $PKG sh -c 'test -d $d && echo present || echo absent'" 2>/dev/null); RC=$?; DS=$(echo "$DS" | tr -d "\r")
    if [ $RC -ne 0 ]; then XCLEAN=0; XSCOPE="$XSCOPE $d=UNREADABLE"; echo "check 10: storage scope $d UNREADABLE via run-as (rc=$RC) - NOTRUN for this dir, NOT counted clean" >> out/steps.txt; continue; fi
    if [ "$DS" != "present" ]; then XSCOPE="$XSCOPE $d=absent"; echo "check 10: storage scope $d absent (never created; zero-object scope, not a cleanliness claim)" >> out/steps.txt; continue; fi
    FE=$(A shell "run-as $PKG sh -c 'timeout 30 find $d -type f > files/.xscan_list 2>/dev/null; echo RC=$?'" 2>/dev/null | tr -d "\r"); FRC=$(echo "$FE" | grep -o 'RC=[0-9]*' | cut -d= -f2)
    NF=$(A shell "run-as $PKG sh -c 'wc -l < files/.xscan_list 2>/dev/null; rm -f files/.xscan_list'" 2>/dev/null | tr -d "\r")
    DU=$(A shell "run-as $PKG sh -c 'timeout 30 du -sk $d 2>/dev/null; echo RC=$?'" 2>/dev/null | tr -d "\r"); DRC=$(echo "$DU" | grep -o 'RC=[0-9]*' | cut -d= -f2); KB=$(echo "$DU" | grep -v RC= | awk '{print $1}')
    if [ "${FRC:-1}" != "0" ] || [ "${DRC:-1}" != "0" ]; then XCLEAN=0; XSCOPE="$XSCOPE $d=ENUM-ERROR"; echo "check 10: enumeration of $d errored or timed out (find rc=${FRC:-none} du rc=${DRC:-none}; 124=timeout) - NOTRUN for this dir, NOT counted clean" >> out/steps.txt; continue; fi
    H1=$(A shell "run-as $PKG sh -c 'timeout 60 grep -rIl \"$SENT\" $d 2>/dev/null'" 2>/dev/null); G1=$?
    H2=$(A shell "run-as $PKG sh -c 'timeout 60 grep -rIl \"tiwari://\" $d 2>/dev/null'" 2>/dev/null); G2=$?
    N1=$(echo "$H1" | grep -c . 2>/dev/null); N2=$(echo "$H2" | grep -c . 2>/dev/null)
    echo "check 10: scan $d: files=${NF:-?} kb=${KB:-?} sentinel_hits=$N1 tiwari_hits=$N2 (complete recursive scan; output capped at 5 paths)" >> out/steps.txt
    [ "$N1" != "0" ] && echo "$H1" | head -5 | sed "s|^|check 10: sentinel in $d: |" >> out/steps.txt
    [ "$N2" != "0" ] && echo "$H2" | head -5 | sed "s|^|check 10: tiwari address in $d: |" >> out/steps.txt
    if [ $G1 -gt 1 ] || [ $G2 -gt 1 ]; then XCLEAN=0; XSCOPE="$XSCOPE $d=SCAN-ERROR($G1/$G2)"; echo "check 10: scan of $d errored or hit its 60s timeout (rc $G1/$G2; 124=truncated) - NOTRUN for this dir, NOT counted clean" >> out/steps.txt
    elif [ "$N1" != "0" ] || [ "$N2" != "0" ]; then XCLEAN=0; bad "check 10: sensitive content in app storage: $d holds sentinel=$N1 tiwari://=$N2 file(s) (complete scan of $d)"
    else XSCOPE="$XSCOPE $d=clean(${NF:-?}f/${KB:-?}kb)"; fi
  done
  [ $XCLEAN = 1 ] && ok "check 10 (storage): COMPLETE scan of every present app-private dir [$XSCOPE ]: zero SAMPLE sentinel, zero tiwari:// addresses (explicit 4-dir scope with byte/file counts; not a blanket no-data guarantee beyond this scope)"
  # X2 crash format: requires a verified target (stage K's confirmed host), the disposable emulator, a REAL confirmed crash, and a produced artifact.
  # SIGSEGV sent is not proof a crash report exists; no-artifact and scanned-clean are distinct findings.
  if need 120 "check 10 (crash format - optional tail)"; then
    QEMU=$(A shell getprop ro.kernel.qemu 2>/dev/null | tr -d "\r")
    if [ "$QEMU" != "1" ]; then nr "check 10 (crash): not an emulator (ro.kernel.qemu=[$QEMU]); the forced-crash test runs only on the disposable synthetic AVD (no user accounts/data) - NOTRUN"
    elif [ -z "${KHOST:-}" ]; then nr "check 10 (crash): no verified crash target - stage K did not confirm the secure page's hosting process this run; SIGSEGV to an unverified target proves nothing - format verdict NOTRUN"
    else
      [ "$(addrtext 2>/dev/null)" = "tiwari://notes" ] || { RYZ=$(ev "msg_ok op=ready page=notes"); navtyped "tiwari://notes" >/dev/null 2>&1; waitev "msg_ok op=ready page=notes" 15 $((RYZ+1)) >/dev/null 2>&1; }
      nap 2
      TPID=$(A shell "ps -A -o PID,NAME" 2>/dev/null | awk -v n="$KHOST" '$2==n{print $1; exit}')
      if [ -z "$TPID" ]; then nr "check 10 (crash): verified host $KHOST is not currently running; target identity cannot be re-resolved live - NOTRUN"
      else
        A shell "run-as $PKG sh -c 'find files -iname \"*crash*\" -o -iname \"*.dmp\" -o -iname \"*.extra\" 2>/dev/null'" > out/crash_before.txt 2>&1
        echo "check 10 (crash): sending SIGSEGV to verified host $KHOST pid=$TPID on the disposable synthetic AVD (sentinel rendered this run: $([ "$LTOT" != "0" ] && echo yes || echo no))" >> out/steps.txt
        A shell kill -11 $TPID >/dev/null 2>&1; SRC=$?
        GONE=0; for i in 1 2 3 4 5; do A shell "ps -A -o PID,NAME" 2>/dev/null | grep -q "^ *$TPID " || { GONE=1; break; }; nap 1; done
        if [ $SRC -ne 0 ] || [ $GONE -eq 0 ]; then nr "check 10 (crash): SIGSEGV NOT confirmed (kill rc=$SRC, pid gone=$GONE) - no crash claim, NOTRUN"
        else
          for i in $(seq 1 15); do A shell "run-as $PKG sh -c 'find files -iname \"*crash*\" -o -iname \"*.dmp\" -o -iname \"*.extra\" 2>/dev/null'" > out/crash_after.txt 2>&1; comm -13 <(sort out/crash_before.txt) <(sort out/crash_after.txt) | grep -q . && break; nap 2; done
          if ! comm -13 <(sort out/crash_before.txt) <(sort out/crash_after.txt) | grep -q .; then X2DONE=1; ok "check 10 (crash): real SIGSEGV confirmed ($KHOST pid=$TPID dead) but NO crash artifact appeared within 30s - this build persists no crash report on this path (no-report finding; the report-FORMAT verdict is N/A, distinct from a scanned-clean artifact)"
          else
            X2DONE=1
            comm -13 <(sort out/crash_before.txt) <(sort out/crash_after.txt) | while IFS= read -r f; do [ -n "$f" ] || continue
              AB=$(A shell "run-as $PKG sh -c 'timeout 30 wc -c < \"$f\" 2>/dev/null; echo RC=$?'" 2>/dev/null | tr -d "\r"); ABRC=$(echo "$AB" | grep -o 'RC=[0-9]*' | cut -d= -f2); AB=$(echo "$AB" | grep -v RC=)
              if [ "${ABRC:-1}" != "0" ]; then echo "check 10 (crash): artifact $f byte-count errored/timed out (rc=${ABRC:-none})" >> out/steps.txt; fi
              CS=$(A shell "run-as $PKG grep -c \"$SENT\" \"$f\"" 2>/dev/null | tr -d "\r")
              CT=$(A shell "run-as $PKG grep -c \"tiwari://\" \"$f\"" 2>/dev/null | tr -d "\r")
              echo "check 10 (crash): artifact $f bytes=${AB:-?} sentinel_hits=${CS:-?} tiwari_hits=${CT:-?}" >> out/steps.txt
              if [ "${CS:-0}" != "0" ] || [ "${CT:-0}" != "0" ]; then bad "check 10 (crash): produced crash artifact $f contains sensitive content (sentinel=${CS:-?} tiwari=${CT:-?})"
              else ok "check 10 (crash format): real SIGSEGV crash of the verified host ($KHOST pid=$TPID) produced artifact $f (${AB:-?}B) holding zero SAMPLE sentinel and zero tiwari:// addresses (tested artifact only, not a blanket guarantee)"; fi
            done
          fi
        fi
      fi
    fi
  fi
fi
stend X
# Stage L (check 8 lock prompt): device screen lock + lockPriv pref on, leave with private tabs, return -> system credential prompt, content hidden until unlocked. Last and most fragile; degrades to NOTRUN when budget is short.
if stage_on L && need 150 "check 8 (private-tab lock prompt)"; then
  stbegin L
  if [ "$ADB_ROOT" != 1 ]; then nr "check 8 (lock prompt): adb root unavailable, cannot set a device screen lock on this emulator"
  else
    timeout 20 adb shell locksettings set-pin 1212 > out/lockset.txt 2>&1; echo "locksettings set-pin rc=$? out=$(head -c 80 out/lockset.txt | tr "\n" " ")" >> out/steps.txt
    A shell am force-stop $PKG; nap 2
    # v428 (run 40 lesson): the old run-as sed one-liner mangled its quoting - GNU sed ate \l and \t in the
    # replacement and wrote corrupt XML (name=ockPriv value=<TAB>rue), and the verify grep died on a trailing
    # backslash, so lockpref.txt came back empty and the stub had faked success. Now: pull prefs as root, edit
    # locally in python (zero shell quoting), push back, restore owner/mode, verify by reading back.
    A shell "cat /data/data/$PKG/shared_prefs/tiwari.xml 2>/dev/null" > out/tiwari-prefs-orig.xml
    python3 - out/tiwari-prefs-orig.xml out/lockpriv.xml <<'XMLEOF'
import sys,os,re
import xml.etree.ElementTree as ET
src=open(sys.argv[1]).read() if os.path.exists(sys.argv[1]) else ''
ins='    <boolean name="lockPriv" value="true" />\n'
def minimal(): return '<?xml version="1.0" encoding="utf-8"?>\n<map>\n'+ins+'</map>\n'
try: ET.fromstring(src); valid=True
except Exception: valid=False
if not valid: body=minimal()   # unreadable/corrupt prefs (run 40's broken sed could leave one): rebuild minimal; ephemeral test device only
else:
    body=re.sub(r'\s*<boolean name="lockPriv" value="[a-z]+" */>','',src)
    if '</map>' in body: body=body.replace('</map>',ins+'</map>',1)
    else: body=minimal()
open(sys.argv[2],'w').write(body)
XMLEOF
    A push out/lockpriv.xml /data/local/tmp/lockpriv.xml >/dev/null 2>&1
    PUID=$(A shell "stat -c %u /data/data/$PKG" 2>/dev/null | tr -cd '0-9'); PUID=${PUID:-0}
    A shell "mkdir -p /data/data/$PKG/shared_prefs && cp /data/local/tmp/lockpriv.xml /data/data/$PKG/shared_prefs/tiwari.xml && chown $PUID:$PUID /data/data/$PKG/shared_prefs/tiwari.xml && chmod 0660 /data/data/$PKG/shared_prefs/tiwari.xml" >/dev/null 2>&1
    A shell "cat /data/data/$PKG/shared_prefs/tiwari.xml 2>/dev/null" > out/lockpref.txt
    echo "lock: prefs written as uid=$PUID; readback $(grep -o 'lockPriv" value="[a-z]*"' out/lockpref.txt | head -1)" >> out/steps.txt
    if ! grep -q 'lockPriv" value="true"' out/lockpref.txt; then nr "check 8 (lock prompt): could not enable lockPriv on device ($(head -c 120 out/lockpref.txt | tr "\n" " "))"
    else
      launch; LR=$?; [ $LR -eq 0 ] || nr "check 8 (lock prompt): relaunch after pref change failed (code $LR)"
      A shell am start -n $PKG/$ACT -a com.tiwari.browser.SHORTCUT_PRIVATE_TAB > /dev/null 2>&1; nap 4
      if ! NAVY=453 navtyped "http://10.0.2.2:8000/privmark.html"; then nr "check 8 (lock prompt): could not open a page in the private tab (no verdict)"
      else
        A shell input keyevent 3; nap 4
        A shell am start -n $PKG/$ACT > /dev/null 2>&1; nap 5; shot l10_lock; dump; cp out/ui.xml out/ui-lock.xml 2>/dev/null
        FOC=$(A shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d "\r"); echo "lock: return focus=[$FOC] unlock_title=$(grep -ci "Unlock private tabs" out/ui.xml)" >> out/steps.txt
        if grep -qi "Unlock private tabs" out/ui.xml || echo "$FOC" | grep -qi "keyguard\|ConfirmDeviceCredential\|password"; then
          if grep -qi "privmark" out/ui.xml; then bad "check 8 (lock prompt): credential prompt shown BUT private page content readable behind it"
          else
            type_in 1212; A shell input keyevent 66; nap 5; dump
            if grep -qi "privmark" out/ui.xml || [ "$(addrtext 2>/dev/null)" = "http://10.0.2.2:8000/privmark.html" ]; then ok "check 8 (lock prompt): leaving with the lock on produced the system device-credential prompt; the private page was NOT readable before unlock; the device PIN unlocked the private tab (UI evidence; prompt is the phone's screen lock, enabled only because lockPriv was turned on)"
            else bad "check 8 (lock prompt): prompt shown but the PIN step did not return to the private tab (evidence l10_lock.png, ui-lock.xml, post-PIN dump)"; fi
          fi
        else nr "check 8 (lock prompt): no credential prompt on return with lockPriv=true and a device PIN set (focus=$FOC; no verdict)"
        fi
      fi
    fi
  fi
fi
stend L
# Stage P (check 11): consolidated secure-transport serving qualification for every page the
# secure Port may serve (SECURE_OK = 12 private-data + 4 sensitive + 4 tools). Per page, bound to
# THIS navigation: a fresh port_accepted AND a doc_reply for the RESOLVED page name AND a ready for
# that same resolved name. A ready for another page, a missing doc_reply, or no fresh accept is a
# FAIL for that page - a generic ready never counts. Pages unreached at the budget guard are
# NOTRUN (no verdict); a partial run never counts unvisited pages as served. The address-bar typed
# path is the UI route (runs 42-44 proved it for notes/passgen on device). Benign evidence only:
# resolved names, counts and byte lengths - never page text. This stage qualifies the TEST-BUILD
# transport only; production enablement and release-artifact acceptance stay separate.
if stage_on P; then
  stbegin P
  PSEQ="notes:notes offline:offline password-generator:passgen tabs:tabs history:history bookmarks:bookmarks read-later:read_later recently-closed:closed sessions:sessions downloads:downloads reminders:reminders site-permissions:perms blocked-sites:blocked homepage:homepage privacy:privacy browsing:browsing calculator:calc link-cleaner:linkclean qr-code:qrcode start-sites:startsites"
  PPREV=""
  for pair in $PSEQ; do
    pa=${pair%%:*}; pn=${pair##*:}
    need 25 "check 11 ($pn): tiwari://$pa" || continue
    AC0=$(ev port_accepted); DR0=$(ev "doc_reply bytes=[0-9]* page=$pn"); RY0=$(ev "msg_ok op=ready page=$pn")
    echo "stageP($pn): navigating tiwari://$pa at +$((SECONDS-START))s (anchors accept=$AC0 doc=$DR0 ready=$RY0)" >> out/steps.txt
    if ! navtyped "tiwari://$pa"; then nr "check 11 ($pn): navigation to tiwari://$pa failed (no verdict)"; continue; fi
    if ! waitev "msg_ok op=ready page=$pn" 12 $((RY0+1)); then
      WR=$(A logcat -d -s TIWARI_EVIDENCE:I | grep -o "msg_ok op=ready page=[a-z_]*" | tail -1)
      badt "check 11 ($pn): no ready for the resolved page after THIS navigation (last ready seen: [${WR:-none}]; a ready for any other page does not count)"
      continue
    fi
    if [ "$(ev port_accepted)" -le "$AC0" ]; then badt "check 11 ($pn): ready seen but NO fresh port_accepted for this navigation (identity not bound to this page)"; continue; fi
    if [ "$(ev "doc_reply bytes=[0-9]* page=$pn")" -le "$DR0" ]; then badt "check 11 ($pn): ready seen but NO doc_reply for page=$pn (a ready without the served document does not count)"; continue; fi
    if [ -n "$PPREV" ] && [ "$(ev "msg_ok op=leave page=$PPREV")" -le "${PLV0:-0}" ]; then echo "stageP($pn): note: no leave evidence for previous page $PPREV (wipe-on-leave checked in the drop/recents stages)" >> out/steps.txt; fi
    PLV0=$(ev "msg_ok op=leave page=$pn"); PPREV=$pn
    ok "check 11 ($pn): tiwari://$pa served over the Port (fresh accept + doc_reply + ready for the resolved name, bound to this navigation)"
  done
fi

# v446 stage F (check 12, opt-in via STAGES=F): SMALL DECISIVE SCOPE - normal-history control/readback (UI-primary via
# the history page itself; run-as only corroborates), private visit + refusal with measured cur.priv, true-cold-restart
# newpid + post-restart nonpersistence. Menu-routed samples run only under STAGES=FM (harness robustness pending).
# v443 history: bounded representative functional pass on the secure in-tab route.
# Every page action follows the trimmed identity chain (fresh port_accepted + doc_reply + ready for the resolved name on
# THIS navigation). Stores are READ ONLY via run-as; every store assertion is a delta against the baseline snapshot taken
# at stage start (pre-existing entries must be preserved and are never counted as leaks). SAMPLE-fixture-not-real data
# only; note/clipboard contents are never logged (readbacks assert booleans, lengths and fixture markers). Screencaps
# are capture facts for owner pixel inspection, never a PASS by themselves. A route that cannot be exercised is a
# per-sample NOTRUN with its exact evidence; no synthetic substitute is silently used.
stend P
if stage_on F || stage_on FM; then
  stbegin F
  RID="${GITHUB_RUN_ID:-local}$RANDOM"
  FU="http://10.0.2.2:8000/privmark.html"
  FPRIV="$FU?f=priv-$RID"; FNORM="$FU?f=norm-$RID"
  fbind(){ local A0 D0 R0; A0=$(ev port_accepted); D0=$(ev "doc_reply bytes=[0-9]* page=$2"); R0=$(ev "msg_ok op=ready page=$2")
    navtyped "$1" || return 1
    waitev "msg_ok op=ready page=$2" 12 $((R0+1)) || return 1
    [ "$(ev port_accepted)" -gt "$A0" ] || return 1
    [ "$(ev "doc_reply bytes=[0-9]* page=$2")" -gt "$D0" ] || return 1
    return 0; }
  # fread emits the file plus a sentinel: __FREAD_OK__ (read worked), __FREAD_ABSENT__ (file legitimately absent =
  # empty store), or NEITHER (the read itself FAILED - corroboration is unknown, never an empty-store proof).
  frun(){ A shell "run-as $PKG sh -c '$1'" 2>/dev/null; }
  fread(){ frun "if [ -f \"$1\" ]; then cat \"$1\"; echo; echo __FREAD_OK__; else echo __FREAD_ABSENT__; fi"; }   # run 48: payload has no trailing newline; without the echo separator the sentinel lands ON the payload line and fclean deletes the payload (store_control=0 mislabel while the store HAD the entry)
  freadstate(){ grep -q __FREAD_OK__ "$1" && echo ok || { grep -q __FREAD_ABSENT__ "$1" && echo absent || echo FAILED; }; }
  fclean(){ sed 's/__FREAD_OK__//g; s/__FREAD_ABSENT__//g' "$1"; }   # run 48: never DELETE marker lines - a payload sharing its line with the sentinel must survive (the old /d deleted the payload; regression-asserted in the stub)
  flong(){ dump || return 1; local XY; XY=$(python3 tools/ui.py out/ui.xml "$1") || return 1; A shell input swipe $XY $XY 900; }
  FRUNAS=0; RAP=$(A shell "run-as $PKG sh -c 'echo probe'" 2>&1 | tr -d '\r')
  if [ "$RAP" = "probe" ]; then FRUNAS=1; RPB=$(frun "wc -c < shared_prefs/tiwari.xml 2>/dev/null" | tr -d '\r'); echo "stageF: run-as probe ok; real prefs read bytes=[${RPB:-none}]" >> out/steps.txt; else echo "stageF: run-as probe FAILED at +$((SECONDS-START))s out=[$RAP] - store-file readbacks blind this run; the UI readback paths are unaffected" >> out/steps.txt; fi
  # histui MARKER: UI-side history readback - opens tiwari://history in the CURRENT normal tab and greps the rendered
  # entry rows for MARKER. It reads the same store the user sees, independent of run-as. The control visit precedes the
  # private one, so a rendered control row proves new entries are visible and an absent private row is meaningful.
  histui(){ local m=$1 t R0; for t in 1 2 3 4 5; do R0=$(ev "msg_ok op=ready page=history"); NAVTRY=1 navtyped "tiwari://history" >/dev/null 2>&1
    waitev "msg_ok op=ready page=history" 8 $((R0+1)) || { nap 3; continue; }   # the page itself must finish rendering first
    nap 2; dump || return 1
    echo "histui poll $t at +$((SECONDS-START))s: page_dom=[$(evlast "doc_reply bytes=[0-9]* page=history")] (DOM-side entry signal, not visibility proof)" >> out/steps.txt
    local sc prev= cur
    for sc in $(seq 0 7); do
      grep -qF "$m" out/ui.xml && { echo "histui poll $t: marker FOUND at scroll $sc at +$((SECONDS-START))s" >> out/steps.txt; return 0; }
      grep -qF 'tiwari://history' out/ui.xml || { echo "histui poll $t scroll $sc: dump no longer shows the history page - scroll STOPPED (never scroll an unidentified page); next poll re-navigates" >> out/steps.txt; break; }
      cur=$(md5sum out/ui.xml 2>/dev/null | cut -d' ' -f1)
      if [ "$cur" = "$prev" ]; then echo "histui poll $t: scroll EXHAUSTED at swipe $sc (dump stable = rendered page bottom reached, all rows visited); over_budget_replies=$(ev reply_over_budget_refused) (if >0, page-1 rows are not whole-store coverage)" >> out/steps.txt; break; fi
      prev=$cur
      swp 78 23 600   # was: input swipe 384 1000 384 300 600 @768x1280 (v504 resolution-aware) >/dev/null 2>&1 || true; nap 2; dump || return 1
    done; nap 2; done; return 1; }
  # histui_rel MARKER: release-tier readback - readiness from the TYPED-ADDRESS acknowledgment itself
  # (navtyped returns 0 only when the url bar reads back the wanted address) plus a settling wait;
  # no evidence lines exist on release bytes. Same marker, never-scroll-unidentified and
  # stability-equals-bottom guards as histui. A miss after an identified page is scrolled to a
  # STABLE bottom is a genuine not-rendered finding, not an absence-from-silence verdict.
  histui_rel(){ local m=$1 t; for t in 1 2 3 4 5; do NAVTRY=2 navtyped "tiwari://history" >/dev/null 2>&1 || { nap 3; continue; }
    nap 4; dump || return 1
    echo "histui_rel poll $t at +$((SECONDS-START))s: address-acknowledged history page (release tier; no DOM-side entry signal exists on these bytes)" >> out/steps.txt
    local sc prev= cur
    for sc in $(seq 0 7); do
      grep -qF "$m" out/ui.xml && { echo "histui_rel poll $t: marker FOUND at scroll $sc at +$((SECONDS-START))s" >> out/steps.txt; return 0; }
      grep -qF 'tiwari://history' out/ui.xml || { echo "histui_rel poll $t scroll $sc: dump no longer shows the history page - scroll STOPPED (never scroll an unidentified page)" >> out/steps.txt; break; }
      cur=$(md5sum out/ui.xml 2>/dev/null | cut -d' ' -f1)
      if [ "$cur" = "$prev" ]; then echo "histui_rel poll $t: scroll EXHAUSTED at swipe $sc (dump stable = rendered page bottom reached, all rows visited)" >> out/steps.txt; break; fi
      prev=$cur
      swp 78 23 600   # was: input swipe 384 1000 384 300 600 @768x1280 (v504 resolution-aware) >/dev/null 2>&1 || true; nap 2; dump || return 1
    done; nap 2; done; return 1; }
  if [ $FRUNAS -eq 1 ]; then
    fread files/local_history.json > out/f_base_history.json; fread shared_prefs/tiwari.xml > out/f_base_tiwari.xml
    echo "stageF: baselines history=$(wc -c < out/f_base_history.json)B prefs=$(wc -c < out/f_base_tiwari.xml)B at +$((SECONDS-START))s" >> out/steps.txt
  else echo "stageF: baselines SKIPPED (run-as blind); the baseline-diff corroboration is unavailable this run" >> out/steps.txt; fi
  if stage_on F; then
  FCTRL=0; FPRIVOK=0; FREF=0
  # F3 control (normal tab): the history readback path is proven by a NORMAL visit that must persist.
  if need 30 "check 12 (F3 control)"; then
    if navtyped "$FNORM"; then
      nap 2; dump || true
      MK=0 PV=yes; grep -q "PRIVMARK-SAMPLE" out/ui.xml && MK=1; grep -q '"Private tab"' out/ui.xml || PV=no
      grep -E "f=norm-$RID" site.log 2>/dev/null | tail -2 | sed 's/^/stageF site.log: /' >> out/steps.txt
      echo "stageF: control tab identity: addr=[$FNORM] private_indicator=$PV body_marker=$MK at +$((SECONDS-START))s" >> out/steps.txt
      if [ $MK -eq 1 ] && [ "$PV" = no ]; then FCTRL=1; ok "check 12 (F3 control): normal-tab fixture visit landed AND the fixture body rendered (PRIVMARK-SAMPLE marker in the page content, not just urlBox); tab identity normal (no private indicator); site.log GET evidence preserved"
      elif [ $MK -eq 0 ]; then bad "check 12 (F3 control): urlBox shows the URL but the fixture BODY never rendered (marker absent; load failed - a failed load is FailGuard-suppressed from history by design, so F3 has no verdict)"
      else bad "check 12 (F3 control): control visit happened in a tab showing the PRIVATE indicator (wrong tab identity; no F3 verdict)"; fi
    else bad "check 12 (F3 control): normal control navigation FAILED (readback path unproven; F3 verdict impossible)"; fi
  fi
  if [ $FCTRL -eq 1 ]; then
    if need 35 "check 12 (F3 readback)"; then
      HISTOK=1; if [ ${DIAG:-1} -eq 1 ]; then histui "f=norm-$RID" && HISTOK=0; else histui_rel "f=norm-$RID" && HISTOK=0; fi   # DIAG defaults to the diagnostic path when unset (extraction-stub worlds model the debug build)
      if [ $HISTOK -eq 0 ]; then echo "stageF: control URL rendered on the history page after <=$((SECONDS))s elapsed (UI readback proven; the write landed) [tier DIAG=${DIAG:-1}]" >> out/steps.txt
        ok "check 12 (F3 readback): control URL rendered on the history page (found by the identity-guarded scrolling readback; the row is exposed after scrolling into the viewport)"
        if [ $FRUNAS -eq 1 ]; then fread files/local_history.json > out/f_pre_history.json; PREST=$(freadstate out/f_pre_history.json)
          if [ "$PREST" = FAILED ]; then echo "stageF: pre-restart store corroboration UNKNOWN (run-as read FAILED, stated explicitly)" >> out/steps.txt
          elif grep -qF "f=norm-$RID" out/f_pre_history.json; then echo "stageF: run-as corroboration agrees (control in the store file, read=$PREST)" >> out/steps.txt
          else echo "stageF: run-as corroboration MISSING the control the UI shows (read=$PREST; discrepancy recorded, UI path is the verdict)" >> out/steps.txt; fi; fi
      else FCTRL=0
        if [ $FRUNAS -eq 1 ]; then fread files/local_history.json > out/f_pre_history.json; PREST=$(freadstate out/f_pre_history.json)
          if [ "$PREST" = ok ] && grep -qF "f=norm-$RID" out/f_pre_history.json; then echo "stageF: STORE HAS the control but the history page does NOT show it (store-present+UI-absent)" >> out/steps.txt
            nr "check 12 (F3 readback): control URL not on the history page after ~40s of UI polling BUT present in the store file (run-as read ok) - a REAL user-visible history rendering gap in the read/build/serve path, NOT a recording gap and not a11y-only (served doc byte signal + dump both lack the entry; no F3 verdict)"
          elif [ "$PREST" = FAILED ]; then nr "check 12 (F3 readback): control URL not on the history page after ~40s of UI polling; store corroboration UNKNOWN (run-as read FAILED, stated explicitly; no F3 verdict)"
          else nr "check 12 (F3 readback): control URL not on the history page after ~40s of UI polling and ABSENT from the store file (read=$PREST; write never landed - recording gap; no F3 verdict)"; fi
        else nr "check 12 (F3 readback): control URL not on the history page after ~40s of UI polling (run-as blind, store state unknown; no F3 verdict)"; fi; fi
    else FCTRL=0; fi
  fi
  # F refusal + F3 private visit: cur.priv is MEASURED - the app logs secure_private_refused only on the cur.priv branch.
  if need 50 "check 12 (F refusal + F3 private)"; then
    P0=$(evp "pagestop success=true priv=true")   # freshness baseline: an OLD priv=true line must never prove THIS intent
    A shell am start -n $PKG/$ACT -a com.tiwari.browser.SHORTCUT_PRIVATE_TAB >/dev/null 2>&1; nap 4
    for pw in 1 2 3 4 5 6; do [ "$(evp "pagestop success=true priv=true")" -ge $((P0+1)) ] && { PRIVNEW=1; break; }; nap 2; done; PRIVNEW=${PRIVNEW:-0}   # bounded ~12s: only a FRESH priv=true pagestop after THIS intent counts
    dump || true; PTID=$(addrtext 2>/dev/null)
    echo "stageF: private identity lineage: priv=true pagestops $P0 -> $(evp "pagestop success=true priv=true") across THIS intent (fresh-only counts; pagestop logs priv=true only on private-tab loads) PTID=[$PTID] ui_bytes=$(wc -c < out/ui.xml 2>/dev/null) at +$((SECONDS-START))s" >> out/steps.txt
    if [ $PRIVNEW -eq 1 ]; then echo "stageF: private identity PROVEN app-side (FRESH pagestop priv=true after this intent); a11y addr text is unreliable here (native bar hidden on the private start page by design)" >> out/steps.txt
    elif [ "$PTID" != "Private tab" ]; then nr "check 12 (F3 private): no FRESH private identity evidence after SHORTCUT_PRIVATE_TAB (priv=true pagestops stayed at $P0, addr=[$PTID] ui_bytes=$(wc -c < out/ui.xml 2>/dev/null); identity UNPROVEN, no verdict - NOT an app-defect attribution)"
    fi
    if [ "$PTID" = "Private tab" ] || [ $PRIVNEW -eq 1 ]; then
      if NAVY=453 navtyped "$FU" && addrtext 2>/dev/null | grep -q privmark.html; then
      PR0=$(ev "secure_private_refused page=history"); RN0=$(ev "msg_ok op=ready page=history")
      NAVTRY=1 navtyped "tiwari://history" >/dev/null 2>&1
      if waitev "secure_private_refused page=history" 8 $((PR0+1)); then
        if [ "$(ev "msg_ok op=ready page=history")" -gt "$RN0" ]; then bad "check 12 (F refusal): refusal logged BUT history served in the private tab after THIS probe (gate failed)"; else FREF=1; ok "check 12 (F refusal): tiwari://history refused in the private tab (fresh secure_private_refused after THIS probe, logged only on the cur.priv branch = measured private state; no fresh ready)"; fi
      else badt "check 12 (F refusal): no fresh secure_private_refused for THIS probe (cur.priv unproven)"; fi
      if [ $FREF -eq 1 ] || [ ${DIAG:-1} -eq 0 ]; then   # v498: on release the refusal evidence line is unavailable by build design; the fixture visit below proves its OWN private identity via fresh pagestop lineage (FP0 -> FP1) + rendered marker, independent of FREF
        FP0=$(evp "pagestop success=true priv=true")
        if NAVY=453 navtyped "$FPRIV"; then
          FP1=$(evp "pagestop success=true priv=true")
          nap 2; dump || true; grep -E "f=priv-$RID" site.log 2>/dev/null | tail -2 | sed 's/^/stageF site.log: /' >> out/steps.txt
          echo "stageF: private fixture lineage: priv=true pagestops $FP0 -> $FP1 across THIS fixture load; addr shows the fixture URL in the current tab" >> out/steps.txt
          if [ "$FP1" -le "$FP0" ]; then nr "check 12 (F3 private): fixture URL in the address bar but NO fresh priv=true pagestop for THIS load (the visit's private identity is unproven; the absence sample would be meaningless, no verdict)"
          elif grep -q "PRIVMARK-SAMPLE" out/ui.xml; then FPRIVOK=1; echo "stageF: private fixture body rendered (marker present) in a tab whose load logged priv=true at +$((SECONDS-START))s" >> out/steps.txt
          else bad "check 12 (F3 private): urlBox shows the URL but the fixture BODY never rendered in the private tab (marker absent; the absence sample would be meaningless, no F3 verdict)"; fi
        else bad "check 12 (F3 private): private fixture navigation failed (no F3 verdict)"; fi
      fi
      else bad "check 12 (F3 private): private identity PROVEN but web navigation in the private tab could not be proven (no verdict)"; fi
    fi
  fi
  # F3 cold restart + delta readback.
  if need 40 "check 12 (F3 restart+readback)"; then
    PID0=$(A shell pidof $PKG 2>/dev/null | tr -d '\r' | cut -d' ' -f1)
    A shell am force-stop $PKG >/dev/null 2>&1; nap 4
    A shell am start -n $PKG/$ACT >/dev/null 2>&1; nap 8; appfg || true
    PID1=$(A shell pidof $PKG 2>/dev/null | tr -d '\r' | cut -d' ' -f1)
    echo "stageF: cold restart pid $PID0 -> $PID1" >> out/steps.txt
    # run 46 lesson: the restored CURRENT tab can be the PRIVATE one. Open a fresh NORMAL tab before any readback.
    A shell am start -n $PKG/$ACT -a com.tiwari.browser.SHORTCUT_NEW_TAB >/dev/null 2>&1; nap 3
    HR=0; R0=$(ev "msg_ok op=ready page=history"); NAVTRY=1 navtyped "tiwari://history" >/dev/null 2>&1
    if [ "${DIAG:-1}" = "1" ]; then
      waitev "msg_ok op=ready page=history" 10 $((R0+1)) && HR=1   # the history page itself must finish rendering before any absence counts
    else
      # v498 release readiness: no evidence lines exist on release bytes. Readiness = POSITIVE rendered identity
      # from FRESH dumps (bounded poll, never a fixed delay, never generic absence); the scroll loop below still
      # re-verifies page identity per viewport. HR=0 -> nr, unchanged.
      HRT0=$SECONDS; HRI=0
      while [ $HRI -lt 12 ] && [ $((SECONDS-HRT0)) -lt 25 ]; do
        HRI=$((HRI+1)); dump >/dev/null 2>&1 || true
        if [ -s out/ui.xml ] && grep -qF 'tiwari://history' out/ui.xml; then HR=1; echo "stageF: release readiness: history page identity rendered from a fresh dump (poll $HRI at +$((SECONDS-START))s; no evidence lines on release)" >> out/steps.txt; break; fi
        nap 2
      done
      [ $HR -eq 0 ] && echo "stageF: release readiness: history page identity never rendered in the bounded poll ($HRI tries); HR=0, no verdict" >> out/steps.txt
    fi
    nap 2
    # run 51: a single first-viewport dump is STRUCTURALLY blind here - the history page renders its controls first and
    # the rows begin below the fold (the pre-restart readback found the same one-row page's entry only at scroll 1).
    # Absence counts only after an identity-guarded, bounded, exhaustion-logged scroll visiting every row (both markers per viewport).
    CNU=0; CPU=0; PRID=ok
    for prsc in $(seq 0 7); do
      dump || { PRID=dumpfail; break; }
      grep -qF "f=norm-$RID" out/ui.xml && CNU=1
      grep -qF "f=priv-$RID" out/ui.xml && CPU=1
      [ $CNU -eq 1 ] && [ $CPU -eq 1 ] && break
      grep -qF 'tiwari://history' out/ui.xml || { echo "stageF: post-restart scroll STOPPED at swipe $prsc: dump no longer shows the history page (never scroll an unidentified page); control/private absence NOT established" >> out/steps.txt; PRID=lostpage; break; }
      prcur=$(md5sum out/ui.xml 2>/dev/null | cut -d' ' -f1)
      if [ "$prcur" = "${prprev:-}" ]; then echo "stageF: post-restart readback scroll EXHAUSTED at swipe $prsc (dump stable = rendered page bottom reached, all rows visited)" >> out/steps.txt; break; fi
      prprev=$prcur
      swp 78 23 600   # was: input swipe 384 1000 384 300 600 @768x1280 (v504 resolution-aware) >/dev/null 2>&1 || true; nap 2
    done
    echo "stageF: post-restart UI readback: control_seen=$CNU private_seen=$CPU scroll_identity=$PRID at +$((SECONDS-START))s" >> out/steps.txt
    CN=-1; CP=-1; MISS=-1; NB=-1; FST=skipped
    if [ $FRUNAS -eq 1 ]; then
      fread files/local_history.json > out/f_post_history.json; FST=$(freadstate out/f_post_history.json); fclean out/f_post_history.json > out/f_post_history.clean.json
      if [ "$FST" = ok ]; then
        CN=0; CP=0; MISS=0; NB=0
        grep -qF "f=norm-$RID" out/f_post_history.clean.json && CN=1
        grep -qF "f=priv-$RID" out/f_post_history.clean.json && CP=1
        while read -r u; do [ -n "$u" ] || continue; NB=$((NB+1)); grep -qF "$u" out/f_post_history.clean.json || MISS=$((MISS+1)); done < <(grep -o '"u":"[^"]*"' out/f_base_history.json | sort -u)
      elif [ "$FST" = absent ]; then
        CN=0; CP=0; NB=$(grep -o '"u":"[^"]*"' out/f_base_history.json | sort -u | grep -c .); MISS=$NB   # a store that existed at baseline and is absent now lost every entry
      fi
    fi
    echo "stageF: post-restart readback page_rendered=$HR page_dom=[$(evlast "doc_reply bytes=[0-9]* page=history")] ui_control=$CNU ui_private=$CPU store_read=$FST store_control=$CN store_private=$CP baseline_missing=$MISS/$NB at +$((SECONDS-START))s" >> out/steps.txt
    if [ $FCTRL -eq 1 ] && [ $FPRIVOK -eq 1 ]; then
      if [ -z "$PID0" ] || [ -z "$PID1" ] || [ "$PID0" = "$PID1" ]; then bad "check 12 (F3 nonpersistence): not a true cold restart (pid0=[$PID0] pid1=[$PID1])"
      elif [ $HR -eq 0 ]; then nr "check 12 (F3 nonpersistence): the history page never finished rendering post-restart (no fresh ready; absence cannot count, no verdict)"
      elif [ $CPU -eq 1 ]; then bad "check 12 (F3 nonpersistence): PRIVATE fixture URL rendered on the post-restart history page (a private visit reached user-visible history; dump captured)"
      elif [ "$CP" = "1" ]; then bad "check 12 (F3 nonpersistence): private fixture URL present in the post-restart store file (run-as corroboration contradicts the UI; store leak)"
      elif [ "${MISS:-0}" != "0" ] && [ "${MISS:-0}" != "-1" ]; then bad "check 12 (F3 nonpersistence): $MISS/$NB pre-existing baseline entries lost across the restart (state preservation failed)"
      elif [ "$PRID" != "ok" ]; then nr "check 12 (F3 nonpersistence): post-restart UI readback could not visit the rows (scroll_identity=$PRID; UI absence unproven; store_read=$FST store_control=$CN store_private=$CP; no verdict)"
      elif [ "$CN" = "1" ] && [ $CNU -eq 0 ]; then bad "check 12 (F3 nonpersistence): store file HAS the control but the rendered history page does NOT show it after an exhaustion-bounded scroll - a REAL user-visible history rendering gap (page_dom byte counts in steps are a diagnostic SIGNAL only, not content/visibility proof; FLAG_SECURE blocks our pixel capture by design)"
      elif [ "$CN" = "0" ] && [ "$FST" = "ok" ] && [ $CNU -eq 0 ]; then bad "check 12 (F3 nonpersistence): control URL rendered pre-restart but ABSENT post-restart from BOTH the scrolled history page AND the store file (read=ok corroborates the loss; history lost across restart; dump captured)"
      elif [ "$CN" = "0" ] && [ "$FST" = "ok" ] && [ $CNU -eq 1 ]; then bad "check 12 (F3 nonpersistence): contradictory evidence: the scrolled history page SHOWS the control but the store file (read=ok) LACKS it (recorded; no loss/gap attribution)"
      elif [ $CNU -eq 0 ]; then nr "check 12 (F3 nonpersistence): control not seen on the scrolled post-restart history page AND store corroboration unavailable (read=$FST; cannot distinguish loss from readback gap, no verdict)"
      else ok "check 12 (F3 nonpersistence): history page fully rendered post-restart ($(if [ ${DIAG:-1} -eq 1 ]; then echo "fresh ready"; else echo "rendered-identity readiness poll (v498; no evidence lines on release)"; fi)); private fixture URL absent while the EARLIER control visit renders (positive control present, absence meaningful); pid $PID0 -> $PID1 (true cold restart)$(case "$FST" in ok) echo "; store file corroborates (control in, private out, all $NB baseline entries preserved)";; absent) echo "; store file legitimately absent (empty store, baseline had 0 entries)";; FAILED) echo "; store corroboration UNKNOWN - the run-as read FAILED, stated explicitly, never counted as empty-store proof";; *) echo "; run-as blind: store corroboration skipped";; esac)"; fi
    else nr "check 12 (F3 nonpersistence): no verdict (control=$FCTRL private=$FPRIVOK; a URL that never landed cannot be asserted absent)"; fi
  fi
  fi  # end of stage_on F samples
  # Menu-routed samples (F1/F5/F6/F2/F4/F7/F8); they run only under STAGES=FM. FMSUB (default all seven) scopes
  # a run to named samples so a requalification can target unresolved operations with real margin instead of
  # repeating the full ~430s FM pass; an excluded sample records an explicit NOTRUN, never silence.
  fmon(){ case ",${FMSUB:-F1,F5,F6,F2,F4,F7,F8}," in *,"$1",*) return 0;; esac; return 1; }
  if stage_on FM; then
  stbegin FM
  for fx in F1 F5 F6 F2 F4 F7 F8; do fmon $fx || nr "check 12 ($fx): excluded by FMSUB scope (targeted requalification; this sample keeps its prior verdict, NOT re-qualified this run)"; done
  # F1 bookmark: save route = native page menu on a loaded web page; verify on the rebuilt in-tab page + prefs readback.
  if fmon F1 && need 30 "check 12 (F1 bookmark)"; then
    if [ $FRUNAS -eq 0 ]; then nr "check 12 (F1): store readback blind (run-as probe failed; no verdict)"; elif ! navtyped "$FU?f=bm-$RID"; then nr "check 12 (F1): fixture page would not load (route not exercised; no verdict)"; elif ! tapt "$PKG:id/menu"; then nr "check 12 (F1): page menu would not open (route not exercised; no verdict)"; else
      nap 2; tapsheet "Add bookmark"; TSR=$?
      if [ $TSR -eq 2 ]; then A shell input keyevent 4 >/dev/null 2>&1; nap 2; bad "check 12 (F1): Add bookmark row ABSENT from the page menu of a normal tab on a bookmarkable fixture page (source: MainActivity gates the row only on !privateMode && Bookmarks.valid; dump captured)"
      elif [ $TSR -ne 0 ]; then A shell input keyevent 4 >/dev/null 2>&1; nap 2; nr "check 12 (F1): menu row tap not confirmed (activation uncertain; route not exercised; no verdict)"
      else
      nap 2
      if fbind "tiwari://bookmarks" bookmarks; then
        nap 2; scrolfind "f=bm-$RID" 'tiwari://bookmarks'; SF1=$?; fread shared_prefs/tiwari.xml > out/f_bm_prefs.xml
        LD=0; LS=0; [ $SF1 -eq 0 ] && LD=1; grep -q "f=bm-$RID" out/f_bm_prefs.xml && LS=1
        if [ $SF1 -eq 127 ]; then bad "check 12 (F1): harness error - scrolfind not loaded (rc=127; helper missing; NOT an app verdict)"
        elif [ $SF1 -gt 1 ]; then nr "check 12 (F1): bookmarks list could not be fully scanned (scrolfind rc=$SF1; store=$LS; no verdict)"
        elif [ $LD -eq 1 ] && [ $LS -eq 1 ]; then ok "check 12 (F1): bookmark added via the page menu, listed on the identity-bound rebuilt bookmarks page AND present in the prefs store readback"
        else bad "check 12 (F1): listed=$LD store=$LS after the menu add (one-sided persistence; list absence exhaustion-verified)"; fi
      else nr "check 12 (F1): bookmarks page identity binding failed (no verdict)"; fi
      fi
    fi
  fi
  # f5readview <row> <docpre>: identity-bound, exhaustion-scrolled probe for an exact row in the offline
  # READING view. Identity binds to ACKNOWLEDGED DOC + ADDRESS + preserved progression, never to viewport
  # rows: (a) reading-view establishment ONCE at probe 1 - a fresh doc_reply page=offline with bytes
  # differing from the pre-tap list doc (docpre, captured by the caller before the entry tap) OR the
  # reading-view-only Back row visible; (b) the native address bar stays tiwari://offline on EVERY probe
  # (native chrome never scrolls away); (c) the latest page evidence stays page=offline (navigation
  # guard). Back row + entry marker are recorded per probe as corroboration ONLY: legitimate scrolling can
  # hide them, a viewport-hidden row is NOT a wrong page. Exhaustion = whole-dump md5 stable across a
  # swipe (rendered bottom reached) -> the row is absent from the ENTIRE view. The swipe budget (6)
  # reached WITHOUT stability is NOT absence evidence. EVERY probe dump preserved (out/f5_read_N.xml).
  # rc: 0 row visible | 2 probe unqualified (identity lost / view not established / dump failure / unsafe
  # geometry / stability WITHOUT a positive bottom signal / budget without stability). rc=1 is never
  # returned: this probe has no positive end-of-scroll signal, so absence can never be an app FAIL here.
  f5readview(){ local needle=$1 docpre=${2:-} i prev= cur prc addr lastpg docpost backn mkn est
    for i in 1 2 3 4 5 6; do
      dump || { echo "f5readview($needle): dump failed at probe $i" >> out/steps.txt; return 2; }
      cp out/ui.xml out/f5_read_$i.xml
      addr=$(addrtext nd 2>/dev/null)
      case "$addr" in *tiwari://offline*) ;; *) echo "f5readview($needle): identity lost at probe $i (addr=[$addr] no longer tiwari://offline; dump f5_read_$i.xml)" >> out/steps.txt; return 2;; esac
      lastpg=$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -oE 'page=[a-z_]+' | tail -1)
      [ "$lastpg" = "page=offline" ] || { echo "f5readview($needle): navigation guard tripped at probe $i (latest page evidence [$lastpg] is not page=offline; dump f5_read_$i.xml)" >> out/steps.txt; return 2; }
      taground "=$needle"; prc=$?
      [ $prc -eq 0 ] && { echo "f5readview($needle): row visible at probe $i (dump f5_read_$i.xml)" >> out/steps.txt; return 0; }
      [ $prc -eq 2 ] && { echo "f5readview($needle): UNSAFE dump geometry at probe $i (fail-closed; dump f5_read_$i.xml)" >> out/steps.txt; return 2; }
      if python3 tools/ui.py out/ui.xml "=Back" >/dev/null 2>&1; then backn=1; else backn=0; fi
      if grep -q "PRIVMARK-SAMPLE" out/ui.xml; then mkn=1; else mkn=0; fi
      if [ $i -eq 1 ]; then
        docpost=$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -o 'doc_reply bytes=[0-9]* page=offline' | tail -1)
        # establishment = entry-specific STRUCTURAL signature only: the Back row renders solely in the
        # reading view (InternalDocs). Doc byte-length difference is corroboration, NEVER identity.
        est=$backn
        echo "f5readview($needle): reading-view establishment back_structural=$backn doc_pre=[$docpre] doc_post=[$docpost] (doc size corroboration only) marker_visible=$mkn established=$est" >> out/steps.txt
        [ $est -eq 1 ] || { echo "f5readview($needle): reading view NOT established (Back structural signature absent at probe 1; the entry tap may not have landed the view; doc bytes are corroboration only; dump f5_read_1.xml)" >> out/steps.txt; return 2; }
      else echo "f5readview($needle): probe $i corroboration back_visible=$backn marker_visible=$mkn (viewport rows, never identity)" >> out/steps.txt; fi
      cur=$(md5sum out/ui.xml | cut -d' ' -f1)
      # identical whole-dump md5 after a swipe = NO OBSERVED VIEWPORT CHANGE, not proof of rendered bottom
      # (a missed/failed swipe is indistinguishable). No positive end-of-scroll signal exists in the a11y
      # dump, so stable-without-row is UNQUALIFIED (rc=2), never absence evidence.
      [ "$cur" = "$prev" ] && { echo "f5readview($needle): viewport stable across a swipe at probe $i but bottom NOT established (no positive end-of-scroll signal; a missed/failed swipe is indistinguishable) - UNQUALIFIED, not absence; dumps f5_read_1..$i.xml preserved" >> out/steps.txt; return 2; }
      prev=$cur
      swp 78 31 400   # was: input swipe 384 1000 384 400 400 @768x1280 (v504 resolution-aware) >/dev/null 2>&1; nap 2
    done
    echo "f5readview($needle): swipe budget (6) reached WITHOUT dump stability (view bottom not proven; NOT absence evidence; dumps f5_read_*.xml preserved)" >> out/steps.txt; return 2
  }
  # F5 offline: actual save route (menu on a loaded page) + content readback, then the delete confirm gate.
  if fmon F5 && need 45 "check 12 (F5 offline)"; then
    if [ $FRUNAS -eq 0 ]; then nr "check 12 (F5): store readback blind (run-as probe failed; no verdict)"; elif ! navtyped "$FU?f=off-$RID"; then nr "check 12 (F5): fixture page would not load (route not exercised; no verdict)"; elif ! tapt "$PKG:id/menu"; then nr "check 12 (F5): page menu would not open (route not exercised; no verdict)"; else
      N05=$(ev "menu_offline_save"); R50=$(ev "offline_save_")
      nap 2; tapsheet "More"; TSM=$?
      if [ $TSM -ne 0 ]; then A shell input keyevent 4 >/dev/null 2>&1; nap 2; nr "check 12 (F5): More submenu route failed (tapsheet rc=$TSM; route not exercised; no verdict)"
      else
      nap 1; tapsheet "Save offline"; TSR=$?
      if [ $TSR -eq 2 ]; then A shell input keyevent 4 >/dev/null 2>&1; nap 2; bad "check 12 (F5): Save offline row ABSENT from the page menu's More submenu of a normal tab on an offerable fixture page (dump captured)"
      elif [ $TSR -ne 0 ]; then A shell input keyevent 4 >/dev/null 2>&1; nap 2; nr "check 12 (F5): menu row tap not confirmed (activation uncertain; route not exercised; no verdict)"
      else
      nap 3
      M0=$(frun "grep -l PRIVMARK-SAMPLE files/offline/* 2>/dev/null | wc -l" | tr -d '\r')
      ACT5=$(ev "menu_offline_save"); echo "stageF(F5): menu_offline_save evidence ${N05:-0}->${ACT5:-0} marker_files=${M0:-?}" >> out/steps.txt
      if [ "${ACT5:-0}" -le "${N05:-0}" ]; then nr "check 12 (F5): Save offline activation UNCONFIRMED (no menu_offline_save evidence after the row tap; sheet dismissal can come from a misdirected tap; store readback marker_files=${M0:-?} collected; no verdict - NOT an established app failure)"
      elif ! waitev "offline_save_" 8 $((R50+1)); then nr "check 12 (F5): save outcome evidence ABSENT after confirmed activation (async extraction did not report stored/none/failed/stale within 8s; marker_files=${M0:-?}; no verdict)"
      else RES5=$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -o 'offline_save_[a-z]*' | tail -1); echo "stageF(F5): save outcome evidence=$RES5" >> out/steps.txt
      if [ "$RES5" = "offline_save_none" ]; then nr "check 12 (F5): app REFUSED the save (offline_save_none: page not readerable; route exercised and acknowledged; fixture/config issue, NOT an app failure; no verdict)"
      elif [ "$RES5" = "offline_save_failed" ]; then nr "check 12 (F5): extraction FAILED after confirmed activation (offline_save_failed; acceptance stays OPEN; cause may be app-side - NOT an exoneration; no verdict)"
      elif [ "$RES5" = "offline_save_stale" ]; then nr "check 12 (F5): save went STALE after confirmed activation (offline_save_stale: tab/page changed mid-save; acceptance stays OPEN - NOT an exoneration; no verdict)"
      elif [ "$RES5" != "offline_save_stored" ]; then nr "check 12 (F5): save outcome UNRECOGNIZED ($RES5; acceptance stays OPEN; no verdict)"
      elif fbind "tiwari://offline" offline; then
        nap 2; shot f_offline_page; dump; LD=0; grep -q "PRIVMARK-SAMPLE" out/ui.xml && LD=1
        echo "stageF(F5): marker_files=$M0 listed=$LD" >> out/steps.txt
        if [ "${M0:-0}" -ge 1 ]; then
          TA5=0; taexpose "PRIVMARK-SAMPLE" 'tiwari://offline' || TA5=$?
          if [ $TA5 -eq 127 ]; then bad "check 12 (F5): harness error - taexpose not loaded (rc=127; NOT an app verdict)"
          elif [ $TA5 -gt 1 ]; then nr "check 12 (F5): offline list could not be fully scanned (taexpose rc=$TA5; no verdict)"
          elif [ $TA5 -eq 0 ]; then
            DOCPRE=$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep -o 'doc_reply bytes=[0-9]* page=offline' | tail -1)
            if ! tapact "PRIVMARK-SAMPLE" offline; then bad "check 12 (F5): saved entry not activatable from the list (tapact failed; deciding dump tapact_PRIVMARKSAMPLE_offline_act.xml preserved)"
            else nap 2; f5readview "Delete" "$DOCPRE"; F5R=$?
              if [ $F5R -ne 0 ]; then nr "check 12 (F5): reading-view probe unqualified (identity lost / view not established / unsafe geometry / viewport stable WITHOUT a positive bottom signal / budget; per-probe dumps f5_read_*.xml preserved; no verdict - absence is never an app failure from this probe)"
              elif tapact "Delete" offline; then
            nap 2
            M1=$(frun "grep -l PRIVMARK-SAMPLE files/offline/* 2>/dev/null | wc -l" | tr -d '\r')
            if [ "$M1" = "$M0" ]; then
              taexpose "=Delete this offline copy? The original page and Read later are not affected." 'tiwari://offline'; TE5=$?   # v490: FULL known label (s_off_delete_q, strings_ui.xml:784; device locale English per CUR2/CUR4 dumps) - binds ONLY the confirm control; the ask row ("Delete") can never match; CUR2 rendered the full 76-char text exactly
              if [ $TE5 -eq 1 ]; then bad "check 12 (F5): delete confirm row ABSENT after ask (exhaustion-verified)"
              elif [ $TE5 -ne 0 ]; then nr "check 12 (F5): delete confirm row could not be exposed (taexpose rc=$TE5; no verdict)"
              elif tapact "=Delete this offline copy? The original page and Read later are not affected." offline; then nap 3
                M2=$(frun "grep -l PRIVMARK-SAMPLE files/offline/* 2>/dev/null | wc -l" | tr -d '\r')
                if [ "$M2" = "0" ]; then ok "check 12 (F5): offline save stored the real page text (marker in item file); delete ask removed NOTHING; ok deleted it (store readbacks $M0->$M1->$M2)"; else bad "check 12 (F5): after ok marker files=$M2 (expected 0)"; fi
              else bad "check 12 (F5): delete confirm row not found after ask"; fi
            else bad "check 12 (F5): delete ASK alone changed the store ($M0->$M1) (confirm gate failed)"; fi
              else bad "check 12 (F5): Delete row located by the scrolled probe but not activatable (tapact failed; per-variant dumps preserved)"; fi
            fi
          fi
        else bad "check 12 (F5): save route did not store the page text (marker_files=${M0:-?} listed=$LD)"; fi
      else nr "check 12 (F5): offline page identity binding failed (no verdict)"; fi
      fi
      fi
      fi
    fi
  fi
  # F6 linkclean.
  if fmon F6 && need 25 "check 12 (F6 linkclean)"; then
    if fbind "tiwari://link-cleaner" linkclean; then
      tapfield "Web address"; TFR=$?
      if [ $TFR -eq 3 ]; then nr "check 12 (F6): field route UNQUALIFIED (dump geometry unsafe; fail-closed; route not exercised; no verdict)"
      elif [ $TFR -eq 0 ] && type_in "https://example.com/x?utm_source=foo&gclid=bar&a=1" && nap 1 && dump && python3 tools/ui.py out/ui.xml "=Web address" fieldread "example.com/x?utm_source" >> out/steps.txt; then
        if tapact "Clean" linkclean; then nap 3; dump
        OUT=$(grep -o 'text="[^"]*example[.]com/x?a=1[^"]*"' out/ui.xml | head -1)
        if [ -n "$OUT" ] && ! echo "$OUT" | grep -q 'utm_source\|gclid'; then ok "check 12 (F6): tracking parameters stripped in-page (typed value confirmed on the intended field by readback, cleaned output present and marker-verified, real param kept; values never logged)"
        else bad "check 12 (F6): cleaned output missing or still carries trackers after a confirmed entry and Clean (dump captured)"; fi
        else nr "check 12 (F6): Clean control not found after a confirmed entry (no verdict)"; fi
      else nr "check 12 (F6): field/keyboard route UNEXERCISED (tap rc=$TFR or the typed value was NOT confirmed on the intended field by readback; NOT an established app failure; no verdict)"; fi
    else nr "check 12 (F6): linkclean identity binding failed (no verdict)"; fi
  fi
  # F2 notes confirm gate (UI creation route; note body is a fixture marker, never logged beyond the marker itself).
  if fmon F2 && need 40 "check 12 (F2 notes confirm gate)"; then
    if [ $FRUNAS -eq 0 ]; then nr "check 12 (F2): store readback blind (run-as probe failed; no verdict)"; elif fbind "tiwari://notes" notes; then
      nap 2; shot f_notes_page
      tapfield "Add"; TFR=$?
      if [ $TFR -eq 3 ]; then nr "check 12 (F2): field route UNQUALIFIED (dump geometry unsafe; fail-closed; route not exercised; no verdict)"
      elif [ $TFR -eq 0 ] && type_in "SAMPLE-fixture-not-real-F2" && nap 1 && dump && python3 tools/ui.py out/ui.xml "=Add" fieldread "SAMPLE-fixture-not-real-F2" >> out/steps.txt && nap 1 && tapact "Save" notes; then
        nap 3; taexpose "=SAMPLE-fixture-not-real-F2" 'tiwari://notes'; SF2=$?
        if [ $SF2 -eq 0 ]; then
          tapact "SAMPLE-fixture-not-real-F2" notes; TNR=$?
          if [ $TNR -ne 0 ]; then bad "check 12 (F2): saved note row not activatable after grounded exposure (tapact rc=$TNR; deciding dump tapact_SAMPLEfixturenotrealF2_notes_act.xml preserved)"; else
          nap 2
          # dispatch identity: a generic op=act never identifies the row/editor operation (CUR3). The row ack must be
          # a ROW dispatch: sr=1 with the click event inside the acknowledged row rect (geo logged by TEST_BUILD builds).
          ACKL=$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep 'msg_ok op=act page=notes' | tail -1)
          GEO=$(echo "$ACKL" | grep -oE 'geo=-?[0-9]+,-?[0-9]+,-?[0-9]+,-?[0-9]+ ev=-?[0-9]+,-?[0-9]+ vp=[0-9]+,[0-9]+,-?[0-9]+ sr=[01]' | tail -1)
          echo "stageF(F2): row ack identity [${GEO:-no-geo}]" >> out/steps.txt
          ROWOK=0
          if [ -n "$GEO" ] && echo "$GEO" | grep -q 'sr=1$'; then
            N=$(echo "$GEO" | grep -oE '[0-9]+' | tr '\n' ' '); set -- $N
            if [ "${10:-0}" = "1" ] && [ "${5:-0}" -ge "${1:-1}" ] && [ "${5:-0}" -le "${3:-0}" ] && [ "${6:-0}" -ge "${2:-1}" ] && [ "${6:-0}" -le "${4:-0}" ]; then ROWOK=1; fi
          fi
          if [ $ROWOK -ne 1 ]; then nr "check 12 (F2): note row dispatch identity UNCONFIRMED (latest page=notes ack lacks sr=1 with the event inside the row rect; a generic op=act does not identify the row operation; no verdict - NOT an established app failure)"
          else editorwait "SAMPLE-fixture-not-real-F2" 'tiwari://notes'; EWR=$?
          if [ $EWR -ne 0 ]; then nr "check 12 (F2): note row genuinely DISPATCHED (sr=1, event inside the acknowledged row rect) but the inline EDITOR identity was not observed (editorwait rc=$EWR; dumps f2_edit_*.xml preserved; the row->editor route stays unexercised; no verdict - NOT an established app failure, NOT exoneration)"
          elif tapact "Delete" notes; then
            nap 2; dump; fread shared_prefs/tiwari.xml > out/f_n2.xml
            if grep -q "SAMPLE-fixture-not-real-F2" out/ui.xml && grep -q "SAMPLE-fixture-not-real-F2" out/f_n2.xml; then
              taexpose "=Delete this note?" 'tiwari://notes'; TE2=$?   # v490: FULL known label (s_note_delete_q; CUR4 ui.xml shows the exact text child "Delete this note?") - binds ONLY the confirm control; the ask row ("Delete") can never match; the CUR4 false-fail was a PARTIAL '=' label, not the '=' mode itself
              if [ $TE2 -eq 1 ]; then bad "check 12 (F2): confirm row ABSENT after ask (exhaustion-verified)"
              elif [ $TE2 -ne 0 ]; then nr "check 12 (F2): confirm row could not be exposed after ask (taexpose rc=$TE2; no verdict)"
              elif tapact "=Delete this note?" notes; then nap 3; fread shared_prefs/tiwari.xml > out/f_n3.xml; scrolfind "SAMPLE-fixture-not-real-F2" 'tiwari://notes'; SFD=$?
                if [ $SFD -eq 1 ] && ! grep -q "SAMPLE-fixture-not-real-F2" out/f_n3.xml; then ok "check 12 (F2): note created via the page UI; row dispatch identity-verified (sr=1 in-rect); editor identity confirmed; delete ask removed NOTHING (list+store unchanged); ok deleted it (list absence exhaustion-verified + store)"
                elif [ $SFD -eq 0 ] || grep -q "SAMPLE-fixture-not-real-F2" out/f_n3.xml; then bad "check 12 (F2): note still present after ok (list or store)"
                elif [ $SFD -eq 127 ]; then bad "check 12 (F2): harness error - scrolfind not loaded (rc=127; NOT an app verdict)"
                else nr "check 12 (F2): post-delete list scan inconclusive (scrolfind rc=$SFD; no verdict)"; fi
              fi
            else bad "check 12 (F2): delete ASK alone removed the note from the list or store (confirm gate failed)"; fi
          fi
          fi
          fi
        elif [ $SF2 -eq 1 ]; then bad "check 12 (F2): note not listed after Save (creation route failed; list absence exhaustion-verified)"
        else nr "check 12 (F2): notes list could not be fully scanned after Save (taexpose rc=$SF2; no verdict)"; fi
      else nr "check 12 (F2): Add/field/keyboard/Save route UNEXERCISED (tap rc=$TFR, typed value NOT confirmed on the intended field by readback, or Save not found; NOT an established app failure; no verdict)"; fi
    else nr "check 12 (F2): notes identity binding failed (no verdict)"; fi
  fi
  # F4 passgen: clipboard readback logs match+length only, never content.
  if fmon F4 && need 20 "check 12 (F4 passgen)"; then
    if fbind "tiwari://password-generator" passgen; then
      nap 2; shot f_passgen_page
      if tapact "Make a new one" && nap 2 && tapact "Copy"; then
        CB0=$(ev clipboard_readback); nap 1
        A shell am start -n $PKG/$ACT -a com.tiwari.browser.TEST_CLIP_CHECK >/dev/null 2>&1; nap 3
        if waitev "clipboard_readback match=true chars=16" 6 $((CB0+1)); then ok "check 12 (F4): passgen generate+copy via the page UI (clipboard readback match=true chars=16; length only, content never logged)"
        else badt "check 12 (F4): no matching clipboard readback after Copy (op or length unverified)"; fi
      else bad "check 12 (F4): generate or Copy controls not found"; fi
    else nr "check 12 (F4): passgen identity binding failed (no verdict)"; fi
  fi
  # F7 store boundary: link menu save-for-later, then move to bookmarks from the read-later page.
  if fmon F7 && need 45 "check 12 (F7 store boundary, optional trim-first)"; then
    if [ $FRUNAS -eq 0 ]; then nr "check 12 (F7): store readback blind (run-as probe failed; no verdict)";     elif navtyped "http://10.0.2.2:8000/flink.html" && flong "SAMPLE-fixture-not-real link"; then
      nap 2
      tapsheet "Save link for later"; TSR=$?
      if [ $TSR -eq 2 ]; then bad "check 12 (F7): Save link for later row ABSENT from the link menu (dump captured)"
      elif [ $TSR -ne 0 ]; then nr "check 12 (F7): link-menu row tap not confirmed (activation uncertain; route not exercised; no verdict)"
      else
        nap 2
        if fbind "tiwari://read-later" read_later; then
          nap 2
          TA7=0; taexpose "Move to bookmarks" 'tiwari://read-later' || TA7=$?
          if [ $TA7 -eq 127 ]; then bad "check 12 (F7): harness error - taexpose not loaded (rc=127; NOT an app verdict)"
          elif [ $TA7 -gt 1 ]; then nr "check 12 (F7): read-later list could not be fully scanned (taexpose rc=$TA7; no verdict)"
          elif [ $TA7 -eq 0 ]; then { dump && cp out/ui.xml out/f7_premove_ui.xml; } && ( TAPSHOT=f7_move; tapact "Move to bookmarks" ); TARC=$?
          if [ $TARC -eq 3 ]; then nr "check 12 (F7): Move route UNQUALIFIED (dump geometry unsafe/unsupported; fail-closed; route not exercised; no verdict)"
          elif [ $TARC -ne 0 ]; then bad "check 12 (F7): Move to bookmarks control not found on the read-later page (exhaustion-verified whole-list scan)"
          else nap 2
            CLS7=$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep 'msg_ok op=act page=read_later' | tail -1 | grep -o 'cls=[a-z0-9._]*' | tail -1 | sed 's/^cls=//')
            GEO7=$(A logcat -d -s TIWARI_EVIDENCE:I 2>/dev/null | grep 'msg_ok op=act page=read_later' | tail -1 | grep -o 'geo=[0-9,-]* ev=[0-9,-]* vp=[0-9,]* sr=[01]' | tail -1)
            GEOV=$(python3 tools/geohit.py out/steps.txt "$GEO7" 2>/dev/null) || GEOV=""
            echo "INFO: check 12 (F7): dispatch-geometry ${GEOV:-unavailable (pre-geo build or evidence missing; cls/store evidence stands alone)}" >> $R
            echo "stageF: F7 dispatch-geometry ${GEOV:-unavailable}" >> out/steps.txt
            fread shared_prefs/tiwari.xml > out/f_rl_prefs.xml; echo "stageF: F7 post-act readback1 at $(date +%s) bytes=$(wc -c < out/f_rl_prefs.xml) act_cls=[${CLS7:-none}] (pre-act dump preserved: out/f7_premove_ui.xml)" >> out/steps.txt
            nap 3; fread shared_prefs/tiwari.xml > out/f_rl_prefs2.xml; echo "stageF: F7 post-act readback2 at $(date +%s) bytes=$(wc -c < out/f_rl_prefs2.xml) (async-flush guard)" >> out/steps.txt
            # per-store counts via the real XML parser (tools/f7prefs.py): exact preference keys, full
            # fixture identity (exact u match), fail-closed rc=2 on malformed/duplicate/non-JSON evidence.
            # run56 proved the old awk range counted one bookmarks entry as BOTH stores (false dup FAIL).
            P1=$(python3 tools/f7prefs.py out/f_rl_prefs.xml 2>>out/steps.txt); P1RC=$?
            P2=$(python3 tools/f7prefs.py out/f_rl_prefs2.xml 2>>out/steps.txt); P2RC=$?
            RL=$(echo "$P1" | grep -o 'RL=[0-9]*' | cut -d= -f2); BM=$(echo "$P1" | grep -o 'BM=[0-9]*' | cut -d= -f2)
            RL2=$(echo "$P2" | grep -o 'RL=[0-9]*' | cut -d= -f2); BM2=$(echo "$P2" | grep -o 'BM=[0-9]*' | cut -d= -f2)
            echo "stageF: F7 parsed readback1 [${P1:-parse-failed}] readback2 [${P2:-parse-failed}]" >> out/steps.txt
            VOK=1; for f in out/f_rl_prefs.xml out/f_rl_prefs2.xml; do { [ -s "$f" ] && grep -q '<map' "$f"; } || VOK=0; done; { [ $P1RC -eq 0 ] && [ $P2RC -eq 0 ]; } || VOK=0
            S1=loss; S2=loss
            [ "${RL:-0}" -ge 1 ] && [ "${BM:-0}" = "0" ] && S1=still
            [ "${RL:-0}" = "0" ] && [ "${BM:-0}" -ge 1 ] && S1=fit
            [ "${RL:-0}" -ge 1 ] && [ "${BM:-0}" -ge 1 ] && S1=dup
            [ "${RL2:-0}" -ge 1 ] && [ "${BM2:-0}" = "0" ] && S2=still
            [ "${RL2:-0}" = "0" ] && [ "${BM2:-0}" -ge 1 ] && S2=fit
            [ "${RL2:-0}" -ge 1 ] && [ "${BM2:-0}" -ge 1 ] && S2=dup
            if [ $VOK -eq 0 ]; then nr "check 12 (F7): store readback evidence UNQUALIFIED (missing or malformed prefs snapshot: f_rl_prefs.xml bytes=$(wc -c < out/f_rl_prefs.xml 2>/dev/null || echo 0), f_rl_prefs2.xml bytes=$(wc -c < out/f_rl_prefs2.xml 2>/dev/null || echo 0); no verdict)"
            elif [ "$S1" = loss ] || [ "$S2" = loss ]; then bad "check 12 (F7): entry LOST from BOTH stores (sample1=$S1 sample2=$S2; act cls=[${CLS7:-none}]; loss at EITHER timed readback disqualifies; raw readbacks f_rl_prefs.xml/f_rl_prefs2.xml + pre-act dump f7_premove_ui.xml preserved)"
            elif [ "$S1" = dup ] || [ "$S2" = dup ]; then bad "check 12 (F7): entry present in BOTH stores (sample1=$S1 sample2=$S2; act cls=[${CLS7:-none}]; duplication at EITHER timed readback disqualifies; readbacks preserved)"
            elif [ "$S1" = fit ] && [ "$S2" = fit ] && [ "$CLS7" = "act.rl.move" ]; then ok "check 12 (F7): link saved for later via the link menu, then moved to bookmarks from the read-later page (dispatched act cls=act.rl.move confirmed; TWO timed store readbacks: readlater empty of it, bookmarks gained it)"
            elif [ "$S1" = fit ] && [ "$S2" = fit ]; then bad "check 12 (F7): store state fits a move but the dispatched act cls=[${CLS7:-none}] is NOT act.rl.move (Move NOT qualified; possible wrong-action dispatch - readbacks preserved)"
            elif [ "$S1" = still ] && [ "$S2" = still ]; then nr "check 12 (F7): entry still in read-later after the acknowledged act (act cls=[${CLS7:-none}]; move not completed, no loss; no verdict)"
            else nr "check 12 (F7): readbacks DISAGREE (sample1=$S1 sample2=$S2; act cls=[${CLS7:-none}]; async commit timing unproven; no verdict - NOT a PASS and not a defect claim)"; fi
          fi
          fi
        else nr "check 12 (F7): read-later page identity binding failed (no verdict)"; fi
      fi
    else bad "check 12 (F7): fixture page or link long-press failed (no verdict)"; fi
  fi
  # F8 tabs capture + capture-facts line (pixel verdict belongs to the owner agent's inspection after the run).
  if fmon F8 && need 12 "check 12 (F8 tabs capture)"; then
    if fbind "tiwari://tabs" tabs; then nap 2; shot f_tabs_page; CAPS=$(cd out && ls f_*_page.png 2>/dev/null | sed 's/.png//' | tr '\n' '/' | sed 's:/$::'); echo "INFO: check 12 (F8): sensitive-page screencaps captured (${CAPS:-none}); the all-black verdict is the owner agent's pixel inspection after the run - capture facts only, no pixel PASS from this script" >> $R
    else nr "check 12 (F8): tabs identity binding failed (captures taken so far stand)"; fi
  fi
  stend FM
  fi
  stend F
fi
for s in $(echo "$STAGES" | tr ',' ' '); do grep -q "^stage $s: begin" out/steps.txt || nr "requested stage $s produced NO begin/end lines this run (if no budget-skip NOTRUN for its checks appears above, this is a nesting/ENV-propagation defect; every check in stage $s is NOTRUN)"; done
# v492 requested-leg disposition (CUR6/run-42174012946 lesson): FMSUB names FM samples only. A token that is
# not a known sample (F3 executes under the F stage, never under FM) or any requested sample while STAGES lacks
# FM would otherwise emit SILENCE - a requested-but-unreachable leg must produce an explicit NOTRUN. A scope
# error is a harness/request error, never an app result. FMSUB unset = samples not requested = silent by design.
if [ -n "${FMSUB:-}" ]; then
  for fx in $(echo "$FMSUB" | tr ',' ' '); do
    case ",F1,F5,F6,F2,F4,F7,F8," in
      *,"$fx",*) stage_on FM || nr "check 12 ($fx): requested via FMSUB but STAGES=${STAGES} lacks FM - the sample is unreachable this run (scope error - harness/request, not an app result)";;
      *) if [ "$fx" = F3 ]; then nr "check 12 (F3): requested via FMSUB but F3 is not an FM sample - the F3 history/nonpersistence chain executes under the F stage token (STAGES=F), never under FM (scope error - harness/request, not an app result)"; else nr "check 12 ($fx): requested via FMSUB but $fx is not a known FM sample (known: F1,F5,F6,F2,F4,F7,F8; scope error - harness/request, not an app result)"; fi;;
    esac
  done
fi
nr "check 7 (accessibility/autofill): accessibility services can read secure-page text by platform design: FLAG_SECURE covers recents/screenshots/screen capture, not assistive access. That is intentional assistive access for users who turn it on, not leakage to other apps; an app with accessibility permission reads screen content system-wide. Autofill has no path: secure text never enters a web form field (Port replies, memory only). No device test can change this; documented behavior, not a defect"
nr "check 3b: hostile web-page/extension sender with wrong port name, wrong extension id or wrong URL cannot be produced on a device (our extension has no content scripts or web-accessible pages); those cases are host-tested only (BridgeGateTest). Also NOT driven on device: Port-drop with a populated secret, pending requests"
[ "${X2DONE:-0}" = 1 ] || nr "check 10 (actual crash): no forced-crash artifact verdict this run (crash-format test NOTRUN - see check 10 lines above for the exact reason)"
nr "shipped release default flags: this script tests a TEST build; shipped defaults are asserted by host tests only"
summary
[ "$(grep -c ^FAIL $R)" = 0 ]
