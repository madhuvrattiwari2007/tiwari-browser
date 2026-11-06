#!/bin/bash
# ui.py coordinate-integrity tests: corrected web rows, unchanged native rows, zero-inset, fail-closed
# invalid/ambiguous geometry, stub-isolated fallback, geohit commanded-vs-event rejection (run55 real data).
cd "$(dirname "$0")/.." || exit 1
F=test/fixtures; R55=$F/f7_premove_ui.xml; fails=0
chk(){ if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1 - want [$3] got [$2]"; fails=$((fails+1)); fi; }
# corrected web rows from the REAL run55 dump (displaced web a11y: origin double-counted)
chk 'run55 web Move corrected' "$(python3 ui.py $R55 'Move to bookmarks')" '384 763'
chk 'run55 web Delete corrected' "$(python3 ui.py $R55 'Delete')" '384 865'
# native rows in the same dump stay UNCORRECTED (url bar EditText + top-level container)
chk 'run55 native url unchanged' "$(python3 ui.py $R55 'tiwari://read-later')" '310 110'
# valid zero-inset: aligned WebView inside srl -> no correction
chk 'zero-inset web row uncorrected' "$(python3 ui.py $F/zeroinset.xml 'Move to bookmarks')" '384 763'
chk 'zero-inset Delete uncorrected' "$(python3 ui.py $F/zeroinset.xml 'Delete')" '384 865'
# legitimate inset (wv strictly inside container) -> NOT corrected
chk 'legit inset NOT corrected' "$(python3 ui.py $F/inset.xml 'Move to bookmarks')" '384 763'
# fail-closed: invalid XML, no coordinates, rc=2 (device default)
out=$(python3 ui.py /tmp/uimap-invalid.xml 'x' 2>/dev/null); rc=$?
[ -n "$out" ] && rc=99
echo 'not xml at all' > /tmp/uimap-invalid.xml
out=$(python3 ui.py /tmp/uimap-invalid.xml 'PRIVMARK' 2>/dev/null); rc=$?
chk 'invalid XML fails closed (no output, rc=2)' "$rc|$out" '2|'
# stub-isolated fallback: explicit env enables legacy flat matching on non-XML
chk 'stub fallback explicit only' "$(TIWARI_UI_STUB=1 python3 ui.py /tmp/uimap-invalid.xml 'PRIVMARK' 2>/dev/null; echo rc=$?)" 'rc=1'
printf '<node text="PRIVMARK" bounds="[1,2][3,4]"/>' > /tmp/uimap-flat.txt
chk 'stub fallback flat match works' "$(TIWARI_UI_STUB=1 python3 ui.py /tmp/uimap-flat.txt 'PRIVMARK'; echo rc=$?)" '2 3
rc=0'
# ambiguous geometry: web content outside the verified srl container -> fail closed
out=$(python3 ui.py $F/ambiguous.xml 'Move to bookmarks' 2>/dev/null); rc=$?
chk 'ambiguous parent fails closed' "$rc|$out" '2|'
# no match stays rc=1 (ordinary absence)
python3 ui.py $R55 'No such row' >/dev/null 2>&1; chk 'absent row rc=1' "$?" '1'
# geohit commanded-vs-event integrity rejection on REAL run55 data
g=$(python3 geohit.py ~/tb/recovery/runlogs/run55/evidence/steps.txt 'geo=16,318,368,369 ev=192,369 vp=384,503,0 sr=1')
case "$g" in *'same-space event-in-fired-row=yes'*'device-mapped tap-in-fired-row=no'*'delta=153px'*) echo "ok   geohit run55 rejection shape";; *) echo "FAIL geohit run55 rejection shape - $g"; fails=$((fails+1));; esac

# FIELD-mode label-anchored input binding on the REAL CUR run 42154142076 dumps (the defect CUR exposed:
# selection fell to the label/description text node because Gecko web inputs are android.view.View with
# empty text, never EditText). Fixtures are the run's preserved tapfield pre-dumps.
chk 'CUR linkclean field binds the input, not the description' "$(python3 ui.py $F/cur_linkclean_field.xml 'Web address' field)" '384 595'
chk 'CUR notes field binds the input, not the label' "$(python3 ui.py $F/cur_notes_field.xml 'Add' field)" '384 716'
# fieldread binds the SAME input node: typed value confirms (derived fixtures: the real dump with the
# typed value injected into the bound input node only - derivation documented, node located by bounds)
chk 'fieldread typed value confirms on the bound input' "$(python3 ui.py $F/cur_notes_field_typed.xml '=Add' fieldread 'SAMPLE-fixture-not-real-F2'; echo rc=$?)" 'fieldread: marker present on the bound input node (text length 26; value never logged)
rc=0'
chk 'fieldread linkclean typed value confirms' "$(python3 ui.py $F/cur_linkclean_typed.xml '=Web address' fieldread 'example.com/x?utm_source'; echo rc=$?)" 'fieldread: marker present on the bound input node (text length 50; value never logged)
rc=0'
# seed/demo content can never satisfy the readback: the marker exists only in a list row, not the bound input
out=$(python3 ui.py $F/cur_notes_field_typed.xml '=Add' fieldread 'big note 3' 2>/dev/null); rc=$?
chk 'fieldread refuses seed-note content (rc=1, no output)' "$rc|$out" '1|'
# untyped dump readback refuses (no value on the input)
out=$(python3 ui.py $F/cur_notes_field.xml '=Add' fieldread 'SAMPLE-fixture-not-real-F2' 2>/dev/null); rc=$?
chk 'fieldread untyped input refuses' "$rc|$out" '1|'
# ambiguous binding (two candidate inputs at the same top edge) fails closed rc=2
out=$(python3 ui.py $F/cur_notes_field_ambig.xml 'Add' field 2>/dev/null); rc=$?
chk 'ambiguous field binding fails closed' "$rc|$out" '2|'

[ $fails -eq 0 ]

chk 'offscreen input never bound (rc=1)' "$(python3 ui.py $F/cur_notes_field_offscreen.xml 'Add' field 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'zero-size input never bound (rc=1)' "$(python3 ui.py $F/cur_notes_field_zerosize.xml 'Add' field 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'duplicate exact label anchors fail closed (rc=2)' "$(python3 ui.py $F/cur_notes_field_duplabel.xml 'Add' field 2>/dev/null; echo rc=$?)" 'rc=2'
chk 'two plausible inputs in the 48px band fail closed (rc=2)' "$(python3 ui.py $F/cur_notes_field_twoinputs.xml 'Add' field 2>/dev/null; echo rc=$?)" 'rc=2'

[ $fails -eq 0 ]

chk 'act binds the real Save button, not the saved-helper text' "$(python3 ui.py $F/cur2_save_act.xml 'Save' act)" '130 997'
chk 'act binds the real Clean button, not the link-cleaner url bar' "$(python3 ui.py $F/cur2_clean_act.xml 'Clean' act)" '136 709'
chk 'act never binds urlbar-only text (chrome excluded)' "$(python3 ui.py $F/cur2_clean_act.xml 'link-cleaner' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act never binds non-clickable helper text without a clickable ancestor' "$(python3 ui.py $F/cur2_save_act.xml 'saved' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act duplicate grounded targets fail closed (rc=2)' "$(python3 ui.py $F/cur2_clean_act_dup.xml 'Clean' act 2>/dev/null; echo rc=$?)" 'rc=2'
chk 'act missing target fails closed (rc=1)' "$(python3 ui.py $F/cur2_clean_act.xml 'Nonexistent' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act fully-offscreen target never bound (rc=1)' "$(python3 ui.py $F/cur2_clean_act_offscreen.xml 'Clean' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act never binds a zero-size node - CUR3 F5 Delete (presence is not visibility)' "$(python3 ui.py $F/cur3_f5_delete_zerosize.xml 'Delete' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act never binds a clipped viewport-edge sliver - CUR3 F2 note row' "$(python3 ui.py $F/cur3_note_row_sliver.xml 'SAMPLE-fixture-not-real-F2' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act binds a laid-out reading-view Delete row - CUR2 F5 positive control' "$(python3 ui.py $F/cur2_f5_delete_laidout.xml 'Delete' act)" '384 1038'
chk 'act binds the note row once EXPOSED - CUR3 dump, row bounds shifted in-viewport (geometry-derived synthetic)' "$(python3 ui.py $F/cur3_note_row_exposed_synth.xml 'SAMPLE-fixture-not-real-F2' act)" '384 912'
chk 'act duplicate note rows fail closed - CUR3-derived synthetic (rc=2)' "$(python3 ui.py $F/cur3_note_row_dup_synth.xml 'SAMPLE-fixture-not-real-F2' act 2>/dev/null; echo rc=$?)" 'rc=2'
# v490 confirm-selector matrix (CUR4 false-fail class: production selector path for BOTH actual confirm labels)
chk 'act binds the REAL notes confirm control by its FULL label - CUR4 device dump' "$(python3 ui.py $F/cur4_note_confirm_rendered.xml '=Delete this note?' act)" '384 447'
chk 'act partial = label NEVER binds the notes confirm (CUR4 defect class)' "$(python3 ui.py $F/cur4_note_confirm_rendered.xml '=Delete this note' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act confirm label refuses the ASK-only editor (ask-vs-confirm negative) - CUR4 device dump' "$(python3 ui.py $F/cur4_note_editor_ask.xml '=Delete this note?' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act binds the ask Delete in the editor (ask positive control) - CUR4 device dump' "$(python3 ui.py $F/cur4_note_editor_ask.xml '=Delete' act)" '384 917'
chk 'act notes confirm label refuses the offline page (wrong-page negative) - CUR3 device dump' "$(python3 ui.py $F/cur3_f5_delete_zerosize.xml '=Delete this note?' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act full offline confirm label fail-closed on zero-size row (presence is not actionable) - CUR2 device dump' "$(python3 ui.py $F/cur2_offline_confirm_zerosize.xml '=Delete this offline copy? The original page and Read later are not affected.' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act partial offline confirm = label NEVER binds (CUR4 defect class) - CUR2 device dump' "$(python3 ui.py $F/cur2_offline_confirm_zerosize.xml '=Delete this offline copy' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'act binds the full offline confirm once LAID OUT (CUR2-derived synthetic, bounds shifted in-viewport)' "$(python3 ui.py $F/cur2_offline_confirm_laidout_synth.xml '=Delete this offline copy? The original page and Read later are not affected.' act)" '384 1012'
echo "ui-map failures: $fails"
# F4 passgen selectors (main 11:35 IST): synthetic page derived from the REAL cur_linkclean_field.xml
# chrome/WebView/srl geometry with the page content replaced by the InternalDocs PASSGEN structure
# (title, s_pg_note containing "Copy" twice, Make a new one + Copy buttons in the REAL notes-editor
# clickable-container/inner/text pattern from the CUR4 device dump, checkbox row). SYNTHETIC content,
# REAL geometry - pins selector binding, not app behavior.
PG=$F/passgen_page_synth.xml
chk 'F4 act substring Copy binds the BUTTON, never the note text containing "Copy"' "$(python3 ui.py $PG 'Copy' act)" '410 529'
chk 'F4 act =Copy full label binds the button' "$(python3 ui.py $PG '=Copy' act)" '410 529'
chk 'F4 act =Make a new one full label binds the generate button' "$(python3 ui.py $PG '=Make a new one' act)" '181 529'
chk 'F4 act substring Make a new one binds the generate button' "$(python3 ui.py $PG 'Make a new one' act)" '181 529'
chk 'F4 act partial = label NEVER binds (CUR4 defect class)' "$(python3 ui.py $PG '=Make a new' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'F4 act note-only text (clipboard) is NEVER a tap target' "$(python3 ui.py $PG 'clipboard' act 2>/dev/null; echo rc=$?)" 'rc=1'
chk 'F4 act wrong-page control (Delete) absent' "$(python3 ui.py $PG 'Delete' act 2>/dev/null; echo rc=$?)" 'rc=1'

[ $fails -eq 0 ]
