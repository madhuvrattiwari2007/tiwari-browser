#!/bin/bash
# v461 scroll-helper qualification: runs the REAL scrolfind/taexpose (extracted from tools/emu-secure.sh) against
# evolving-view stub fixtures and asserts the exact branch verdicts. Harness test only; proves nothing about the app.
cd "$(dirname "$0")/../.."; FAILS=0
chk(){ local sc=$1; shift; local OUT; OUT=$(timeout 60 bash tools/test/stagef-stub.sh "$sc" 2>&1); OUT="$OUT"$'\n'"--- steps:"$'\n'"$(cat out/steps.txt 2>/dev/null)"; local okk=1
  while [ $# -gt 0 ]; do if [ "$1" = -x ]; then echo "$OUT" | grep -Eq -- "$2" && { echo "  must NOT match: $2"; okk=0; }; shift 2; else echo "$OUT" | grep -Eq -- "$1" || { echo "  missing: $1"; okk=0; }; shift; fi; done
  if [ $okk = 1 ]; then echo "ok   $sc"; else echo "FAIL $sc"; echo "$OUT" | tail -14 | sed 's/^/    | /'; FAILS=$((FAILS+1)); fi; }
chk sfbelow '^stub-state: swct=[1-9]' '^PASS: check 12 \(F1\): bookmark added' '^PASS: check 12 \(F2\): note created' '^PASS: check 12 \(F7\): link saved for later' -x 'harness error'
chk sfexhaust '^PASS: check 12 \(F2\): note created.*exhaustion-verified' '^stub-state: swct=[1-9]' 'scrolfind\(SAMPLE-fixture-not-real-F2\): scroll EXHAUSTED at swipe [2-9]' -x 'EXHAUSTED at swipe 1$' -x 'harness error'
chk sfdumpfail '^NOTRUN: check 12 \(F1\): bookmarks list could not be fully scanned \(scrolfind rc=2' '^NOTRUN: check 12 \(F2\): Add/field/keyboard/Save route UNEXERCISED' -x '^PASS: check 12 \(F1\)' -x 'harness error'   # DUMPFAIL now gates F2 at the entry readback (fail-closed, before Save); post-Save scan-failure coverage for F2 lives in sfidlose/sfbound (rc=3)
chk sfidlose '^NOTRUN: check 12 \(F1\):.*\(scrolfind rc=3' '^NOTRUN: check 12 \(F2\):.*\(scrolfind rc=3' '^NOTRUN: check 12 \(F7\): read-later list could not be fully scanned \(taexpose rc=3' '^stub-state: swct=[1-9].*rlrows=1' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk sfbound '^NOTRUN: check 12 \(F1\):.*\(scrolfind rc=3' '^NOTRUN: check 12 \(F2\):.*\(scrolfind rc=3' '^NOTRUN: check 12 \(F7\): read-later list could not be fully scanned \(taexpose rc=3' '^NOTRUN: check 12 \(F5\): offline list could not be fully scanned \(taexpose rc=3' 'swipe bound reached WITHOUT exhaustion' -x '^PASS: check 12 \(F1\)' -x '^FAIL: check 12 \(F7\)' -x '^FAIL: check 12 \(F5\)' -x 'harness error'
chk sfuntop '^NOTRUN: check 12 \(F2\): post-delete list scan inconclusive \(scrolfind rc=3' 'coverage NOT established' -x '^FAIL: check 12 \(F2\)' -x 'scrolfind\(SAMPLE-fixture-not-real-F2\): scroll EXHAUSTED' -x 'harness error'
chk sfdestructive '^NOTRUN: check 12 \(F7\): read-later list could not be fully scanned \(taexpose rc=3' '^stub-state: .*rlrows=1' '^stub-state: .*notetxt=set' -x '^PASS: check 12 \(F7\)' -x '^FAIL: check 12 \(F2\): note still present' -x 'harness error'
# LISTMODE controls: the FM scenarios now exercise real scroll paths - full PASS where the model supports it
chk cleanbad '^PASS: check 12 \(F1\): bookmark added' '^PASS: check 12 \(F2\): note created' '^PASS: check 12 \(F5\): offline save stored' '^PASS: check 12 \(F7\): link saved for later' '^FAIL: check 12 \(F6\): cleaned output missing' 'reading-view establishment back_structural=1 doc_pre=\[doc_reply bytes=700 page=offline\] doc_post=\[doc_reply bytes=1313 page=offline\]' 'corroboration back_visible=0 marker_visible=1' -x 'harness error'
chk tsoffscreen '^PASS: check 12 \(F5\): offline save stored' -x 'harness error'
chk restoreprivate '^PASS: check 12 \(F5\): offline save stored' -x 'harness error'
chk tsstuck '^FAIL: check 12 \(F1\): Add bookmark row ABSENT' -x 'harness error'
chk tsnoop '^NOTRUN: check 12 \(F5\): More submenu route failed' -x 'harness error'
chk sf5unstable '^NOTRUN: check 12 \(F5\): reading-view probe unqualified' 'swipe budget \(6\) reached WITHOUT dump stability' -x '^FAIL: check 12 \(F5\)' -x 'harness error'
chk sf5absent '^NOTRUN: check 12 \(F5\): reading-view probe unqualified' 'viewport stable across a swipe .* but bottom NOT established' -x '^FAIL: check 12 \(F5\)' -x 'harness error'
chk f5noact '^NOTRUN: check 12 \(F5\): Save offline activation UNCONFIRMED' -x '^FAIL: check 12 \(F5\)' -x 'harness error'
chk f5noread '^NOTRUN: check 12 \(F5\): app REFUSED the save \(offline_save_none' -x '^FAIL: check 12 \(F5\)' -x 'harness error'
chk f6noentry '^NOTRUN: check 12 \(F6\): field/keyboard route UNEXERCISED' -x '^FAIL: check 12 \(F6\)' -x 'harness error'
chk runasfail '^NOTRUN: check 12 \(F1\): store readback blind' -x 'harness error'
# F7 dispatched-action-class + two-sample readback verdicts (v470): the Move PASS requires the observed
# cls=act.rl.move AND both timed store readbacks fitting; loss/duplication at EITHER sample can never become PASS.
chk f7move '^PASS: check 12 \(F7\): link saved for later.*cls=act.rl.move confirmed' -x 'harness error'
chk f7wrongcls '^FAIL: check 12 \(F7\): store state fits a move but the dispatched act cls=\[act.rl.rm\] is NOT act.rl.move' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk f7nocls '^FAIL: check 12 \(F7\): store state fits a move but the dispatched act cls=\[none\] is NOT act.rl.move' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk f7malcls '^FAIL: check 12 \(F7\): store state fits a move but the dispatched act cls=\[act.other\] is NOT act.rl.move' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk f7idxcls '^FAIL: check 12 \(F7\): store state fits a move but the dispatched act cls=\[act.rl.rm.0\] is NOT act.rl.move' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk f7still '^NOTRUN: check 12 \(F7\): entry still in read-later' -x '^PASS: check 12 \(F7\)' -x '^FAIL: check 12 \(F7\)' -x 'harness error'
chk f7loss '^FAIL: check 12 \(F7\): entry LOST from BOTH stores \(sample1=loss sample2=loss' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk f7dup '^FAIL: check 12 \(F7\): entry present in BOTH stores \(sample1=dup sample2=dup' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk f7loss2 '^FAIL: check 12 \(F7\): entry LOST from BOTH stores \(sample1=fit sample2=loss' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk f7dup2 '^FAIL: check 12 \(F7\): entry present in BOTH stores \(sample1=fit sample2=dup' -x '^PASS: check 12 \(F7\)' -x 'harness error'
chk f7late '^NOTRUN: check 12 \(F7\): readbacks DISAGREE \(sample1=still sample2=fit' -x '^PASS: check 12 \(F7\)' -x '^FAIL: check 12 \(F7\)' -x 'harness error'
chk f7badxml '^NOTRUN: check 12 \(F7\): store readback evidence UNQUALIFIED' -x '^PASS: check 12 \(F7\)' -x '^FAIL: check 12 \(F7\)' -x 'harness error'
chk f7nofile '^NOTRUN: check 12 \(F7\): store readback evidence UNQUALIFIED' -x '^PASS: check 12 \(F7\)' -x 'harness error'
echo "scroll-fixture failures: $FAILS"; [ $FAILS = 0 ]
