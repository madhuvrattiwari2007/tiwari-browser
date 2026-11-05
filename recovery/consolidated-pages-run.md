# Consolidated 20-page secure-transport device run - design + measured budget (v433, pre-authorization)

Main 18:47 constraints honored: local prep only, no CI; measured-cost budget inside 570s;
per-page identity; UI vs synthetic distinction; benign non-account actions only; honest
incomplete-run outcomes; production-mode/final-artifact qualification tracked separately.

## 1. Measured cost anchors (API 36 emulator, from run-42/run-43 archives)

Run 42 (full EXT, 7 stages, 463s): boot+install+launch+onboarding+settle+server = +0..139s
FIXED OVERHEAD ~140s. First secure-page cycle (nav + port + recents shots) ~55s.
Kill/relaunch cycles ~27-47s. C-stage single page with tap attempts ~70s. Screencap ~1-4s.
Run 43 (C-only, 254s): same ~97s to first evidence; tap re-dump cadence 5s; navtyped
(type+Enter+verify) ~10-20s under load.

Derived per-page costs (measured, not guessed):
- navtyped (address-bar typing + verify): 15s/page
- in-app route via tiwari://list tap (openInternal -> secure URL, same routing code): ~8s/page
- port cycle (accept + doc_reply + op=ready, resolved page name logged): ~6s/page
- uiautomator dump (only where needed): ~5s
- one benign act round-trip: ~8s
- screencap: ~2s

## 2. Feasible budget inside 570s

Full address-bar typing for all 20 pages = 140 + 20x(15+6) = 560s BEFORE any act/sample -
not feasible with margin. Proposed mix (typing path already proven for notes/passgen in
runs 42/43; the routing code path is identical for list taps):

- Fixed overhead:                                        140s
- 2 typed address-bar pages (notes + one private-data):   70s  (UI path proof)
- 18 pages via tiwari://list taps:                       144s  (18 x 8s)
- Port cycle + identity per page (20 x 6s):              120s
- Benign act sample on 5 pages (5 x 8s):                  40s
- 2 FLAG_SECURE screencap samples (black by design):       4s
- Private-mode sample (1 page, no history/session):       30s
Total ~548s, margin ~22s. HONEST INCOMPLETE-RUN RULE: pages not reached when the budget
exhausts are reported NOTRUN per page with the reached/unreached list; a partial run never
counts unreached pages as served and never auto-retries in the same job.

## 3. Per-page identity rules (no generic-ready counting)

- Evidence lines log the RESOLVED page name only after SecureDocs' fixed PAGES-map lookup
  AND a non-null buildSecure for that page; page text never appears in evidence (privacy
  rule stands: booleans/lengths/resolved-names only).
- Sequence binding: doc_reply/op=ready for page=<name> counts only if it arrives after that
  page's navigation and before the next navigation; each page counted exactly once
  (card-once rule from RealTabsPagingTest applied to pages).
- Address identity: the extension URL is base?p=<name> with the fixed name pattern
  (host-tested in SecurePrivatePagesTest); navtyped verifies the typed address landed.
- A page whose resolved name, sequence position, or address does not match is FAIL for
  that page, not a silent skip.

## 4. op=act sample: UI-performed vs synthetic, benign only

All acts go through the real page UI where the harness taps a control (like the passgen
Copy path), NOT synthetic port injection; where a control cannot be tapped reliably the
act is omitted for that page (NOTRUN-act, serving still counts via doc identity).
Benign read-only/sample actions only, all with SAMPLE-fixture-not-real data, e.g.:
calc.in "12*(3+4)" -> 84 in reply; bookmarks paging next/prev on a fixture list;
tabs segment switch on fixture tabs; notes list (no save); downloads filter cycle.
No account data, no writes beyond the fixture, no clipboard readback of user content
(passgen clipboard write is the TEST_BUILD hook path already used in stage C).

## 5. What this run would NOT establish (kept outstanding, per main)

- Production-mode enablement (SECURE_PAGES ship) and its own gates G1-G4 from
  in-tab-completion-path.md; this run is TEST_BUILD transport evidence only.
- Final-artifact qualification on release bytes (signing cert sha256 check, manifest,
  shipped-default flags, visual/pixel acceptance of the 192-action surface).
- Functional/visual acceptance of all 192 actions (source/host readiness != acceptance).
- SecureNotes/unused-kinds removal: OPTIONAL CLEANUP, recorded, not a gate, not in scope.

## 6. Stub plan (local, before any push)

tools/test/stubs/adb gains a generic secure-page scenario: address-bar or list-tap route
to each of the 20 pages returns port_accepted/doc_reply/op=ready page=<name> in sequence;
negative stubs: wrong-sequence ready, duplicate page, unresolved name -> FAIL paths.
tools/test-emu-secure.sh gains one scenario per page plus the identity/negative cases;
full local suite green before any authorization request.

## 7. Per-page identity table (address -> resolved Port name, from InternalPages.listed + nameOf)

history->history bookmarks->bookmarks read-later->read_later recently-closed->closed
sessions->sessions downloads->downloads reminders->reminders site-permissions->perms
blocked-sites->blocked homepage->homepage privacy->privacy browsing->browsing
notes->notes offline->offline password-generator->passgen tabs->tabs
calculator->calc link-cleaner->linkclean qr-code->qrcode start-sites->startsites

Typed address-bar sample: notes + history. List-tap route: the other 18.
Benign act sample (5): calc (calc.in -> 84), bookmarks (_pp.next/_pp.prev on fixture),
tabs (tabs.seg switch on fixture tabs), downloads (dl.kind filter cycle), notes (list only).
FLAG_SECURE screencap samples: passgen + history. Private-mode sample: bookmarks.

## 8. Measured overhead variability (11 archived runs, steps.txt anchors)

launch pidof-loop end: +53s (run33) to +106s (run41); post_onboarding forensic: +103s
(run33) to +160s (run41/run43). Fixed-overhead spread ~57s. Budget design uses 140s mean
and 160s P90: with all-list-tap navigation (typed-path proof already stands for
notes/passgen, runs 42-44) the plan is ~494s mean / ~514s P90 of 570s, margin ~56-76s.
The per-page budget guard (need 25) degrades to an honest NOTRUN tail on slow runs;
visited pages keep their per-page verdicts, unvisited pages are never counted.
