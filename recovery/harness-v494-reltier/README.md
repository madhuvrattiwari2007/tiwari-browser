# harness v494 (local, qualified 2026-11-06): release-tier foundation

Base: test-v338 @ 70f3a5d (v492). Combine with v493 (harness-v493-navtray) for device runs.

## What changed vs v492
- Diagnostic tier derived from the APK ITSELF: aapt badging application-debuggable line -> DIAG=1/0.
  Never from a silence probe (main-enforced: silence in a diagnostic-enabled build stays a fault;
  silence on verified non-debuggable bytes is by design).
- DIAG=1: identity gate enforced exactly as before (waitev build-identity || fatal).
- DIAG=0 (release bytes): no fatal; REL_TIER report line; identity from badging + offline signer pin;
  evidence-line checks degrade to NOTRUN (never FAIL); store corroboration UNKNOWN (no run-as).
- histui_rel: release-tier history readback - readiness = navtyped address acknowledgment + settling wait;
  same marker, never-scroll-unidentified, stability-equals-bottom guards as histui. A marker miss after an
  identified page scrolls to a STABLE bottom is a genuine not-rendered finding, not absence-from-silence.
- F3 readback caller branches histui/histui_rel on ${DIAG:-1} (default diagnostic: extraction stubs model debug).
- Stub aapt emits application-debuggable; SCEN=relaapt omits it.
- NEW tools/test/release-tier.sh: rel_debug + rel_release scenarios on the REAL script prelims.

## Local qualification (2026-11-06, this tree)
release-tier 0 | audit 0 | stagef-stub 5/5 | stagef-scroll 0 | stagef-replay 0 | stagef-pr 0 |
f7-store-count 0 | rowflow-glue 0 | tapact-glue 0.
Regression caught and fixed during qualification: bare $DIAG under set -u broke the extracted stage-F
block (30+6+3 fixture fails); fixed via ${DIAG:-1} default.

## NOT yet done (release tier sweep, next)
Per-check-site sweep: every ev/waitev-dependent verdict needs an explicit release-tier NOTRUN degrade
(site-by-site, not a global flag). Toast-capture refusal (positive-only). Private-identity qualification
vs preserved run49/50 contradictions. Per-route functional evidence tiers: doc-content-served vs
transport-readiness vs actual input/action/results (40 served != 20 tool checks). histui_rel is qualified
by construction + foundation tests; it has NOT run on a device or a stub stage-F world yet.
