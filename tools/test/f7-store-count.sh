#!/bin/bash
# F7 store-readback regression (run56): real-XML-parser evaluation of exact preference keys,
# full fixture identity (exact u match), fail-closed on malformed/duplicate/non-JSON evidence.
cd "$(dirname "$0")/../.."; FAILS=0
chk(){ local n=$1 f=$2 want=$3; local OUT; OUT=$(python3 tools/f7prefs.py "tools/test/fixtures/$f" 2>/dev/null); local rc=$?
  if [ "$OUT" = "$want" ]; then echo "ok   $n ($OUT)"; else echo "FAIL $n (got [$OUT] rc=$rc, want [$want])"; FAILS=$((FAILS+1)); fi; }
chkbad(){ local n=$1 f=$2; local OUT; OUT=$(python3 tools/f7prefs.py "tools/test/fixtures/$f" 2>/dev/null); local rc=$?
  if [ $rc -eq 2 ] && [ -z "$OUT" ]; then echo "ok   $n (fail-closed rc=2, no verdict)"; else echo "FAIL $n (rc=$rc out=[$OUT], want rc=2 and no stdout verdict)"; FAILS=$((FAILS+1)); fi; }
chk fit      f7_prefs_fit.xml      'RL=0 BM=1 rl_key=present rl_total=0 bm_key=present bm_total=1'
chk dup      f7_prefs_dup.xml      'RL=1 BM=1 rl_key=present rl_total=1 bm_key=present bm_total=1'
chk loss     f7_prefs_loss.xml     'RL=0 BM=0 rl_key=present rl_total=0 bm_key=present bm_total=0'
chk baseline f7_prefs_baseline.xml 'rl_key=absent bm_key=absent'
chkbad malformed f7_prefs_malformed.xml
chkbad dupkey    f7_prefs_dupkey.xml
chkbad badjson   f7_prefs_badjson.xml
echo "f7-store-count failures: $FAILS"; exit $FAILS
