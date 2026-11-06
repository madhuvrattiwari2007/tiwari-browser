#!/bin/bash
# tapact-glue.sh - exercises the REAL tapact bash glue extracted verbatim from ../emu-secure.sh
# (the stagef stub OVERRIDES tapact, so it can never test this glue). Fixture-backed adb responses.
# Covers: actual-button selection at grounded coords, immutable deciding dump, acknowledgment success,
# no-ack NOTRUN (rc=1), ambiguous/invalid fail-closed (rc=3, ZERO taps), no blind coordinate variants.
cd "$(dirname "$0")/../.."; ROOT=$PWD; fails=0
chk(){ if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1 - want [$3] got [$2]"; fails=$((fails+1)); fi; }
# extract the exact tapact bytes from the harness
awk '/^tapact\(\)\{ local label/,/^  return 1; \}$/' tools/emu-secure.sh > /tmp/tapact-real.sh
grep -q 'tools/ui.py out/ui.xml "$label" act' /tmp/tapact-real.sh || { echo "FAIL extraction"; exit 1; }
ST=$(mktemp -d); mkdir -p $ST/out; ln -s $ROOT/tools $ST/tools; cd $ST
PKG=com.tiwari.browser.one; unset TAPSHOT PIXEL; START=0; SECONDS=1
nap(){ :; }; shot(){ :; }; dump(){ cp "$FIX" out/ui.xml; return 0; }
ev(){ local c; c=$(cat $ST/evc 2>/dev/null); echo "${c:-0}"; }
source /tmp/tapact-real.sh

# scenario 1: ack on the grounded tap -> rc=0, exactly one tap at the Save button coords, dump preserved
FIX=$ROOT/tools/test/fixtures/cur2_save_act.xml; rm -f $ST/taps $ST/evc; : > out/steps.txt
A(){ case "$*" in *"input tap 130 997"*) echo "tap 130 997" >> $ST/taps; echo 1 > $ST/evc;; *"input tap"*) echo "WRONG $*" >> $ST/taps;; esac; }
tapact "Save" >/dev/null 2>&1; rc=$?
chk 'ack: rc=0 when op=act follows the grounded tap' "$rc" '0'
chk 'ack: exactly one tap, at the grounded Save coords' "$(cat $ST/taps 2>/dev/null)" 'tap 130 997'
chk 'ack: deciding dump preserved immutably' "$(cmp -s out/tapact_Save_act.xml "$FIX" && echo same || echo diff)" 'same'
grep -q 'op=act seen' out/steps.txt; chk 'ack: acknowledgment logged' "$?" '0'

# scenario 2: no acknowledgment -> rc=1 NOTRUN, one tap, honest line
rm -f $ST/taps $ST/evc; : > out/steps.txt
A(){ case "$*" in *"input tap"*) echo "$*" >> $ST/taps;; esac; }
tapact "Save" >/dev/null 2>&1; rc=$?
chk 'noack: rc=1 (activation unconfirmed, route not exercised)' "$rc" '1'
chk 'noack: exactly one tap issued' "$(wc -l < $ST/taps)" '1'
grep -q 'no op=act within ~12s' out/steps.txt; chk 'noack: honest unconfirmed line logged' "$?" '0'

# scenario 3: ambiguous real dump -> rc=3, ZERO taps
FIX=$ROOT/tools/test/fixtures/cur2_clean_act_dup.xml; rm -f $ST/taps; : > out/steps.txt
tapact "Clean" >/dev/null 2>&1; rc=$?
chk 'ambiguous: rc=3 fail-closed' "$rc" '3'
chk 'ambiguous: zero taps issued' "$(cat $ST/taps 2>/dev/null | wc -l)" '0'

# scenario 4: invalid XML -> rc=3, ZERO taps
printf 'not xml at all' > $ST/bad.xml; FIX=$ST/bad.xml; rm -f $ST/taps; : > out/steps.txt
tapact "Clean" >/dev/null 2>&1; rc=$?
chk 'invalid dump: rc=3 fail-closed' "$rc" '3'
chk 'invalid dump: zero taps issued' "$(cat $ST/taps 2>/dev/null | wc -l)" '0'

echo "tapact-glue failures: $fails"; [ $fails -eq 0 ]
