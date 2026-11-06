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
