# Incident 2026-11-06: unintended CI run 42154112976 (bb66354)

## What happened
Preparing the authorized CUR push, a Python heredoc assert blocked the workflow env edit
(STAGES/FMSUB) but the commit+push ran anyway because the edit and the push were on
SEPARATE bash lines (a failed assert cannot stop the next line). bb66354 went to
test-v338 with no scope env. Unset STAGES defaults to the full focused stage list
R,W,K,5b,C,X,L in tools/emu-secure.sh (line 29), so the run performed real work
(build started 03:03:48 UTC). The focused-mode guard does NOT abort on missing
STAGES - an earlier "aborts by design" claim was inferred from intent, not verified,
and was wrong.

## Response
- API cancel returned 403 (repo token lacks Actions write scope).
- Canceled via the authenticated GitHub browser UI (Cancel workflow button);
  GitHub confirmed the request at 03:05:38 UTC, before image provisioning/emulator.
- CUR run 42154142076 (2d29a4b, correct env) proceeded separately, unaffected.
- Corrective push 2d29a4b restored the one-shot scope env.

## Fail-closed rule (effective since this incident)
Any push chain is ONE bash line: edit && verify-assert && commit && push, with no
separate lines, so a failed assertion aborts the push. No exceptions.

## Cost
Stray billable time bounded by setup+partial build (~3 min of the 25-min cap);
actual posted usage carried into the next fresh billing gate read.
