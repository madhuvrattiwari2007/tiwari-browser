# v484 harness repairs (2026-11-06) - LOCAL audit of CUR run 42154142076, authorized local-only then backup-preservation
Base: test-v338 @ 2d29a4b (v483b). Four changed files + five new fixtures; no app-source changes.
- tools/ui.py: label-anchored input binding for FIELD/fieldread (bind label, nearest clickable+focusable node below it, left-aligned, same WebView; rc=1 no candidate, rc=2 ambiguous). The shared coordinate correction is UNCHANGED (it was never absent - the defect was FIELD-mode node SELECTION, which preferred an EditText that never exists for Gecko web inputs and fell back to label/description text nodes).
- tools/emu-secure.sh: f5readview (identity-bound scrolled reading-view probe, per-probe immutable dumps f5_read_N.xml); tapact per-variant tap-time dump preservation (out/tapact_<label>_v<variant>.xml).
- tools/test/stagef-stub.sh: model updated to real CUR a11y shapes (label+input pairs, reading view with Back + article + Delete below the fold).
- tools/test/ui-map.sh + tools/test/fixtures/cur_*: regressions against the REAL CUR run 42154142076 tapfield dumps (input binding, typed-readback binding, seed-content refusal, untyped refusal, ambiguity rc=2).
Requal at backup time: ui-map/stagef-scroll/stagef-replay/stagef-pr/f7-store-count/stage-filter-audit all 0 failures; check-stages validates EXT_ONLY=1 STAGES=FM.
Audit conclusions: see REPAIRS-v484.md in the parent report; seed origin = harness's own TEST_SEED_NOTES(60)/TEST_SEED_BIG_NOTES(3) intents (MainActivity.kt:1101-1102, TEST_BUILD only).
