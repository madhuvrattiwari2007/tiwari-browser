#!/bin/bash
# release-tier.sh - qualifies the diagnostic-tier branch in the REAL tools/emu-secure.sh prelims:
#  (a) debuggable stub APK (SCEN=happy): DIAG=1 logged, evidence build-identity gate enforced, no REL_TIER line;
#  (b) non-debuggable stub APK (SCEN=relaapt): DIAG=0 logged, REL_TIER report line present,
#      NO fatal "no build-identity evidence line" (silence is by design on release bytes, never a fault);
#  (c) the aapt badging line itself is the only tier input (no silence probe decides anything).
# Harness-model verdicts beyond prelims are NOT asserted here; per-check release sweep is separate work.
cd "$(dirname "$0")/../.."; ROOT=$PWD; FAILS=0
run(){ local SCEN=$1 NAME=$2
  local W=$(mktemp -d); mkdir -p $W/stub $W/apk; ln -s $ROOT/tools $W/tools; touch $W/apk/a.apk
  ( cd $W; PATH=$ROOT/tools/test/stubs:$PATH STUB=$W/stub SCEN=$SCEN AAPT=$ROOT/tools/test/stubs/aapt APK=$W/apk/a.apk EMU_FAST=0.05 EMU_BUDGET=60 EXT_ONLY=1 REQUIRE_FOCUSED=0 STAGES=F EMU_WAIT_BOOT=2 EMU_A_TIMEOUT=40 EMU_INSTALL_TIMEOUT=200 timeout 120 bash tools/emu-secure.sh > run.out 2>&1; echo $? > rc )
  RRC=$(cat $W/rc); RRES=$W/out/result-secure.txt; RSTP=$W/out/steps.txt; RNAME=$NAME; RW=$W; }
has(){ grep -Eq -- "$1" "$2" || { echo "FAIL: $RNAME missing [$1]"; FAILS=$((FAILS+1)); }; }
notin(){ ! grep -Eq -- "$1" "$2" || { echo "FAIL: $RNAME unexpected [$1]"; FAILS=$((FAILS+1)); }; }
keep(){ if [ $FAILS -gt $1 ]; then K=$ROOT/out/failed-scenarios/reltier-$RNAME-$(date +%Y%m%d-%H%M%S); mkdir -p $K; cp -r $RW/out $K/ 2>/dev/null; echo $RRC > $K/exit-status.txt; echo "  log preserved: $K"; fi; rm -rf $RW; }

bf(){ BF=$FAILS; }
# (a) debuggable build: diagnostic path enforced exactly as before
bf; run happy rel_debug
has 'diagnostic tier from APK badging: DIAG=1' $RRES
has 'build identity \(evidence\): debug test build' $RRES
notin 'REL_TIER' $RRES
notin 'no build-identity evidence line' $RRES
keep $BF; echo "  audited: rel_debug"
# (b) release bytes: no application-debuggable line -> tier from badging, silence is NOT a fault
bf; run relaapt rel_release
has 'diagnostic tier from APK badging: DIAG=0' $RRES
has 'REL_TIER: build identity from APK badging only' $RRES
has 'REL_TIER_LOGS: TIWARI pagestop lines readable on release bytes: 0' $RRES   # stub world serves no pagestop lines: the probe reports 0 honestly (device count comes from R1)
has 'release tier: badging has no application-debuggable line' $RSTP
notin 'no build-identity evidence line' $RRES
keep $BF; echo "  audited: rel_release"

echo "release-tier: failures=$FAILS"; exit $FAILS
