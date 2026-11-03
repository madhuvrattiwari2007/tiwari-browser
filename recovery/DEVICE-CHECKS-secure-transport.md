# Secure transport: what exists, what host tests cover, what only a phone can prove (head v332)
Design: pages are served by the built-in extension (secure@tiwari.local, assets/secure/). The page connects a Port named tiwariSecure; the app accepts it only for the extension's own page shown in the current tab (BridgeGate.acceptPort), with a random per-connection token. The page asks for a document ("ready"), sends control taps ("act" with page, key, value) and "leave". The app answers with the same builders and the same action map as the in-tab pages (InternalDocs.buildSecure/actSecure). Text goes only in Port replies (memory). The address is only moz-extension://<id>/page.html?p=<fixed page name>. Flag: Cfg.SECURE_PAGES (OFF).
Served pages (InternalDocs.secureServes): NOTES, OFFLINE, PASSGEN, TABS (v1) plus, from v332, the pages gated out of tabs: HISTORY, BOOKMARKS, READ_LATER, CLOSED, SESSIONS, DOWNLOADS, REMINDERS, PERMS, BLOCKED, HOMEPAGE, PRIVACY, BROWSING, CALC, LINKCLEAN, QRCODE, STARTSITES. Leaving the page or closing the Port wipes passgen/tabs state and the calc/link/QR drafts.
## Host-tested (Robolectric sdk 34, app side only): SecureNotesTest 13, SecurePrivatePagesTest 3
Port message parsing and token check, fixed page names, only served pages answer, unknown keys refused, drafts wiped on leave, in-tab build still shows only the explanation, flags default OFF.
## Only a phone can prove (all open; SECURE_PAGES must not be turned on before these pass)
1. The built-in extension installs (ensureBuiltIn) and loads moz-extension:// pages in a GeckoView tab; pageUrl is set.
2. loadUri to the moz-extension page works from the app (not blocked by the engine) and the address bar shows the tiwari:// address, not the extension URL.
3. The Port connects; BridgeGate.acceptPort accepts only that page in the current tab; a second tab, a web page and a stale tab are refused.
4. Messages are delivered both ways, including the "refresh" push, and large documents (history, 64 KB limit in BridgeGate) fit; what happens past the limit (history, bookmarks) must be paged or truncated deliberately.
5. Session state: GeckoSession SessionState / back list / restoreState for an extension page do not contain page text or form values (the in-tab hash problem), and a restored tab of a secure page does not re-show text without the Port.
6. FLAG_SECURE turns on while a secure page is current (recents and screenshots) and off again afterwards.
7. Android recents snapshot, accessibility services and autofill do not expose the text beyond what FLAG_SECURE covers.
8. Lock prompt (private tabs / notes), clipboard writes from tap, openUrl/copy callbacks from LINKCLEAN/QR from the extension page.
9. Process death and restore: nothing from a secure page returns without the Port.
10. Gecko crash reports and logs do not include the page text or URL fragments.
Free-text caps: act values are capped at 800 chars (20,100 for note.*) in SecureDocs.
Evidence rule: none of this is claimed as verified until run on a device; no free path to a device is defined yet (paid-CI billing unverified, no dispatch).

## Update v338: paging and the test build (source only, nothing run on a device)
- Item 4: paging is implemented (PortPaging.kt, reply cap 62,000 UTF-8 bytes, Previous/Next + counts, oversize text split at code points, other oversize blocks become a notice) and host-tested. Delivery of a paged document on a device is still unrun.
- Test build: Cfg.SECURE_PAGES is now `BuildConfig.DEBUG && BuildConfig.TEST_SECURE`, true only in a DEBUG build made with TIWARI_TEST_SECURE=1. Release builds and normal debug builds stay false (host tests assert the default). IN_TAB_USER_INPUT and SESSION_PERMISSIONS stay const false.
- Evidence lines (TestEvidence.kt, tag TIWARI_EVIDENCE, test build only, fixed text, no page text/addresses/tokens): build identity, ext_installed, port_accepted/refused, msg_ok op/page, port_disconnect_wiped, fullscreen on/off with requestedOrientation.
- Prepared, NOT run, NOT pushed: tools/emu-secure.sh and .github/workflows/emulator-secure.yml (one job, API from input, default 36, no Firebase/sharing, synthetic page tools/site/fullscreen.html + synthetic.webm). It covers checks 1, 2, 3, 4, 9 (partly) and fullscreen; checks 5, 6, 7, 8, 10, second-tab/stale-tab refusal, paging past the limit and Port drop are NOTRUN by design. A green run proves a test build only, never the shipped release defaults.
