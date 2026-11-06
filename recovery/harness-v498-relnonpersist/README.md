# v498 (2026-11-06) - release-tier F3 nonpersistence readiness + private-visit decoupling
Two release gates found and reworked (local qualification only; test-v338 UNCHANGED at c66eb6e):
1. HR readiness gate (emu-secure.sh, F3 post-restart): was waitev(fresh ready page=history) only ->
   evidence-only, structurally NOTRUN on release. Now DIAG-branched: DIAG=1 keeps waitev; DIAG=0 polls
   FRESH dumps (max 12 tries / 25s) for POSITIVE rendered history-page identity (tiwari://history).
   Never a fixed delay, never generic absence; HR=0 -> nr unchanged. Verdict wording names the actual
   readiness source per tier.
2. FPRIVOK nested under FREF (evidence-only refusal chain) - a SECOND release gate discovered while
   qualifying gate 1. Decoupled: `FREF=1 OR DIAG=0`. On release the private fixture visit proves its own
   private identity via FRESH pagestop priv=true lineage (FP0->FP1; pagestop logging is unconditional,
   MainActivity.kt:948) + rendered marker - the same standard the debug path uses inside the block.
   The F REFUSAL verdict itself stays NOTRUN on release (badt), unchanged: refusal has no user-visible
   outcome signal (MainActivity.kt:3556) and no independent release path exists.
Stub: relworld now asserts F3 nonpersistence PASSes via rendered-identity readiness (and refusal stays
NOTRUN, control/readback still PASS, zero FAILs); NEW scenario relnoid (post-restart history identity
never renders) asserts nonpersistence stays NOTRUN, no FAIL. ${DIAG:-1} under set -u (first patch round
used bare $DIAG - caught by the stub battery).
Battery green: 13 test scripts + 6 stub scenarios (happy/relworld/relnoid/nowrite/norefuse/samepid).
analyze-stagef.sh is a logcat analysis tool (requires a logcat arg), not a battery script; unaffected.
Device truth: NONE. Release behavior on the signed vc53 bytes is established only by an actual
STAGES=F/EXT_ONLY=1 run (plan slice R1, recovery/COVERAGE-PLAN-v1.md @1094078).

## Addendum (same day): REL_TIER_LOGS positive log-access probe + refusal three-leg reconciliation
Prelims (release tier only) now positively probe log access before lineage-based verdicts can count:
bounded poll (10 x 2s) counting TIWARI pagestop lines via evp(); REL_TIER_LOGS line reports the count
(0 = lineage checks fail closed to NOTRUN by design; the probe itself is never a silence verdict).
Source proof for accessibility: pagestop = direct android.util.Log.i("TIWARI", ...) in onPageStop
(MainActivity.kt:948), NO Cfg.TEST_BUILD / BuildConfig gate; release buildType has isMinifyEnabled=false
isShrinkResources=false (build.gradle.kts:36) so no log stripping; adb logcat reads app Log.i regardless
of the application-debuggable flag. Contrast: secure_private_refused = TestEvidence.log, which is
`if (Cfg.TEST_BUILD)` (TestEvidence.kt:7) and TEST_BUILD = DEBUG && TEST_SECURE (Cfg.kt:18) -> silent on
release by build design. DEVICE TRUTH: pagestop-in-logcat on the signed vc53 bytes is proven only when R1
captures a nonzero count.
Refusal three-leg reconciliation (main 14:47): leg 1 private-context proof = AVAILABLE on release (fresh
pagestop priv=true lineage; the run49/50 disproof was of the A11Y addr identity, never of pagestop
lineage); leg 2 submitted-input proof = PARTIAL (navtyped grounds the typed URL + enter; the paired
normal-tab control produces pagestop + rendered identity on the same bytes; the refused attempt itself
has no per-attempt ack - port_accepted/doc_reply are TestEvidence); leg 3 tied fresh outcome =
UNAVAILABLE (PrivateRefused at MainActivity.kt:3556 has no effect except a TEST_BUILD-gated log; no
toast/navigation/state change; a post-submission dump showing the private home is baseline equality, the
v497 false-PASS class). A paired differential outcome test could establish the OUTCOME (history never
renders in a proven-private tab while it renders in a normal tab) but never the MECHANISM (gate refused);
verdict wording would be outcome-scoped and whether that satisfies the user's acceptance basis is main's
adjudication. Not implemented in v498.
release-tier.sh asserts REL_TIER_LOGS...: 0 in the stub world. Full battery green after the probe:
12 scripts + release-tier + 6 stub scenarios + render-wiring.
