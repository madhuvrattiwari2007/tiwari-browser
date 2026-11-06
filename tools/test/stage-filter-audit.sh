#!/bin/bash
# stage-filter-audit.sh - REQUIRED regression before any CI push: runs the REAL tools/emu-secure.sh
# entrypoint under the stub adb for every supported STAGES filter combination and asserts:
#  (a) each requested stage emits begin/done lines; (b) no unrequested stage emits begin/done;
#  (c) FM-only runs the FM sample inventory and OMITS the F sample lines (nesting fix, run-52 regression);
#  (d) an unknown token aborts loudly BEFORE device work; (e) reachability guard emits explicit NOTRUN
#      when a requested stage produces no begin/end. Harness-model verdicts are NOT asserted here.
cd "$(dirname "$0")/../.."; ROOT=$PWD; FAILS=0
run(){ local STG=$1 EXT=$2 BUD=$3 NAME=$4 FMS=${5:-}
  local W=$(mktemp -d); mkdir -p $W/stub $W/apk; ln -s $ROOT/tools $W/tools; touch $W/apk/a.apk
  ( cd $W; PATH=$ROOT/tools/test/stubs:$PATH STUB=$W/stub SCEN=happy AAPT=$ROOT/tools/test/stubs/aapt APK=$W/apk/a.apk EMU_FAST=0.05 EMU_BUDGET=$BUD EXT_ONLY=$EXT REQUIRE_FOCUSED=0 STAGES=$STG FMSUB=$FMS EMU_WAIT_BOOT=2 EMU_A_TIMEOUT=40 EMU_INSTALL_TIMEOUT=200 timeout 120 bash tools/emu-secure.sh > run.out 2>&1; echo $? > rc )
  RRC=$(cat $W/rc); RRES=$W/out/result-secure.txt; RSTP=$W/out/steps.txt; RNAME=$NAME; RW=$W; }
has(){ grep -Eq -- "$1" "$2" || { echo "FAIL: $RNAME missing [$1]"; FAILS=$((FAILS+1)); }; }
notin(){ ! grep -Eq -- "$1" "$2" || { echo "FAIL: $RNAME unexpected [$1]"; FAILS=$((FAILS+1)); }; }
okrc(){ [ "$RRC" = "${1:-0}" ] || { echo "FAIL: $RNAME rc=$RRC wanted ${1:-0}"; FAILS=$((FAILS+1)); }; }
keep(){ if [ $FAILS -gt $1 ]; then K=$ROOT/out/failed-scenarios/audit-$RNAME-$(date +%Y%m%d-%H%M%S); mkdir -p $K; cp -r $RW/out $K/ 2>/dev/null; echo $RRC > $K/exit-status.txt; echo "  log preserved: $K"; fi; rm -rf $RW; }
mark(){ echo "  audited: $RNAME"; }
bf(){ BF=$FAILS; }

bf; run FM 0 120 fm_only; [ "$RRC" = 0 ] || [ "$RRC" = 1 ] || { echo "FAIL: fm_only rc=$RRC wanted 0|1 (plain-stub FM samples may report honest control-missing FAILs; this audit asserts gating+inventory, not stub verdicts)"; FAILS=$((FAILS+1)); }
has "stage FM: begin" $RSTP; has "stage FM: done in" $RSTP
for f in '\(F1\)' '\(F5\)' '\(F6\)' '\(F2\)' '\(F4\)' '\(F7\)' '\(F8\)'; do has "$f" $RRES; done
notin '\(F3' $RRES
notin "stage P: begin" $RSTP; notin "stage C: begin" $RSTP; notin "stage R: begin" $RSTP
notin "stage FM produced NO begin" $RRES
mark; keep $BF

bf; run F 0 120 f_only; [ "$RRC" = 0 ] || [ "$RRC" = 1 ] || { echo "FAIL: f_only rc=$RRC wanted 0|1 (stub-model F3-control load-failure exits 1 honestly)"; FAILS=$((FAILS+1)); }
has "stage F: begin" $RSTP; has "stage F: done in" $RSTP
notin "stage FM: begin" $RSTP
# v492: the F stage must enumerate its full leg inventory. Top-level legs always emit a disposition line;
# conditional legs (readback on control success, refusal on proven private identity) may be gate-skipped, but
# then the gate's own FAIL/NOTRUN line must be present - silence is never acceptable for a reached stage.
has 'F3 control' $RRES
grep -q 'F3 readback' $RRES || grep -Eq 'FAIL: check 12 \(F3 control\)|NOTRUN: check 12 \(F3 control\)' $RRES || { echo "FAIL: $RNAME F3 readback silent without a control gate verdict"; FAILS=$((FAILS+1)); }
grep -Eq 'F refusal|F3 private' $RRES || { echo "FAIL: $RNAME missing [F refusal|F3 private]"; FAILS=$((FAILS+1)); }
grep -Eq 'F3 restart\+readback|F3 nonpersistence' $RRES || { echo "FAIL: $RNAME missing [F3 restart+readback|F3 nonpersistence]"; FAILS=$((FAILS+1)); }
notin '\(F1\)' $RRES; notin '\(F5\)' $RRES; notin '\(F6\)' $RRES
mark; keep $BF

run F,FM 0 150 f_fm; [ "$RRC" = 0 ] || [ "$RRC" = 1 ] || { echo "FAIL: f_fm rc=$RRC wanted 0|1"; FAILS=$((FAILS+1)); }
has "stage FM: begin" $RSTP; has '\(F3' $RRES; has '\(F1\)' $RRES
mark; keep $BF

bf; run K,X 0 220 kx; okrc
has "stage K: begin" $RSTP; has "stage X: begin" $RSTP; has "stage X: done in" $RSTP
notin "stage F: begin" $RSTP; notin "stage C: begin" $RSTP
mark; keep $BF

bf; run R 0 60 r_only; okrc
has "stage R: begin" $RSTP; notin "stage W: begin" $RSTP; notin "stage C: begin" $RSTP
mark; keep $BF

for one in W K C X L; do case $one in K) B=300;; L) B=340;; *) B=120;; esac; bf; run $one 0 $B one_$one; okrc; has "stage $one: begin" $RSTP; has "stage $one: done in" $RSTP; mark; keep $BF; done

bf; run 5b 1 120 ext5b; okrc; has "stage 5b: begin" $RSTP; mark; keep $BF

# v492 (CUR6/run-42174012946 regression): requested-but-unreachable legs must emit an explicit NOTRUN, never silence.
bf; run FM 0 120 fm_fmsub_f3 F1,F3; [ "$RRC" = 0 ] || [ "$RRC" = 1 ] || { echo "FAIL: fm_fmsub_f3 rc=$RRC wanted 0|1"; FAILS=$((FAILS+1)); }
has 'F3): requested via FMSUB but F3 is not an FM sample' $RRES
has 'scope error - harness/request, not an app result' $RRES
has '\(F1\)' $RRES
notin 'requested via FMSUB but STAGES' $RRES
mark; keep $BF

bf; run F 0 150 fmsub_no_fm F1; [ "$RRC" = 0 ] || [ "$RRC" = 1 ] || { echo "FAIL: fmsub_no_fm rc=$RRC wanted 0|1"; FAILS=$((FAILS+1)); }
has 'F1): requested via FMSUB but STAGES=F lacks FM' $RRES
has 'not an app result' $RRES
has 'F3 control' $RRES
notin 'requested via FMSUB but F1 is not a known' $RRES
mark; keep $BF

# v492: check-stages.sh must reject silent-unreachability scopes BEFORE any device work.
cs(){ local D; D=$(mktemp -d); cp -r $ROOT/tools $D/; ( cd $D && STAGES=$1 FMSUB=${2:-} bash tools/check-stages.sh > cs.out 2>&1; echo $? > cs.rc ); CSRRC=$(cat $D/cs.rc); CSOUT=$D/cs.out; CSD=$D; }
bf; cs FM F1,F3; [ "$CSRRC" = 1 ] || { echo "FAIL: check-stages accepted FMSUB=F1,F3"; FAILS=$((FAILS+1)); }
grep -q 'INVALID FMSUB token: \[F3\]' $CSOUT || { echo "FAIL: check-stages F3 message missing"; FAILS=$((FAILS+1)); }; rm -rf $CSD
cs F F1; [ "$CSRRC" = 1 ] || { echo "FAIL: check-stages accepted FMSUB without FM"; FAILS=$((FAILS+1)); }
grep -q 'lacks FM' $CSOUT || { echo "FAIL: check-stages no-FM message missing"; FAILS=$((FAILS+1)); }; rm -rf $CSD
cs FM F1,F4,F8; [ "$CSRRC" = 0 ] || { echo "FAIL: check-stages rejected a valid FM scope"; FAILS=$((FAILS+1)); }; rm -rf $CSD
cs F,FM F3; [ "$CSRRC" = 1 ] || { echo "FAIL: check-stages accepted F3 via FMSUB under F,FM"; FAILS=$((FAILS+1)); }; rm -rf $CSD
cs F; [ "$CSRRC" = 0 ] || { echo "FAIL: check-stages rejected plain STAGES=F"; FAILS=$((FAILS+1)); }; rm -rf $CSD
RNAME=fmsub_validator; mark

bf; run ZZ 0 60 bogus; okrc 1; has "unknown STAGES token" $RRES; mark; keep $BF

echo "AUDIT-SUMMARY: failures=$FAILS"
[ $FAILS -eq 0 ]
