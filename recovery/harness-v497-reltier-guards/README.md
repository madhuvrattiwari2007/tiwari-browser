# v497 - structural DIAG guards for the release tier (REL_TIER false-FAIL/false-PASS removal)

Design doc + inventory: recovery/harness-v496-navid/RELTIER-SWEEP.md (v496 commit 5a1d5ab).

Changes (vs the v496 tree):
1. badt(): tier-aware verdict - DIAG=0 records NOTRUN ("[release tier: diagnostic evidence unavailable
   by build design - NOTRUN, not a failure]"), DIAG=1 records bad. Applied at 35 evidence-dependent
   verdict sites across stages (check 1, 3/4, 3b x2, 9a, port drop x4, paging x4, bytecap x4, fullscreen x3,
   9b, 6/7 x2, 9c, clipboard x2, check 11 x3, F4 readback, F refusal, pixel A/B x4).
2. waitev() fails fast on DIAG=0 - evidence can never arrive on release bytes; this is also what makes the
   two baseline-equality ok sites (check 3b stale/private) STRUCTURALLY unreachable on release (both are
   dominated by waitev gates), closing the false-PASS class without special-casing.
3. ui.py: hint= matching exists ONLY in the new dedicated mode 'hint' (used by navtyped start-page
   identification). General text/cd/rid matching never reads hint= - the first version (hint in general
   matching) REGRESSED ui-map (hit-set changes on CUR fixtures: wrong winner, defeated ambiguity
   fail-closed) and was reverted the same hour; ui-map pins the safe semantics (50 oks).
4. stagef-stub.sh: new 'relworld' scenario (DIAG=0, TIWARI_EVIDENCE emissions suppressed at emit()) with
   explicit assertions: zero FAIL; F refusal + F3 nonpersistence degrade to NOTRUN; NO evidence-dependent
   PASS (refusal/nonpersistence checked by name); UI-derived F3 control + F3 readback (via histui_rel)
   must STILL PASS (over-degradation is a violation too). RELWORLD-SUMMARY: violations=0.
5. Kept as bad (real app-violation verdicts, UI/store-derived or unreachable-but-correct): refusal
   violations (notes/history loaded after refusal), port re-accept after task removal, F3 store/pid/UI
   contradiction chain (already release-safe via FRUNAS probe: store UNKNOWN never counted as empty),
   scrolfind/tapact harness-error verdicts, all FM-sample UI verdicts.

Already release-safe before v497 (verified during the sweep): all 7 fbind identity-binding gates record nr;
F3 nonpersistence HR=0 records nr; FRUNAS run-as probe -> FST=skipped -> honest nr, never empty-store proof.

Local qualification on this tree: 12 test scripts + 6 stagef-stub scenarios ALL green (incl. relworld
violations=0). Harness-only; no device run. CUR10 (v496, debug F) remains the latest device evidence.
