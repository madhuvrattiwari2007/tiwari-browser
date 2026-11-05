# Consolidated functional device pass - remaining capture/non-persistence samples (ride-along scope, v435)

Purpose: document exactly which protected-page evidence samples remain, so they ride along on ONE future consolidated functional device pass (emulator, API 36, SWWR, test config) instead of tiny isolated runs. Nothing here is authorized as a run; main owns run/release gates. Every sample below is corroborating evidence on test config, never a shipped-default or hardware claim, and none of it alone closes the user's "ALL tests pass" release gate.

## G2 - FLAG_SECURE screencap-black sample (per page)
What run 44/45 already showed: a screencap of a FLAG_SECURE page is all-black in the app region (corroboration that the flag is active at capture time), with only the system/nav strip faint. Remaining: a per-page black-capture SAMPLE across the 20 SECURE_OK pages while they are served through the secure transport, to confirm no page accidentally renders outside the protected window.
- Sample set: all 20 SECURE_OK pages (4 sensitive native: notes/offline/passgen/tabs; 12 private-data: history/bookmarks/read_later/closed/sessions/downloads/reminders/perms/blocked/homepage/privacy/browsing; 4 tools: calc/linkclean/qrcode/startsites). Capture one screenshot per page at served+ready state, same navigation/identity chain as run 45 (resolved-name, port_accepted order, doc_reply bytes, ready bound).
- Acceptance per page: app-region pixels all-black (max pixel 0 in the app region rows) AND page identity verified from the harness log (not from pixels - black frames carry no identity). Nav/system strip may be non-black; that is out of region.
- Cost note: 20 screencaps + pulls add roughly 60-120s inside the run; must fit the 570s script budget alongside the functional checks, or the sample set is trimmed to a declared subset and the rest stay NOTRUN honestly.

## G3 - private-mode non-persistence sample (per data category)
Remaining: after exercising each private-data page inside a private session, cold-restart the app and verify the private session left NOTHING behind in the NORMAL profile stores. One sample per category:
- history (no private URL in history store), bookmarks (no entry), read_later (no entry), closed/sessions (no private tab records), downloads (no record), reminders/perms/blocked/homepage/privacy/browsing (no preference or list mutations attributable to the private session), offline (no saved file), notes (no note), passgen (no persisted password - generation is transient by design), tabs (private tab list wiped on close).
- Acceptance per category: a store readback (file/prefs dump via run-as on the debuggable test build, or in-app page listing) showing the pre-session baseline equals the post-restart state for that category. Diff empty = sample passes. Any residue = genuine defect, fix in scope, requalify.
- Method note: readbacks are store-level evidence, not pixels; that is appropriate here because the claim is about persistence, not rendering. Device/emulator evidence still test-config only.

## Explicitly out of scope for the ride-along
- No production enablement, no release rebuild, no new CI authorization implied.
- No pixel-based identity claims; identity always from logs/instrumentation.
- 192-action functionality counting stays with main; these samples do not count as feature acceptance.
