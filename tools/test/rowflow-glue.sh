#!/bin/bash
# rowflow-glue.sh - editorwait identity-chain glue against CUR3-derived fixtures.
# Runs the REAL editorwait (extracted from tools/emu-secure.sh) against fixture dumps:
# the inline-editor identity = EditText prefilled with the marker + a GROUNDED Delete (ui.py act).
set -u
cd "$(dirname "$0")/../.."
ST=$(mktemp -d); trap 'rm -rf "$ST"' EXIT
mkdir -p out; : > out/steps.txt
sed -n '/^# v459: bounded scroll readbacks/,/^# end-of-scroll-helpers$/p' tools/emu-secure.sh > "$ST/helpers.sh"
grep -q '^editorwait()' "$ST/helpers.sh" || { echo 'helper extraction FAILED'; exit 2; }
FIX=""
dump(){ cp "$FIX" out/ui.xml; }
A(){ return 0; }
nap(){ :; }
fails=0
chk(){ if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1 (want $3 got [$2])"; fails=$((fails+1)); fi; }
source "$ST/helpers.sh"

FIX=tools/test/fixtures/cur3_note_editor_synth.xml
editorwait "SAMPLE-fixture-not-real-F2" 'tiwari://notes' >/dev/null 2>&1; chk 'editorwait confirms editor identity (prefilled EditText + grounded Delete)' "$?" 0

FIX=tools/test/fixtures/cur3_note_row_exposed_synth.xml
editorwait "SAMPLE-fixture-not-real-F2" 'tiwari://notes' >/dev/null 2>&1; chk 'editorwait refuses when NO editor (4 polls, dumps preserved)' "$?" 1

FIX=tools/test/fixtures/cur3_f5_delete_zerosize.xml
editorwait "SAMPLE-fixture-not-real-F2" 'tiwari://notes' >/dev/null 2>&1; chk 'editorwait fail-closed on page identity loss' "$?" 3

FIX=tools/test/fixtures/cur3_note_editor_synth.xml
editorwait "OTHER-marker-never-typed" 'tiwari://notes' >/dev/null 2>&1; chk 'editorwait refuses an editor prefilled with a DIFFERENT value' "$?" 1

echo "rowflow-glue failures: $fails"; [ $fails -eq 0 ]
