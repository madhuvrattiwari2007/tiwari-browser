#!/bin/bash
# release-tier-f3.sh - qualifies histui_rel (the release-tier history readback) inside the REAL extracted
# stage F block: DIAG=0 selects it over histui; verdicts stay honest in both directions.
#  relhappy:   control row present -> PASS via histui_rel, tagged [tier DIAG=0], debug histui never used
#  relnowrite: control write failed -> marker absent after stable-bottom scroll -> NOTRUN (write never landed),
#              never a false PASS and never a fabricated FAIL. Harness test only; no app claims.
cd "$(dirname "$0")/../.."; ROOT=$PWD; FAILS=0
OUT=$(mktemp); trap 'rm -f $OUT' EXIT
run(){ local SC=$1; DIAG=0 STAGELIST=F timeout 60 bash tools/test/stagef-stub.sh "$SC" > $OUT 2>&1; }
has(){ grep -Eq -- "$1" $OUT || { echo "FAIL: $RNAME missing [$1]"; FAILS=$((FAILS+1)); }; }
notin(){ ! grep -Eq -- "$1" $OUT || { echo "FAIL: $RNAME unexpected [$1]"; FAILS=$((FAILS+1)); }; }
stepshas(){ grep -Eq -- "$1" out/steps.txt || { echo "FAIL: $RNAME steps missing [$1]"; FAILS=$((FAILS+1)); }; }

RNAME=relhappy; run happy
has 'PASS: check 12 \(F3 readback\): control URL rendered on the history page'
stepshas 'histui_rel poll 1'
stepshas '\[tier DIAG=0\]'
notin 'histui poll 1 at'
echo "  audited: relhappy"

RNAME=relnowrite; run nowrite
has 'NOTRUN: check 12 \(F3 readback\): control URL not on the history page'
notin 'PASS: check 12 \(F3 readback\)'
stepshas 'histui_rel poll 1'
echo "  audited: relnowrite"

echo "release-tier-f3: failures=$FAILS"; exit $FAILS
