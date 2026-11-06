#!/bin/bash
# ready-gate.sh - qualifies the v495 ready gate + bounded install retry in the REAL tools/emu-secure.sh:
#  rg_flap:   get-state offline twice then device -> gate passes at poll 3, run proceeds (no fatal)
#  rg_never:  get-state never device -> fatal before install, poll log + preserved evidence file, all stages NOTRUN
#  rg_retry:  first install reports device offline -> gate re-run + ONE retry -> install succeeds
# Harness-model qualification only; no app or device claims. STAGES=F keeps runs bounded.
cd "$(dirname "$0")/../.."; ROOT=$PWD; FAILS=0
run(){ local SCEN=$1 NAME=$2
  local W=$(mktemp -d); mkdir -p $W/stub $W/apk; ln -s $ROOT/tools $W/tools; touch $W/apk/a.apk
  ( cd $W; PATH=$ROOT/tools/test/stubs:$PATH STUB=$W/stub SCEN=$SCEN AAPT=$ROOT/tools/test/stubs/aapt APK=$W/apk/a.apk EMU_FAST=0.05 EMU_BUDGET=90 EMU_READY_TIMEOUT=9 EXT_ONLY=1 REQUIRE_FOCUSED=0 STAGES=F EMU_WAIT_BOOT=2 EMU_A_TIMEOUT=40 EMU_INSTALL_TIMEOUT=200 timeout 120 bash tools/emu-secure.sh > run.out 2>&1; echo $? > rc )
  RRC=$(cat $W/rc); RRES=$W/out/result-secure.txt; RSTP=$W/out/steps.txt; RNAME=$NAME; RW=$W; }
has(){ grep -Eq -- "$1" "$2" || { echo "FAIL: $RNAME missing [$1]"; FAILS=$((FAILS+1)); }; }
notin(){ ! grep -Eq -- "$1" "$2" || { echo "FAIL: $RNAME unexpected [$1]"; FAILS=$((FAILS+1)); }; }
keep(){ if [ $FAILS -gt $1 ]; then K=$ROOT/out/failed-scenarios/readygate-$RNAME-$(date +%Y%m%d-%H%M%S); mkdir -p $K; cp -r $RW/out $K/ 2>/dev/null; echo $RRC > $K/exit-status.txt; echo "  log preserved: $K"; fi; rm -rf $RW; }
bf(){ BF=$FAILS; }

bf; run readygate_flap rg_flap
has 'ready_gate\(preinstall\) poll 1 .*: state=\[offline\]' $RSTP
has 'ready_gate\(preinstall\): device READY at poll 3' $RSTP
notin 'not in an explicit ready state' $RRES
has 'PASS: test APK installed' $RRES
keep $BF; echo "  audited: rg_flap"

bf; run readygate_never rg_never
has 'FAIL: ABORT: device not in an explicit ready state before install' $RRES
has 'ready_gate\(preinstall\): NOT READY within' $RSTP
[ -f $RW/out/ready_gate_preinstall.txt ] || { echo "FAIL: rg_never missing preserved evidence file"; FAILS=$((FAILS+1)); }
has 'NOTRUN: check 12 \(F functional samples\): not run' $RRES
keep $BF; echo "  audited: rg_never"

bf; run install_offline_once rg_retry
has 'transient adb/offline failure observed - re-running the ready gate and retrying install ONCE' $RSTP
has 'ready_gate\(install-retry\): device READY' $RSTP
has 'PASS: test APK installed' $RRES
keep $BF; echo "  audited: rg_retry"

bf; run installfail rg_nontransport
has 'FAIL: ABORT: install failed \(adb error\)' $RRES
notin 'retrying install ONCE' $RSTP
keep $BF; echo "  audited: rg_nontransport"

echo "ready-gate: failures=$FAILS"; exit $FAILS
