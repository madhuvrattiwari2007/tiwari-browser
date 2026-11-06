# Release acceptance plan v1 (LOCAL planning, no CI) - 2026-11-06 12:41 IST
Per main 12:40: actual timings, minimal nonredundant coverage, distinct scopes, honest production-byte testability.

## A. ACTUAL stage timings (preserved runs, script elapsed seconds)
- Prelims (boot->install->launch->identity->ext): ~104s (CUR7: stage F begin +104s)
- F stage: 221s actual (CUR7; need-budget sum 155s)
- FM full 7 samples (no single recent run): cur2 (F5,F6,F2,F7) ~351s stage + CUR6 (F1,F4,F8) ~153s stage => ~500s stage
- P (20-page consolidated): ~394s stage (run45 498s total)
- C: ~123s stage (run44 227s total)
- R/W/K/5b/X/L: no isolated recent runs; legacy combined baselines 448-582s total (run33/36/42, pre-EXT_ONLY)
ARITHMETIC: F+FM = 104+221+500 = ~825s > 570s script cap. A single consolidated F+FM run CANNOT fit the
current caps; all-stages on one byte-set is impossible in one job. Split is mandatory, minimal coverage below.

## B. Remaining gates + MINIMAL nonredundant coverage
1. DEBUG tier: only F3 nonpersistence unsettled. ONE STAGES=F EXT_ONLY=1 run with v493 (tray fix): CUR7 shape
   325s script / ~11 job-min / ~$0.05 public-rate estimate. No FM redo (F1-F8 settled on current bytes).
2. ARTIFACT tier (local, $0, no device): build signed release APK (vc53, vault keystore) + existing
   tools/verify-release-apk.sh (signer pin, package, vc, minSdk>=26, launchable, no autofill, no TEST_*
   components, ABIs/assets) + host suite (340 classes/1243 tests, closed on current app source).
3. RELEASE-BYTES device tier (NEW harness branch, local until authorized) - see C.
4. API spread (Android 8-17): main's outstanding decision; all plans above are API36-only.

## C. Production-byte (TEST_BUILD=false) testability - NO app security/diagnostic changes
Verified gating: Cfg.TEST_BUILD = BuildConfig.DEBUG && BuildConfig.TEST_SECURE; release build NOT debuggable
(build.gradle.kts:35) => TIWARI_EVIDENCE silent AND run-as impossible (store corroboration = UNKNOWN, never
empty - already the harness semantic). Build identity must be derived from the APK (aapt badging +
signer pin + debuggable=false asserted), NOT from a silent probe: on a diagnostic-ENABLED build, silence
remains fatal/meaningful (current waitev||fatal behavior stays for debug).
CAN positively test on production bytes (genuine user-visible outcome evidence):
- install/launch/foreground; build identity from the APK itself
- typed-address in-tab serving for all 40 listed addresses: identity-guarded CONTENT-MARKER checks in dumps
  (each secure page/doc has distinctive user-visible strings) with bounded dump polling instead of event waits
- menu-row routes open their real surfaces (incl. native HistoryActivity - same LocalHistory store)
- cold-restart persistence via UI readback (control row present post-restart; private row absence only counts
  when its visit's identity is positively proven - see below)
- refusal in a private tab ONLY when the refusal toast is positively CAPTURED in a dump (bounded polls;
  captured=PASS, not captured=NOTRUN; a missing/transient toast is never disproof)
- F8 black captures + owner pixel inspection (no diagnostics needed)
CANNOT positively test on production bytes (stays debug-tier evidence; release tier reports NOTRUN with the
verified-debuggable=false reason, never FAIL, never manufactured PASS):
- Port internals (port_accepted/doc_reply bytes), msg_ok ready, secure_private_refused event, pagestop
  priv=true lineage, clipboard_readback, secure_flag events, FailGuard internals
- private-tab identity: a11y addr trust is DISPROVEN (run49/50); any independent UI identity must be
  positively qualified against those preserved contradictory cases BEFORE use; default NOTRUN
- run-as store corroboration: UNKNOWN on release (stated), never "empty store"

## D. Scopes kept distinct
- Artifact creation+signing: local gradle assembleRelease + vault keystore + verify-release-apk.sh. $0, no user.
- Installation on the test emulator: inside the release-tier CI run under the billing gate.
- User delivery: main owns (WhatsApp), only after the user's ALL-tests-pass gate. No APK leaves without it.
- Spending: none anywhere; included allowance only; billing gate before every push.

## E. Harness work remaining (local, next)
1. Build-identity branch on aapt debuggable (release: assert false + signer pin; debug: current fatal-on-silence)
2. UI-only readiness helper (identity-guarded dump polling) for the release tier
3. Refusal toast-capture positive-only rule
4. Private-identity qualification against run49/50 preserved contradictions (default NOTRUN)
5. NOTRUN degradation wording: "diagnostics unavailable on this build (verified debuggable=false)"
