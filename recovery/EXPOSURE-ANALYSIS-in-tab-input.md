# In-tab input exposure analysis (source at v326; read from source, nothing run on a device)
Mechanism: internal pages are `resource://android/assets/internal.html#<base64 blocks>`. Results/typed echoes (calc result, cleaned/removed link text, QR link text + SVG) are blocks, so they sit in the tab URL hash. Controls are `tiwari://do?k=&v=` links; the typed value `v` travels in that link only.
## NOT exposed (grounded in code)
- tiwari://do navigation: MainActivity.onLoadRequest returns DENY for every tiwari:// request (lines ~971-975) and hands it to internalDocRequest: the do link is never loaded, so it does not enter engine history or the back stack.
- Disk history: LocalHistory.add/addNow accept only http(s) URLs.
- Saved tabs (saveTabs, line ~1102): internal pages are saved as their address (InternalDoc.addressOf), not the hash.
- Copy link / share / bookmark / read-later / saved sessions: gated by Bookmarks.valid (http(s) only); private tabs excluded.
- Thumbnails: skipped for resource:// pages (line ~1642).
- Logs: no logging of tab URLs or typed values found (one constant Log.i).
## Exposed / unverified
1. Engine memory: tab.url, tab.hist (back/forward list uris, kept in memory for the jump list; display uses title + host), tab.state (GeckoSession.SessionState kept in memory for non-private tabs and used by restoreState when a tab is rebuilt), and Gecko's own session history all hold the full hash URL until the tab is closed or the entry is replaced. refreshDoc rebuilds and replaces the CURRENT entry from cleared state, but earlier entries/snapshots are not rewritten.
2. Not checked (device-only): Gecko crash reports containing the page URL, Android recents snapshot (FLAG_SECURE only on secure-extension pages), accessibility/autofill services reading page text, engine-side persistence of session state.
3. Misleading labels: s_lc_note, s_qr_note, s_calc_note say the input "is forgotten when you leave this page". That is not established: only the app draft is cleared (clearDraft); engine entries above can retain the result text until the tab closes.
## Affected pages (existing, v323)
CALC (result), LINKCLEAN (entered link echoed + removed parts), QRCODE (link echoed + SVG of the link). The other pages echo no typed free text (start-sites pins echo site names/addresses the user typed: also affected; reminders echo titles of reminders the user created elsewhere; notes/offline/passgen/tabs are native).
## Options (main to pick; none implemented yet)
A. Truthful labels only: "not saved to history or restored after restart; may stay in this tab's back list until you close the tab". Keeps functionality, does not remove the engine-memory exposure.
B. Gate typed-input pages (CALC, LINKCLEAN, QRCODE, STARTSITES pin box) behind the secure transport flag: show a static explanation and point to the address-bar calculator / long-press "copy clean link"; input returns when the secure Port route passes its device gate.
C. B for LINKCLEAN/QR (links can carry tokens) and A for CALC (arithmetic only), with the user told.
No new input pages (EMI/date/free text) are added until this is decided.

## Builder audit at v328 (read from InternalDocs.kt builders; field names + spot checks, nothing run)
Hash exposure = text the builder serializes into the page (typed values, user-created titles, addresses, names). Same engine-memory retention applies to all of them; disk persistence not shown for any.
A. Typed input echoed or saved value shown: LINKCLEAN, QRCODE, CALC, STARTSITES (GATED at v328); BLOCKED (typed site list + add box), HOMEPAGE (saved homepage URL shown in the input) - NOT yet gated.
B. Lists of the user's private data: HISTORY (titles + URLs), BOOKMARKS (titles + URLs), READ_LATER (titles + URLs), CLOSED (recently closed titles + URLs), SESSIONS (saved session names + URLs), DOWNLOADS (file names), REMINDERS (titles), PERMS (site origins with permission), and STARTSITES top sites (GATED). NOT yet gated.
C. Low content, counts or app-level values only (to be confirmed per builder when touched): TIDY (day counts), STORAGE (counts), CRASHES (app diagnostic text, no browsing data expected), APPACCESS, ABOUT/ABOUTME (owner/public text), PRIVACY, BROWSING, SETTINGS, SITES, APPEARANCE, LANG, APPLANG, ACCESS, FLAGS, NOTIF, DLSET, DLRULES, TABSET, AUTOFILL, GUIDE, LIST, DINO.
Native already (not in DONE): NOTES, OFFLINE, PASSGEN, TABS.
Proposal (main decides): gate A and B with the same flag so no private text or addresses enter an in-tab page hash until the secure transport is validated; native Android screens exist for history, bookmarks, read-later, downloads and similar, so those addresses could open the native screen instead of a placeholder. Counts to recompute from source when implemented.

## Implemented at v331 (A+B) and C audit result
Default Cfg.IN_TAB_USER_INPUT=false. InternalDocs.PRIVATE_DATA (not built in a tab; the address opens the phone screen): HISTORY, BOOKMARKS, READ_LATER, CLOSED, SESSIONS, DOWNLOADS, REMINDERS, PERMS, BLOCKED, HOMEPAGE, plus PRIVACY and BROWSING (found in the C audit: PRIVACY has the "Your name" input and the bookmark-originals text; BROWSING has the custom search address, which can carry a key). Explanation page (no native screen exists): CALC, LINKCLEAN, QRCODE, STARTSITES. Native routes verified in MainActivity.openInternal for all 12 (History/Downloads/Bookmarks/ReadLater/Closed/Sessions/Reminders launchers, settingsPage for Blocked/Perms/Homepage/Privacy/Browsing). A restored tab of a gated address falls back to the start page (restoredUrl).
C audit by serialized values (not names): CRASHES = Diag text (event, page kind, private flag, memory; the Diag source states no URLs; text built only from those fields); STORAGE/TIDY/SITES = counts and dates; ABOUT = version and static text; ABOUTME = public bio; AUTOFILL/GUIDE/ACCESS/FLAGS/NOTIF/DLSET/DLRULES/TABSET/LANG/APPLANG/APPEARANCE/APPACCESS/LIST/DINO = static text and toggles (APPEARANCE reads a scheme preference only). No private free text found in those at v331.
Counts from source (test countsFromSourceWithShippedDefaults): 40 listed; 24 open in a tab by default; 20 of those with working in-tab content (4 show only the explanation); 36 would be enabled if the flag were on.
