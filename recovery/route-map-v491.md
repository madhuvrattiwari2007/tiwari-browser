# Internal-address route map (release acceptance) - v491 / current source c41530c app bytes (2026-11-06, CUR6-updated 12:15 IST)
Source of truth: InternalPages.kt (enum/table/listed), InternalDocs.kt:14-25 (SENSITIVE/PRIVATE_DATA/DONE/SECURE_OK),
SecureBridge.kt:31 secureOpenOf, MainActivity:3551 openInternal, Cfg.kt:18-24.

## Counts (current source, NOT the stale "33")
- 41 Page enum values; 40 listed canonical addresses; 43 resolve entries (40 canonical + 3 aliases:
  tiwari://experiments -> FLAGS, about:flags -> FLAGS, tiwari://credits -> ABOUT).
- CRASHES is the ONLY Page with no address: reached via About -> restarts dialog; tiwari://crashes is NOT in the
  resolve table (an unknown-address toast would answer it - verify on the consolidated run if wanted).

## Class A: secure-transport in-tab (20 pages) - SECURE_OK; full tool function in production (secure=true);
## private tabs refused per page (toast/native), PASSGEN excepted (in-tab allowed in private too).
| address | Page | current-byte device evidence |
|---|---|---|
| tiwari://notes | NOTES | F2 PASS CUR5 + F8 black capture CUR5 (owner-inspected) |
| tiwari://offline | OFFLINE | F5 PASS CUR5 + F8 black capture CUR5 (owner-inspected) |
| tiwari://password-generator | PASSGEN | F4 PASS CUR6 (current bytes) + F8 black capture CUR6 (owner-inspected) |
| tiwari://tabs | TABS | F8 black capture CUR6 (owner-inspected, current bytes) |
| tiwari://history | HISTORY | F3 chain: never all-green; last attempt run51 (STAGES=F); CUR6 did NOT execute F3 (FMSUB scope error - harness-fixed locally as v492, unpushed); F3 requal needs STAGES=F |
| tiwari://bookmarks | BOOKMARKS | F1 PASS CUR6 (current bytes) |
| tiwari://read-later | READ_LATER | F7 PASS x2 CUR1/CUR2 (app source byte-identical to current) |
| tiwari://recently-closed | CLOSED | none on current bytes (P-stage run45 stale) |
| tiwari://sessions | SESSIONS | none current (run45 stale) |
| tiwari://downloads | DOWNLOADS | none current (run45 stale) |
| tiwari://reminders | REMINDERS | none current |
| tiwari://site-permissions | PERMS | none current (run45 stale) |
| tiwari://blocked-sites | BLOCKED | none current |
| tiwari://homepage | HOMEPAGE | none current |
| tiwari://privacy | PRIVACY | none current |
| tiwari://browsing | BROWSING | none current |
| tiwari://calculator | CALC | none current |
| tiwari://link-cleaner | LINKCLEAN | F6 PASS CUR3 (app source byte-identical to current) |
| tiwari://qr-code | QRCODE | none current (run45 stale) |
| tiwari://start-sites | STARTSITES | none current |

## Class B: plain doc in-tab (20 addresses) - build via InternalDocs doc path, no transport.
| address | Page | note |
|---|---|---|
| tiwari://flags (+2 aliases) | FLAGS | settings doc |
| tiwari://settings | SETTINGS | settings doc |
| tiwari://version (+credits alias) | ABOUT | about doc |
| tiwari://tiwari-urls | LIST | address list |
| tiwari://site-settings | SITES | settings doc |
| tiwari://accessibility | ACCESS | settings doc |
| tiwari://appearance | APPEARANCE | settings doc |
| tiwari://languages | LANG | settings doc |
| tiwari://autofill | AUTOFILL | settings doc |
| tiwari://notifications | NOTIF | settings doc |
| tiwari://privacy-guide | GUIDE | doc |
| tiwari://download-settings | DLSET | settings doc |
| tiwari://tab-settings | TABSET | settings doc |
| tiwari://app-language | APPLANG | settings doc |
| tiwari://about-me | ABOUTME | doc |
| tiwari://dino | DINO | doc (RunnerActivity fallback if doc build fails) |
| tiwari://app-access | APPACCESS | doc (native fallback exists) |
| tiwari://app-storage | STORAGE | doc (native fallback exists) |
| tiwari://auto-clean | TIDY | doc |
| tiwari://download-rules | DLRULES | doc |
None have current-byte device evidence (P-stage run45 = stale bytes, 9 pages only).

## Production behavior facts (current source)
- SECURE_PAGES const true in EVERY build; SecureBridge.install unconditional (MainActivity:238);
  TEST_BUILD gates instrumentation only (TestEvidence, TEST_* intents, DIAG banner).
- No silent native fallback: extension-not-ready = bounded 8x250ms retry, then visible
  "unavailable / try again" dialog (openSecureWhenReady/secureOpenFailed).
- IN_TAB_USER_INPUT=false gates only the insecure address-hash builders - unreachable in normal tabs
  because secureOpenOf intercepts SECURE_OK pages first. The 4 tools are FULL tools in production.
- FLAG_SECURE: main window protected while current tab is private OR shows a secure-extension page
  (secureWindowOn(cur.priv, ...) MainActivity:1311); PasswordActivity + lock dialog always protected.
- Session restore: secure pages restore through the transport (MainActivity:415/437), never address-hash;
  private tabs never persist (MainActivity:914).
- Release acceptance still OPEN for every row: all device evidence is debug TEST_BUILD on API36 SWWR
  emulator; the consolidated ALL-stage run on the signed release bytes is the gate. Version identity:
  source stamps vc53 / Beta 1.9.40 (build.gradle.kts:22).
