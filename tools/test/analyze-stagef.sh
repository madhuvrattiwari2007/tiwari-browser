#!/bin/bash
# analyze-stagef.sh LOGCAT - tag-aware stage-F evidence extraction from a captured logcat (run 51+).
# Reads BOTH real tags: TIWARI (pagestop) and TIWARI_EVIDENCE (TestEvidence). Prints raw evidence lines only;
# every verdict interpretation stays manual. Never asserts app claims by itself.
L=${1:?logcat file}
tiwari(){ awk -v T="TIWARI" '$5 ~ /^[VDIWEA]$/ { t=$6; sub(/:$/, "", t); if (t == T) print }' "$L"; }
evid(){ awk -v T="TIWARI_EVIDENCE" '$5 ~ /^[VDIWEA]$/ { t=$6; sub(/:$/, "", t); if (t == T) print }' "$L"; }
echo "=== intents (private/new tab) ==="; grep -n 'SHORTCUT_PRIVATE_TAB\|SHORTCUT_NEW_TAB\|force-stop' "$L" | head -8
echo "=== TIWARI pagestop priv=true (identity lineage candidates) ==="; tiwari | grep 'pagestop' | grep 'priv=true'
echo "=== TIWARI pagestop priv=false (first/last 3) ==="; tiwari | grep 'pagestop' | grep 'priv=false' | sed -n '1,3p'; tiwari | grep 'pagestop' | grep 'priv=false' | tail -3
echo "=== secure_private_refused ==="; evid | grep 'secure_private_refused'
echo "=== msg_ok op=ready page=history ==="; evid | grep 'msg_ok op=ready page=history'
echo "=== doc_reply page=history ==="; evid | grep 'doc_reply.*page=history'
echo "=== hist_build / hist_read_err ==="; evid | grep 'hist_build\|hist_read_err'
echo "=== port_accepted count ==="; evid | grep -c 'port_accepted'
echo "=== pids seen ==="; awk '$5 ~ /^[VDIWEA]$/ && ($6=="TIWARI" || $6=="TIWARI_EVIDENCE:") {print $3}' "$L" | sort -u | tr '\n' ' '; echo
echo "=== any priv=true pagestop pids (concurrency check: all pids with private loads) ==="; tiwari | grep 'priv=true' | awk '{print $3}' | sort -u | tr '\n' ' '; echo
