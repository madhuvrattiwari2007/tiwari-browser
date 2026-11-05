# In-tab pages: grounded completion path (v433 / run-44 era)

Scope: the user's standing request (verbatim 2026-11-02 19:15:43 IST): "urls alag khulne
chahiye usme url dalta hu toh setting ke page khul jate h chrome me jaise khula h waise
kholo" - every listed tiwari:// address should open Chrome-style IN A TAB, not bounce to a
phone screen. The native fallbacks below are OUR v326/v328 containment, never accepted by
the user as final (2026-11-03 00:20:48 agent said 29/33 in-tab with 4 pending safety; user
replied 00:23:40 with protection requirements, not acceptance). Main 18:14: "disabling
transport does not waive the latter." This document maps current implementation, remaining
gates, and what is locally vs device verifiable. Nothing here enables a sensitive feature
merely to satisfy the interface request.

## 1. Current routing (verified in v432b source)

`openInternal` (MainActivity:3499) tries `showDocPage` (MainActivity:3428) first, which
calls `InternalDocs.build`. `InternalDocs.make` (InternalDocs.kt:146) returns null when the
page is gated off and the secure transport is not serving; openInternal then falls back to
the native screen for that address.

- DONE set (InternalDocs.kt:25): 33 pages total that have an in-tab document implementation.
- gatedOff (InternalDocs.kt:20): a PRIVATE_DATA page builds nothing in-tab while
  `userInputInTab` is false (`Cfg.IN_TAB_USER_INPUT = false`, const, Cfg.kt:23) unless the
  secure transport serves it.
- sensitiveInTab (InternalDocs.kt:14): volatile false in release; SENSITIVE pages build
  in-tab only when it or the secure transport allows.

## 2. Where every requested address lands today (release bytes)

A. In-tab already (25 doc pages): the DONE set has 37 document implementations
(InternalDocs.kt:25); the 12 PRIVATE_DATA pages are all inside DONE, so gatedOff() wins
for them and they fall back to native screens DESPITE having document implementations.
The remaining 25 build in-tab in release: ABOUT, ABOUTME, ACCESS, APPEARANCE, APPLANG,
APPACCESS, AUTOFILL, CRASHES, DINO, DLRULES, DLSET, FLAGS, GUIDE, LANG, LINKCLEAN(+),
LIST, NOTIF, QRCODE(+), SETTINGS, SITES, STARTSITES(+), STORAGE, TABSET, TIDY, CALC(+).
(Pages marked (+) are the explanation-only tools, see D.)

B. PRIVATE_DATA (12): HISTORY, BOOKMARKS, READ_LATER, CLOSED, SESSIONS, DOWNLOADS,
REMINDERS, PERMS, BLOCKED, HOMEPAGE, PRIVACY, BROWSING. Gate: gatedOff() while
IN_TAB_USER_INPUT=false. Reason (InternalDocs.kt:18 comment): these pages type or list the
user's own text/addresses; while the in-tab implementation would place that data in a page
address/hash (v326 finding: page #hash can reach tab URL, session restore, history), they
must not build in a tab at all. Fallback: native screens.

C. SENSITIVE (4): NOTES, OFFLINE, PASSGEN, TABS. Gate: `has()` requires sensitiveInTab or
secure; release falls back to NotesActivity / OfflineActivity / PasswordActivity /
showTabs() (MainActivity:3514-3520). Private-mode guards: NOTES and OFFLINE refuse in
private tabs with a toast (notes normal-only / offline normal-only).

D. Explanation-only tools (4): CALC, LINKCLEAN, QRCODE, STARTSITES. No native screen
exists; in release they build the explanation document (inputs never enter the URL -
v326 gate, main-enforced). Fully interactive versions exist only via the secure transport.

## 3. The completion mechanism: secure Port transport

SECURE_PAGES (Cfg.kt:19) is `TEST_BUILD`-only today. SECURE_OK (InternalDocs.kt:22) =
SENSITIVE + PRIVATE_DATA + CALC/LINKCLEAN/QRCODE/STARTSITES: exactly the 20 pages not
safely in-tab in release. When serving, the page document is delivered over the in-app
secure Port (port_accepted / doc_reply / op=* messages; proven in the test harness), so
page content and user text never enter the tab URL, history, or session restore.

To make the user's requested outcome true in production, the path is:
1. Ship SECURE_PAGES in release for SECURE_OK pages (NOT a const flip: see gates below).
2. Each page then builds in-tab through buildSecure() with the Port transport.
3. Native fallbacks remain as graceful degradation when the transport cannot serve.

Remaining safety gates before that is shippable (each needs its own evidence):
- G1 Transport correctness on device: port_accepted -> doc_reply -> op=ready/leave cycle
  with the REAL page bytes, process-death/restore behavior proven (run-41 lesson: a port
  message timestamped after a "fatal" kill proves survival; restore requires a FRESH
  accept). Partially evidenced by focused runs on test builds; not yet proven for all 20
  pages on release bytes.
- G2 FLAG_SECURE on secure pages: v432b applies secureWindowOn synchronously at tab
  selection/attach (private OR secure-extension page). Host tests 9/9 + 17 related green;
  device confirmation pending (private-tab screencaps now black BY DESIGN, which also
  blinds the old pixel-verification route for those pages - honest tradeoff to disclose).
- G3 Private-mode semantics: SECURE_OK pages in a PRIVATE tab must not write history or
  session state (MainActivity:914 saves SessionState only for !priv tabs). Needs a device
  pass per page category.
- G4 Input handling: pages that take user text must keep it out of the address bar,
  autocomplete, and crash logs. Source-verified for the current doc builders; interactive
  secure versions need the same audit.
- G5 Session permissions (Cfg.SESSION_PERMISSIONS=false, const): unrelated capability
  stays off; not required for the in-tab outcome.
- G6 No Safe Browsing activation / DNS change / MLKit downloads / contact insertion /
  auto clipboard read to achieve any of the above (standing constraint).

## 4. What is verifiable locally vs needs device evidence

Locally verifiable (done or doable without CI):
- Routing truth table per address -> in-tab doc vs native fallback (host tests against
  InternalDocs.make/has/gatedOff; partially covered by CfgPrivacyTest,
  SecurePrivatePagesTest, SecureWindowFlagTest).
- Hash-exposure audit of doc builders (source review; v326 method).
- FLAG_SECURE ordering in switchTo/newTab (done, host-tested).
- Release-byte build + manifest/flag static checks (SecureManifestTest).

Needs device evidence (test-config runs only, no production claims):
- Port lifecycle per page category on real Gecko (G1).
- FLAG_SECURE actually blacking screencaps on secure pages (G2; run-44 C-stage evidence
  is the passgen instance of this).
- Private-mode non-persistence (G3).
- Full 20-page in-tab walkthrough on the release artifact after SECURE_PAGES ships.

## 5. Honest status

- User's requested end state is NOT met today: 16 addresses (12 private-data + 4
  sensitive) still bounce to native screens in release, 4 tools are explanation-only.
- The secure transport is the agreed mechanism and is TEST_BUILD-gated; production
  enablement is a future gated change requiring G1-G4 device evidence, not a flag flip.
- Run 44 (in flight) is harness-evidence for G2's passgen instance only; it does not by
  itself qualify the transport for production.
