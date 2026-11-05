#!/bin/bash
# stagef-pr.sh - run-51 post-restart readback scenarios (v458): the single-dump absence check was structurally blind
# (rows begin below the page controls) and the "history lost" verdict shadowed the store-present+UI-absent branch.
cd "$(dirname "$0")/../.."; FAILS=0
run(){ local sc=$1; shift; local okk=1 exp
  bash tools/test/stagef-stub.sh "$sc" > /tmp/pr-$sc.out 2>&1
  for exp in "$@"; do case "$exp" in
    STEPS:*) grep -Eq -- "${exp#STEPS:}" out/steps.txt || { echo "  steps missing: ${exp#STEPS:}"; okk=0; };;
    -x\ *) grep -Eq -- "${exp#-x }" /tmp/pr-$sc.out && { echo "  must NOT match: ${exp#-x }"; okk=0; };;
    *) grep -Eq -- "$exp" /tmp/pr-$sc.out || { echo "  missing: $exp"; okk=0; };; esac; done
  if [ $okk = 1 ]; then echo "ok   $sc"; else echo "FAIL $sc"; sed 's/^/    | /' /tmp/pr-$sc.out | tail -14; FAILS=$((FAILS+1)); fi
}
# rows below the fold until the first swipe (the ACTUAL run-51 condition): scrolling exposes the control -> PASS
run prscroll '^PASS: check 12 \(F3 nonpersistence\)' 'STEPS:post-restart UI readback: control_seen=1 private_seen=0 scroll_identity=ok' '-x ^FAIL' '-x history lost across restart'
# store HAS the control but the rendered page NEVER shows it: the accurate rendering-gap wording, never "history lost"
run prgap '^FAIL: check 12 \(F3 nonpersistence\): store file HAS the control but the rendered history page does NOT show it after an exhaustion-bounded scroll' 'STEPS:scroll EXHAUSTED' '-x history lost across restart'
# restart LOSES the visit (store read ok, control absent from store AND page; baseline preserved): the loss wording, now store-corroborated
run prlost '^FAIL: check 12 \(F3 nonpersistence\): control URL rendered pre-restart but ABSENT post-restart from BOTH the scrolled history page AND the store file' '-x does NOT show it after an exhaustion-bounded scroll'
echo "pr scenario failures: $FAILS"; [ $FAILS = 0 ]
