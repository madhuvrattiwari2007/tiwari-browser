# Harness v492 (LOCAL, unpushed): FMSUB requested-leg disposition + audit reachability - 2026-11-06
Trigger: CUR6/run-42174012946 - FMSUB=F1,F4,F3,F8 under STAGES=FM produced ZERO F3 lines (silence, not even
NOTRUN). Root cause: fmon() pattern-matches sample names, F3 is not an FM sample (it executes under the F
stage token), and nothing validated FMSUB. Harness/request scope error - never an app result. Main 12:08:
fix locally, no CI authorization.

## Changes (tools/emu-secure.sh, tools/check-stages.sh, tools/test/stage-filter-audit.sh)
1. emu-secure.sh: post-stage requested-leg disposition guard - for an EXPLICIT FMSUB, every token gets a
   verdict: unknown token (F3 named explicitly: runs under STAGES=F) or STAGES-lacks-FM => explicit NOTRUN
   marked "scope error - harness/request, not an app result". FMSUB unset = samples not requested = silent
   by design. Known+reachable samples unchanged (their fmon/need lines already fire).
2. check-stages.sh: FMSUB validated pre-device (fail fast, free): unknown token rejects; FMSUB set while
   STAGES lacks FM rejects.
3. stage-filter-audit.sh: run() takes an FMSUB arg; f_only asserts the full F-leg inventory with gate-aware
   rules (top-level legs always emit; conditional legs require their gate's verdict line); new scenarios
   fm_fmsub_f3 (explicit F3 disposition under FM), fmsub_no_fm (F1 requested under STAGES=F), fmsub_validator
   (check-stages unit checks: F1,F3 reject; FMSUB-without-FM reject; valid FM scope accept; F,FM+F3 reject;
   plain F accept).

## Exact F-stage enumeration (what STAGES=F executes - verified source + stub)
0. Prelims (any STAGES): install, launch, build identity, extension handshake.
1. F||FM shared prologue ("stage F: begin"): RID/fixture URLs, fbind/fread/histui defs, run-as probe,
   baseline store capture (f_base_history.json, f_base_tiwari.xml).
2. check 12 (F3 control) - need 30: normal-tab privmark fixture visit; body marker + no-private-indicator.
3. check 12 (F3 readback) - need 35, gated on control PASS: identity-guarded scrolling history readback +
   pre-restart run-as store corroboration (f_pre_history.json).
4. check 12 (F refusal + F3 private) - need 50: private-tab identity via FRESH priv=true pagestop lineage;
   tiwari://history refusal probe (fresh secure_private_refused, no fresh ready); private fixture visit.
5. check 12 (F3 restart+readback => F3 nonpersistence verdict) - need 40: force-stop cold restart (pid
   proof), fresh normal tab, history render wait, exhaustion-bounded identity-guarded scroll (max 8 swipes),
   post-restart store read + baseline diff.
6. Tail (any STAGES): requested-stage begin/end reachability loop, FMSUB disposition guard (new), standing
   NOTRUNs (check 7 / 3b / 10 / release-flags), summary.
NOT executed under F: FM samples F1/F5/F6/F2/F4/F7/F8, P, R/W/K/5b/C/X/L checks.

## Smallest genuine F3 scope + cost
STAGES=F, EXT_ONLY=1, FMSUB unset. No sub-F3 filter exists; F3 is one indivisible stage. Cost baseline:
run51 (last F-only, older harness) elapsed=341s; v491/v492 F chain structurally identical + prologue, so
est. ~340-420s < BUDGET=570 and inside the 16-min step cap. Public-rate estimate ~6-7 Linux minutes
(~$0.05) - estimate only, never a posted-cost claim.

## Local qualification (2026-11-06 12:11-12:14 IST, all LOCAL, no CI)
- stage-filter-audit.sh: AUDIT-SUMMARY failures=0 (15 scenarios incl. the 3 new ones) - final log attached.
- stagef-stub.sh: 47/47 scenarios rc=0 (happy nowrite norefuse samepid cleanbad runasfail f5noact f6noentry
  f5noread tsnoop tsoffscreen tsstuck restoreprivate sfbelow sfexhaust sfdumpfail sfidlose sfbound
  sfdestructive sfuntop sf5unstable sf5absent stalepriv delayedpriv replay replaystale f4nogen f4nocopy
  f4noclip f7move f7wrongcls f7nocls f7malcls f7idxcls f7still f7loss f7dup f7loss2 f7dup2 f7late f7badxml
  f7nofile webnomark oldstyle prscroll prgap prlost).
- Driver suites: tapact-glue, rowflow-glue, stagef-scroll, stagef-replay, stagef-pr, f7-store-count,
  ui-map - all GREEN.
- bash -n syntax clean on all three edited files.
Stub evidence qualifies the HARNESS only; no app claims.
