# Coded since delivered 1.9.37 (none phone-verified). 23 groups held in 1.9.38 candidate (v129) + 1 added after.
1 Read-later sort; 2 Copy Markdown link; 3 Sort tabs by title; 4 Open all from site; 5 Delete these bookmarks; 6 Tab selection extras; 7 Saved tab sessions; 8 History day counts; 9 Bookmark edit address; 10 Pin bookmark to top; 11 History day long-press menu; 12 Tab grid 1/2/3 columns; 13 Image description copy; 14 Recently closed reopen all/clear; 15 Read aloud; 16 Full-page screenshot; 17 Blocked sites; 18 Reader view; 19 Auto refresh; 20 Go to top/bottom; 21 History export CSV; 22 Close unused tabs; 23 Video speed (engine routing unverified).
After v129 (NOT in the 1.9.38 candidate): 24 Address-bar calculator (v130; Calc.kt, tests, rows rendered en/ta/ml). 25 Address-bar 'Switch to tab' rows for matching open normal tabs (v131; Suggest.tabMatches, 5 tests, rendered en/ta/ml). Quick answers also convert units (v133, Convert.kt, 5 test groups): grouped with 24, not counted separately.
Gates (Experiments, default ON): Reader view, Read aloud, Full-page screenshot, Auto refresh, Blocked sites, Video speed.
Refinements not counted: Copy page text, Dark at night, Website appearance, Auto refresh dialog fix, icons.
Parked: tracker statistics. Off by default: location 60 s window, camera/mic allow-once.
URLs: 27 distinct tiwari:// destinations / 39 accepted names in v135 (v134 added privacy-guide, browsing, homepage, download-settings, tab-settings; v135 added app-language, about-me: existing Settings screens that had no address). Held 1.9.38 candidate has 20 / 32.

v136 (coded, not phone-verified): manual on-device page translation ("Translate page" row with sub "Done by the browser engine on this phone"; normal tabs, web pages, only if engine reports support). Dialog: page language + target (9 languages: en hi bn gu kn ml mr ta te; no Odia/Punjabi/Sanskrit models), Translate, Show original. translate() always downloadModel=false. Model download only after a confirm dialog with engine-reported size and Mozilla-servers notice. No auto-translate, no saved preferences, no private tabs. Existing Google Translate row left unchanged. No Settings model-delete screen yet.
v137: translate row renamed "Translate on this phone" (12 languages); async guards (tab still open, normal, same URL) before every confirm/download/translate/restore callback; Settings > Browsing "Translation language data" lists downloaded models with size and delete (confirm). Count stays 25 until visual + source qualification.
v138: dialogs moved to TranslateUi (shared with render fixture tests); confirm wording now "language files downloaded from Mozilla's servers and stored on this phone" (no once/stays claim); guard also requires the origin tab to be the selected tab. Count stays 25.
v139: unknown-size download confirm now says the size is not available (12 languages). Translation counted as 26th coded capability by main (logic + shared-construction fixtures only).
v140: Night mode (page menu 'Night mode' -> On for this page / Off): bundled vspeed content script v1.2 handles {"night":bool} in the TOP frame only, adds/removes one fixed bundled CSS rule (invert + hue-rotate, media re-inverted), acks whether getComputedStyle shows the filter (ok=0 if page CSP blocked it); ends when the page is left; nothing saved; normal tabs only; no new permissions. Same unverified content-script routing as video speed. Distinct from Website appearance (prefers-color-scheme hint). 27th coded capability candidate, not counted until main agrees; no render of the menu row yet.
v141: night mode review fixes: re-invert only img/video/canvas/iframe/embed/object (picture and background-image rules removed, no triple inversion), strict night message (non-boolean night never reaches speed branch), caveat text inside the dialog (NightUi, shared with render fixture), success toast now 'Night style accepted by this page. Appearance varies.'. Off removes only the data-tiwari-night element the script created; site CSS is never edited. Count held at 26 by main until visual checked (dialog fixture rendered en/ta/ml).
v142: night caveat lifetime wording corrected: stays on until Off, reload, or a new page loads (tab switching keeps it; same-document navigation keeps it). Menu rows rendered as fixture with the real SheetViews.row helper (en/ta/ml). Night mode accepted by main as 27th coded group.
v143: optional home-screen search widget (SearchWidget AppWidgetProvider, fixed hint, no data; tap -> explicit internal intent -> normal tab, address bar focused + keyboard). No permission, no network. Not placed by the app. Layout fixture rendered; launcher rendering, tap behaviour, and the manifest receiver unverified on device. 28th coded candidate.
v144: widget hardening: tap opens a fresh normal tab (unless current is already a blank normal tab), never selects or shows an open page's address, leaves private tabs alone; per-install random token in the PendingIntent extra, intents without it are ignored; narrow (180dp) hi/ta/ml fixtures rendered (ta/ml ellipsize).
v145: launcher long-press static shortcuts 'New tab' and 'New private tab' (res/xml/shortcuts.xml, existing strings, icons sc_new_tab/sc_private_tab, targetPackage via resValue shortcut_pkg so the diag build works). Open a blank tab only. Grouped with the widget as 'launcher entry points' unless main counts separately. Unverified on device.
v146: optional media notification (MediaFlow, MediaService foreground mediaPlayback, Settings>Browsing toggle default OFF, normal tabs only), manifest +FOREGROUND_SERVICE, +FOREGROUND_SERVICE_MEDIA_PLAYBACK; 12-lang strings; MediaFlowTest; full suite green
v147: media notification hardening: features bitmask buttons, narrow exceptions, closed-tab guard, private tab in front ends notification, MediaNotificationTest (Robolectric), RenderMediaRowTest; full suite green
v148: media title URL-like sanitizer (heuristic), RenderMediaNotificationTest (legacy RemoteViews fixture), full suite green incl render tests
v149: start page background presets (Sunset/Ocean/Forest/Graphite, new style only, hash bg=N, Settings>Home), StartBgTest, 12-lang strings; full suite green
v150: start page dark strip fix (dead selector 'body.d body.d .strip' -> 'body.d .strip', present since at least v120), bg presets render settled, Home settings render en/ta/ml; full suite green
v151: RenderBgDialogTest (real Settings row tapped, dialog rendered en/ta/ml); no product change
v152: bounce-tracking protection toggle (Privacy, engine-default aware), Notes (NotesActivity, tiwari://notes, menu row; 8 strings x12), tests BounceTest NotesTest; full suite green
v153: Notes data-integrity: unreadable stored notes counted+preserved (notes_unreadable), blank save never deletes, limits refuse visibly (Full/TooLong), no silent truncation; 4 strings x12; RenderNotesTest; full suite green

v154 notes-recovery: Notes "View saved original" (view/copy, no auto share/restore), truthful unreadable warning, save refused if original backup cannot be kept. Count unchanged 31/28/40.

v155 share intake (32nd coded group, pending main acceptance): Android Share (text/plain) and text-selection PROCESS_TEXT into TIWARI. Lone http/https URL opens in a new normal tab; other text searches with configured engine as plain text in a new normal tab; lone other-scheme tokens refused with toast. ShareIntake.kt, ShareIntakeTest, manifest filters on MainActivity, string s_share_refused x12. Not phone-verified.

v156: share intake oversize text (>300 query chars, >2048 URL chars) now refused with visible message (s_share_toolong x12), never cut or searched. Count unchanged.

v157 bookmark storage integrity (not count): BookmarkStore guard on all 21 bookmarks/readlater write sites; exact copy of lossy stored text kept (pref bm_orig) before any rewrite, refused write if copy cannot be kept; startup checkpoint; Settings > Data and privacy > Bookmark originals (view/copy). Tests BookmarkStoreTest (7), RenderBmOrig en/ta/ml fixture. Count unchanged 32/28/40.

v158 bookmark integrity stage 1 complete (not count): extra fields round-trip (Entry.extra), same-URL add replaces only first record keeping its extras, no 500 cut (add past 500 refused with message, edits allowed), unreadable entries block every write until explicit Repair (copy kept, view/copy dialog), shared OriginalsDialog (scrolling text, fixed stacked buttons) used by Notes and Bookmarks. Tests BookmarkStoreTest 11. Count 32/28/40.

v159 bookmark integrity: BookmarkStore.put returns write status; all 20 write sites show success only if stored (no competing toasts); refusal toast immediate. Imports (file + clipboard) no longer silently cap (parse without cut, refuse whole import if it would pass 500, message with counts, sf_bm_import_over x12). Tests BookmarkStoreTest 13. Count 32/28/40.

v160: bookmark folders (additive "f" extra field, nested export/import, move/rename/remove-folder-only, bounded import MAX_RECORDS 5000 / clipboard 1M chars). Full suite green.

v161: folder+URL placements preserved on import (BookmarkFile.fresh), linear bounded HTML scanner (no regex quadratic), byte-size refusal toast, clipboard parse capped at 501 links, MainBookmarksWiringTest drives real MainActivity.showBookmarks. Full suite green.

v162: placement identity (url+folder) for row move/remove/pin/rename/retarget/delete-these/dedupe; move/rename-folder/remove-folder collisions refused (s_bm_move_exists); page-menu unsave confirms when saved in several folders (sf_bm_remove_all_q); pins follow moves. Wiring test on real sheet. Full suite green.

v163: render fixture additions only (remove-all confirm, move-exists message).

v164: per-tab mute (MuteCtl.kt): tab long-press menu "Mute tab/Unmute tab", in-memory per GeckoSession, MediaSession.muteAudio applied on onActivated; private tabs get a remember-only media delegate (no notification/history). 5 strings x12. MuteCtlTest, wiring test on real tab menu. ETP level NOT implemented (see report: engine default NONE, annotation-only prefs).

v165: optional extra blocking lists (Settings > Privacy): cryptominers / known fingerprint scripts / email trackers. Cfg.AT_BASE=286 (unchanged start set), pref atExtra only written on user choice; apply() calls setAntiTracking(AT_BASE|extras) only if atExtra exists; off restores base. s_tab_muted reworded ("Mute applied to this tab's media"). BlockListsTest, RenderBlockListsTest (real SettingsActivity). Full suite green.

v166: block-list subtitle now says the engine may download/update lists from its provider (not verified). Strings only.

## v167 custom-bangs
CustomBangs.kt (own ! shortcuts: max 30, https template with one %s, no userinfo/port/IP/localhost, built-in keys reserved, unreadable stored text blocks writes), Bangs.resolve(custom), Settings > Browsing dialog (add/edit/delete, host preview confirm, copy saved text, clear all), 22 strings x 12 languages, CustomBangsTest (9), RenderBangsTest. Phone-unverified. Full suite green.

## v168 password-generator
PasswordGen.kt (SecureRandom, uniform draw, whole-string redraw for required kinds, 8-64, no strength number), PasswordActivity (FLAG_SECURE, no saved state, dropped on stop, explicit Copy marked sensitive on API 33+, no auto-clear), tiwari://password-generator (Page.PASSGEN, listed), manifest entry, 13 strings x 12 languages, PasswordGenTest (6), InternalPagesTest +1, RenderPassTest (fixture placeholder text only). Phone-unverified. Full suite green.

## v169 password-generator lifecycle checks
Copy button disabled (dimmed) whenever no valid password is on screen; copy never uses blank/stale text; tests: stop blanks + copy blocked, resume regenerates, all kinds off shows error + no copy, 64-char output wraps fully (render with placeholder text). Full suite green.

## v170 block images (experimental)
Cfg.imagesOff/setImagesOff; prefPlan(imagesOff: Boolean?) adds permissions.default.image=2 only after the user chose (null = no op; off = clear our user value). Settings > Privacy toggle "Block images (experimental)" with caveats in 12 languages (2 strings). PrefPlanTest +2, RenderImgTest. Full suite green in two halves (Render* and the rest; the single full run now OOMs on this box). Phone-unverified.

## v171 test runner recovery
recovery/runbatch.sh + recovery/discover-tests.py + RECOVERY.md note. Correct v170 coverage: 269 test classes, 4 serial batches, all BUILD SUCCESSFUL. The earlier two-batch claim (Render* + file-name prefixes) missed classes with differing names and is superseded.

## v172 picture-in-picture (user-tapped)
PipGate.kt (PlayState + gate: private/unsupported/denied/not fullscreen/not playing), MediaCtl delegate records play state, MainActivity: small "PiP" button only in page fullscreen of a normal tab when FEATURE_PICTURE_IN_PICTURE exists; enterPictureInPictureMode (16:9 params) on tap only; truthful toast refusals; onPictureInPictureModeChanged hides bar/button and restores on exit; start-page reload on config change skipped while in PiP. Manifest supportsPictureInPicture, resizeableActivity, configChanges +smallestScreenSize|screenLayout. 5 strings x 12. PipTest (6), RenderPipTest. Full suite: 276 names in 4 serial batches, all green. Phone-unverified.

## v173 PiP lifecycle guards
Pinned 158 API has no PiP setter on GeckoSession/Settings/RuntimeSettings (javap grep), so nothing is forwarded to the engine. Guards: pipTab captured at tap; entry recheck in onPictureInPictureModeChanged (same normal tab, still fullscreen, not private, else pause + expand); switchTo during pending/active PiP to any other tab is deferred (media of the pip tab paused, app brought to front, switch runs after the window is gone); X-dismiss (window ended then onStop without onResume) pauses only that tab's media and leaves fullscreen, no tab closed/navigated; expand-back does not pause. PlayState.attach/pause (engine MediaSession.pause). PipTest now 9. 277 discover names in 4 serial batches, all green. Phone-unverified.

## v174 - Save offline (reading text snapshot), group 40
- OfflineStore.kt (private filesDir/offline, one txt per article + atomic index.json via temp+rename; caps 200 items / 400 KB each / 20 MB total, whole refusal; replace only with explicit confirm; failed write keeps old data; unreadable index blocks writes and is never overwritten; clear removes only own files).
- Page menu "Save offline" (normal tab, Reader-offerable page): metadata+extract, then tab+URL identity recheck (MainActivity.commitOffline); private/stale/blank refused. Gated note kept. Text only.
- OfflineActivity = tiwari://offline (Page.OFFLINE, 30th destination): list, storage counts, native read (ReaderView) with snapshot date and stale caveat, open original on tap only, delete confirm, delete all confirm. Separate from Read later; deleting read-later never touches copies.
- 23 strings x 12 languages. OfflineTest (9), RenderOfflineEn/Ta/Ml. Test classes discovered: 280 in 4 serial batches, all BUILD SUCCESSFUL.
- Phone-unverified: engine extraction on real pages.

## v175 - Save offline hardening (no new group)
- Corrupt/unreadable index: screen now offers "View saved files and list" (raw index text + article file names/sizes, Copy) before Reset; Reset warning says it deletes the list and every article file including recoverable ones. Recovery view deletes nothing.
- Reading dialog: starts at title + gated note (focus scroll fixed), buttons wrap in 3 equal columns at 1.5x font (rendered en/ta).
- Tests: OfflineTest 12 (path traversal / bad entries make index unreadable, recovery lists without deleting, oversize text file not read). 283 discovered names, 4 serial batches all BUILD SUCCESSFUL.
- Note: core/ (Cloud.kt Firebase REST) and viewer/ are separate gradle modules from before; browser module does not depend on them.

## v176 - Save offline recovery view
- Recovery dialog lists index.json and each article file; tap = view and Copy that file's text (OfflineStore.readRecovered: strict name pattern, inside folder, size-capped). Nothing deleted or shared automatically. Replace confirm and Malayalam 1.5x rendered. OfflineTest 13. 284 names, 4 batches green.

## v177 - Session history jump list (group 41 candidate)
- HistJump.kt (pure: bounded 100-entry window around current, label/host plain text, same-snapshot check, target index). Per-tab GeckoSession.HistoryDelegate sets only onHistoryStateChange (Tab.hist, in memory, never saved/logged/shared); onVisited/getVisited left at engine defaults.
- Long-press Back or Forward in the menu nav row opens "Pages in this tab" (opens scrolled to the current page, current marked). Tap = GeckoSession.gotoHistoryIndex(engine index); refused with a visible message when the tab is no longer current or its list differs from what was shown. Normal and private tabs (private list only for the live private tab, in memory).
- 3 strings x 12 languages. HistJumpTest 5, RenderJump en/ta/ml. 288 names, 4 batches green. Phone-unverified: engine history callback timing, POST pages on jump.

## v178 - private-tab "Open in another app" confirm (hardening, no count)
- openElsewhere: normal tabs unchanged (system chooser). Private tab: confirm "The app you choose will get this page's address and may keep it" (Cancel default); after confirm the same tab + same URL are rechecked, else nothing is handed off. 2 strings x 12. PrivHandoffTest 4, RenderPriv en/ta/ml. No <queries> added.

## v179 - review fixes (no count)
- HistJump: identity = SHA-256 of the FULL address (display text still cut to 300); test: two addresses equal for the first 3000 chars refuse.
- OfflineStore: cap counts real disk bytes of all owned files (articles, leftovers, tmp, index); leftovers() listed on the screen with view/copy and a confirmed "Delete leftover files"; recovery lists .tmp files too (strict name guard); delete() returns false when the file could not be removed and UI says "Removed from the list, but its file could not be deleted"; clear() true only if nothing owned remains. 4 strings x 12. OfflineTest 16, HistJumpTest 6. 294 names, 4 batches green.
- CJK: 400 KB byte cap refuses visibly (no truncation); cap unchanged.

## v180 - leftover UI wiring + budget reserve (no count)
- Save budget reserves the maximum index size (600 KB) on top of stored bytes, so index growth cannot push the stored total over 20 MB. The limit is on STORED bytes (articles, leftovers, temp, index) at save time; a transient peak while a replacement is written (new file + temp index before the old file is deleted) can exceed it briefly. Not a hard disk guarantee.
- LeftoverUi tests (en/ta/ml): tapping the red leftover line opens the recovery viewer; Delete leftover files confirm renders, Cancel deletes nothing, Delete removes exactly the leftovers and keeps listed articles. 297 names, 4 batches green.

## v181 (repair, no count change)
- Offline recovery: index.json.tmp now listed + viewable (bounded 20k chars, strict name); every .tmp file viewer shows a note "temporary file from a save that did not finish, may be incomplete" (12 languages).
- Autofill status: AutofillProbe reads AutofillManager.hasEnabledAutofillServices OR Settings.Secure autofill_service (name only). Fixes a possible false "No service is on". Phone-unverified; cause on user's phone not confirmed.
- Safe Browsing row unchanged ("Not available"): SettingsActivity row has no backend; no provider/key set in app.
- 298 test names, 4 serial batches BUILD SUCCESSFUL.

## v182 (candidate: selection-bar Search; autofill wording)
- SelSearch.kt: "Search with <engine>" in the page's text-selection bar (engine delegate extended, built-in copy/select-all kept). Plain search only, new tab of the SAME kind (normal->normal, private->private), no address opening, no bangs, not for password/editable/collapsed, >300 chars refused whole with a message, page-changed-since-bar-opened = nothing. Not yet counted (main decides: new input capability vs refinement of existing share/PROCESS_TEXT search).
- Autofill row text now "No service detected. If you already chose one, your phone may not report it" (12 languages, unknown not definitive). AutofillProbe.combine tests: exceptions from either source = not reported, no crash.
- Tests: SelSearchTest 5, SelSearchWiringTest 7, AutofillProbeTest 3. 300 names, 4 serial batches BUILD SUCCESSFUL. Phone-unverified: the real selection bar is not rendered (no pixels yet).

## v183 (read-only honesty repair, no count change)
- Safe Browsing row (Settings > Data and privacy) is now a read-only status from the engine's own settings (safeBrowsingCategories + provider names), moved out of "Not available in this build". Text: "Engine configuration: ... on / some / off / unknown" + "Providers: ..." only when on and configured + "Blocking and list updates have not been verified on this phone." Read failure = unknown, never off. No toggle, no default change, no network probe, no key. Old "needs a key" string removed (12 languages).
- Blocked-page path (static): app onLoadError (MainActivity ~896) logs code+category (no URL) and returns null for ALL errors; WebRequestError has ERROR_CATEGORY_SAFEBROWSING (7) and MALWARE/UNWANTED/HARMFUL/PHISHING codes. GeckoSession.java: null result -> callback.sendError("abort"). What the Gecko side then shows was not found in GeckoViewNavigation.sys.mjs: UNVERIFIED.
- Tests: SbStatusTest 4, RenderSb* en/ta/ml (real privacy page, runtime absent in Robolectric so the row shows the unknown state). 304 names, 4 serial batches BUILD SUCCESSFUL.

## v184 (load-error page, glitch repair, no count change)
- MainActivity.onLoadError used to return null for every error, which (GeckoSession.java FIREFOX_158: null -> sendError("abort"), researcher: LoadURIDelegate abort => no error page) leaves the previous/blank page with no explanation. Now returns a data: page built by ErrorPage.kt for categories SAFEBROWSING (malware/phishing/unwanted/harmful/other), NETWORK+PROXY, SECURITY, CONTENT+URI; UNKNOWN category still null (unchanged).
- Page: plain text, no script/link/button/form, no way to continue (no bypass, no TLS weakening), host name only (escaped), light/dark CSS, 12 languages. SB wording says what the engine REPORTED, not a protection claim. Log line unchanged (code+category, no URL).
- Not verified: that Gecko actually accepts the data: error page in this build, and that SB blocking ever fires. The page HTML was rendered in headless Chrome (not Gecko). onLocationChange for the error may report the original address, which would enter normal-tab history (not checked).
- Tests: ErrorPageTest 5 (kinds, no script/link/button/continue, escaping and host only, data URI not http and round-trips). 308 names, 4 serial batches BUILD SUCCESSFUL.

## v185 (failed-load history guard + wording, no count change)
- FailGuard.kt (per normal tab): the engine may report a new address before or after an error. allowAdd() refuses history for an address already reported as failed within 15 s; onError() removes the entry just added for that address (LocalHistory.dropFailed: newest entry only, same address, added at/after the navigation; older visits stay). Private tabs unchanged (never in history). data: error page address was already never kept (onLocationChange skips data:).
- Not established: what address the engine reports for the error page, and event order in practice. The two orders are covered by unit tests, not by the engine. A successful retry of the same address within 15 s is not recorded (accepted cost).
- Wording: SB note no longer says nothing was loaded; it says "This page could not be opened. Use Back to leave. There is no way to continue from here." (12 languages).
- Tests: FailGuardTest 6, LocalHistoryTest +1, ErrorPageTest updated. 309 names, 4 serial batches BUILD SUCCESSFUL.

## v186 - offline full-text search + HTTPS-only error wording
- OfflineSearch.kt + OfflineActivity: search box in Offline articles. Local only, no network. Runs on an explicit search (IME search). Every word must match title, address or saved text (any order, case-insensitive). 2..100 chars. Snippet line per hit. Stale results dropped. Delete-all hidden while searching. 4 strings x 12 languages.
- ErrorPage: ERROR_HTTPS_ONLY (0xA3) gets its own wording ("no secure version", HTTPS-only stays on) instead of the generic check-connection text. HTTPS-only is not weakened. 2 strings x 12 languages.
- Tests: OfflineSearchTest (unit + screen wiring), ErrorPageTest extended, RenderOffS{En,Ta,Ml}. 313 classes, 4 serial batches green.
- Phone-unverified. Count is main's call (likely refinement of Offline articles, or one new group).

## v187 - Wayback "Find archived copy" (page menu) + HTTPS-only wording + search state tests
- ArchiveLink.kt: pure cleaner (scheme+host+path only; query/fragment dropped; punycode IDN; refuses credentials, ports, IPv6, IP/numeric hosts, local/internal names, non-http(s), control chars, token-like or sensitive-looking path segments, >2000 chars). Not a privacy detector.
- MainActivity: page-menu row (normal tabs only, http(s) pages). Every tap shows a confirm with the exact cleaned address, says host/path can still hold private info and that archive.org may have no copy. Cancel is the first button. Only on confirm does a new tab open https://web.archive.org/web/<cleaned>. Refusal toast sends nothing. No automatic calls. Nothing sent in tests.
- HTTPS-only error wording changed to "A secure connection could not be established... HTTPS-only stays on" (no claim the site has no secure version).
- Offline search: tests for populated/no-match/short/deleted states and renders.
- 6 + 6 new strings x 12 languages. 317 classes, 4 batches green. Phone-unverified.

## v188 - test/wording follow-ups to v187 (no new feature)
- ArchiveMenuWiringTest: REAL MainActivity.showMenu: archive row present on web pages, absent on about:blank; tap shows confirm with exact cleaned address (query/fragment absent); nothing opens before confirm or on cancel; confirm opens exactly one new tab to web.archive.org/web/<cleaned>; refused address shows the toast, no dialog. No network. (Robolectric: engine not exercised.)
- Offline search: typed text + IME search action in the real box (OfflineSearchTest, RenderOffS*); query stays in the box. Match count text now "Matches: N" (no singular/plural issue), 12 languages.
- FailGuard 15 s window left as is (heuristic, qualified).
- 318 classes, 4 batches green.

## v189 - RenderArchiveMenuTest (visual check only, no behaviour change)
- Draws the REAL page-menu sheet (archive row visible between Translate and Share link) and the REAL confirm dialog opened by tapping that row. Robolectric, not phone.

## v190 - audit fix: OfflineActivity.onDestroy drops a running search (token bump) + test. 320 classes, 4 batches green.

## v191 - Autoplay choice (Settings > Site settings), normal tabs only
- Autoplay.kt + MainActivity delegate: PERMISSION_AUTOPLAY_INAUDIBLE(4)/AUDIBLE(5) replies by named constants. Choices: "As before" (reply PROMPT, unchanged, nothing written until chosen), "Allow without sound" (INAUDIBLE=ALLOW, AUDIBLE=PROMPT), "Allow with sound too" (both ALLOW). Private tabs always PROMPT. Page note: normal tabs only, reload open pages, other things can still stop playback, tell me if it misbehaves.
- Static engine read (pin 158, researcher+me): PROMPT = answered cancel -> DENIED, so default already blocks beyond the gesture model; this is an opt-in ALLOW, not new blocking. Stored per-site rows are not read on this path: "Saved site permissions" no longer lists autoplay rows and its subtitle no longer mentions autoplay (12 languages).
- Tests: AutoplayTest (named constants, mapping), AutoplaySettingsTest (row, dialog 3 choices, pref written only on choice), RenderAp{En,Ml}. 324 classes, 4 batches green. Phone-unverified.

## v192 - Page-info certificate details + mixed-content row; autoplay label wording
- CertInfo.kt: subject/issuer/valid-until from the engine's SecurityInformation, shown only while host matches the shown URL and engine said secure. MainActivity Tab.sec set in onSecurityChange; showPageInfo adds "Certificate" row and "Some content is not secure" row (engine mixed-content flags). Wording says "as reported by the engine"; not an independent check, no protection claim.
- SheetViews.row gets subLines (default 2); cert row 5, mixed row 4 so lines are not cut (render b50 en+ta checked).
- Autoplay default label now plain "As before" (12 languages); note says it adds no permission for pages to play by themselves.
- Tests: CertInfoTest, PageInfoCertTest, RenderPi{En,Ta}. 328 classes, 4 batches green. Phone-unverified: engine callback, stale same-host cert after navigation.

## v193 - Page-info security state repairs (two real bugs from researcher review)
- Mixed-content row was unreachable: when mixed content loads the engine reports not-secure with no host/certificate but sets origin + flags. CertInfo now keeps originHost; mixed row (LOADED flag only) shows when originHost equals the shown address host, independent of secure/cert. Certificate row still needs secure + same host + cert.
- Same-document changes (fragment/pushState) no longer drop the report: onLocationChange clears secOk/sec only when scheme/host/port changed (CertInfo.sameOrigin); onPageStart and onLoadError clear it, new network loads re-report.
- Connection headline now scoped to "the connection for the main page" (12 languages). Connection/Permissions rows get 3 lines (Tamil no longer cut).
- Tests: CertInfoTest (sameOrigin, mixedApplies), PageInfoCertTest (broken-connection mixed row without cert, other-origin hidden). Render b51 en+ta. 328 classes, 4 batches green. Phone-unverified: engine callback order, bfcache restore.

## v194 - Mixed-content row bound to full origin; real broken-shape page-info render
- CertInfo keeps the engine's full origin string; mixedApplies = sameOrigin(origin, shown url): scheme + host + effective port (default 443/80), fail closed for null/"null"/opaque/non-URL. Tests: scheme, port, opaque, default-port cases.
- Page-info Connection row 5 lines (Tamil text was ellipsized at 3).
- Render b52: real showPageInfo with the engine's broken shape (not secure, no host/cert, mixed loaded), en+ta (fixture values, real sheet). 330 classes, 4 batches green. Phone-unverified.

## v195 - TIWARI runner (offline game) at tiwari://dino and chrome://dino; chrome://crashes -> Tab restarts log
- RunnerGame.kt (pure rules), RunnerActivity.kt (own screen, Jump + Pause buttons, tap anywhere, Choreographer loop stopped in onPause, step capped at 50 ms so resume never jumps ahead), RunnerView. Own drawn shapes, no sound, no network, no permissions, nothing saved (best score is per visit only). Private/normal tabs both fine.
- Address wiring: InternalPages.Page.DINO (tiwari://dino, listed), ChromeAddresses dino -> DINO. chrome://crashes -> Page.CRASHES (Settings About page, opens the existing "Tab restarts" log dialog via dlg=restarts); no tiwari:// address, not listed, not a new destination. Crash/hang/kill chrome:// commands remain unsupported no-ops.
- Strings s_runner_* / sf_runner_score in 12 languages (translations by me, not native-reviewed).
- Tests: RunnerGameTest (rules, cap, bot survives 5 seeds x 60 s), RunnerScreenTest (real activity: Jump starts, Pause/Resume, loop stops on pause, addresses), RenderRunner{En,Ta} (b53; not resumed because NATIVE graphics + live Choreographer hangs the test). ChromeAddressesTest updated (dino, crashes now open). 334 classes, 4 batches green. Phone-unverified: real frame timing, feel/difficulty, touch, TalkBack.

## v196 - Runner state-specific guidance and small-screen fit
- Hint line per state: ready (tap to start), running (tap to jump), paused (resume/jump), game over (play again). New strings s_runner_hint_run, s_runner_paused in 12 languages (mine, not native-reviewed).
- RunnerView scale = min(width/700, ground/260) so the whole jump stays visible in landscape and short screens.
- Renders b54: game over, paused, Tamil game over, narrow 280dp Tamil, landscape 800x360dp (real activity, driven by game state). 336 classes, 4 batches green. Phone-unverified.

## v197 - "Save to Notes" in the web-page text-selection bar (candidate, not counted by me)
- SelSearch: NOTE_ACTION, notePlan (quote kept with line breaks, control chars -> spaces, >5000 chars refused whole, password/editable/collapsed/empty hidden), sourceOf (http/https only, stored as site+path: query, fragment and user:password are never stored; omitted for non-web pages). Delegate gets optional noteSave/noteOk/noteRefuse (default off, so existing callers unchanged).
- MainActivity: wired per tab with noteOk = !tab.priv (checked at availability and at tap), page-identity check as Search (bar ignored if page changed). saveSelectionNote uses Notes.put/save with the Notes screen's guards: full (500) -> toast, nothing changed; unreadable stored notes copied aside first; save blocked -> toast; success toast "Saved to Notes".
- Strings s_sel_note, s_sel_note_saved, s_sel_note_toolong in 12 languages (mine, not native-reviewed).
- Tests: SelNotePlanTest (pure), SelNoteWiringTest (real MainActivity tab delegate: label, saves quote+plain source, REAL private tab not offered/nothing saved, page change/password/too long save nothing, full storage, unreadable stored notes kept aside). 338 classes, 4 batches green. NOT visual: the selection bar is a system ActionMode, no pixels possible in Robolectric. Phone-unverified: bar appearance/position of the new item, real selection flow.

## v198 - notes quote proof
Test-only: largest quote plus longest source stored whole; real Notes screen render b55 with synthetic quote. No app code change. Tests: SelNote* and render green (full batches unchanged from v197, no main code touched).

## v199 - PDF viewer Save repair (not a count)
PdfSave.kt: blob:/data: PDF responses from the engine viewer Save are streamed (150 MB cap, must start with %PDF, safe name, partial file removed on failure) to Downloads. Private tab: explicit confirm dialog first. http(s) path unchanged, other schemes ignored. Tests PdfSaveTest. 340 classes, 4 batches green. Phone-unverified.

## v200 - PDF Save hardening (repair, not a count)
PdfSave.run: Sink abstraction, IS_PENDING finalize, Content-Length must match when stated, discard result tracked (partial-left warning), stream closed on every branch (ignored, cancel, dismiss, closed tab, 90 s timeout). Private tab: consent dialog, real renders b56 en/ta. Strings only default/hi/ta (others removed, fall back). Tests PdfSaveTest + PdfSaveWiringTest. 345 classes.

## v201 - website form prompts (repair, WIP: full 4 batches NOT yet run)
FormPrompts.kt (logic), FormPromptUi.kt (dialogs), MainActivity delegate overrides for text/choice/color/dateTime. Share prompt deliberately NOT handled (no completion proof). Tests FormPrompts* targeted green. Renders b57: single-choice radio states look wrong/ambiguous, needs check.

## v202 - form prompts: checked-state test, stable render b58, header row has no radio. Still open: visible 2000 cap, min/max for time/month/week wrap, update removing/disabled checks tests, full 4 batches.

## v203 - website form prompts repair (not a count)
Text/choice/color/dateTime prompts via FormPromptUi. Visible text limit (default kept whole up to 20000, else refused with toast), >1000 choices refused with toast, update resets to engine checked state, empty optgroup is a header, out-of-range date/time/month/week reopens picker, time ranges that wrap, month/week picker max. Share held. 347 classes, 4 batches green. Renders b59.

## v204 - test-only: time/datetime-local dialog renders b60

## v205 - Define (Wiktionary) synthetic build, DISABLED by default (Dictionary.live=false)
Dictionary.kt, DefineText.kt, SelSearch DEFINE_ACTION, MainActivity confirmDefine/showDefinition. Confirm names exact word + en.wiktionary.org before any request; normal tabs only; plain text, definitions only (no examples), 429/503 = busy no retry, https + single host only, 512KB cap, 6s/8s timeouts. Unresolved: provider UA contact. 348 classes, 4 batches green (batch 3 re-run once after a 137 OOM kill of the test JVM). Renders b61.

## v206 define-claims
Confirm text now says only the chosen word is used, sent to en.wiktionary.org, site can see IP; page address and rest of page not sent. Footer adds "provided as is without warranties" and marks shortening with the ellipsis. Test poll pumps looper. Targeted DictionaryTest + RenderDefine only. Pixels b62. live=false unchanged.

## v207 - "Share link to text" in the selection bar (candidate, not counted by me)
TextLink.kt builds page address + #:~:text=<percent-encoded passage> for a one-line selection (2-300 chars) on an http(s) page; hidden for password/editable/collapsed, multi-line, other schemes. Existing #fragment kept, an old :~: directive replaced, query kept as is. Tap opens Android's share list with the link only (reuses shareLink); nothing sent until recipient picked; works in normal and private tabs, stores nothing. Page-changed check like Notes. Strings default/hi/ta. Tests: TextLinkTest, TextLinkWiringTest. 350 classes, 4 batches green. Not verified: whether the engine highlights the passage on the receiving side, and that a repeated passage may highlight a different occurrence. No pixels (system selection bar).

## v208 - Share link to text: privacy/parser repair (still candidate, not counted by me)
Normal tabs only (offered, built and re-checked at the tap). A confirm dialog shows the exact link (selected text + full page address incl. query) before Android's share list opens; Share/Cancel. Parser: an old directive is stripped only after the first '#', so a query/path containing ":~:" is never cut (adversarial test). Max passage 200 chars. Wording says it opens the share list, no delivery claim. hi/ta strings are my translations; English is the reference. Tests: TextLinkTest, TextLinkWiringTest (confirm first, cancel shares nothing, tap shares exact link, private tab no dialog), RenderTextLink (pixels b63, real dialog, fixture link). Engine highlight on the recipient side NOT verified.

## v209 - "Convert units" in the selection bar (candidate, not counted by me)
QuantityConvert.kt: a selected "number unit" (km, mi, m, ft, yd, in, cm, mm, kg, lb, g, l, and °C/°F/°K with the degree sign; thousands commas ok) is shown in matching units (6 significant digits, "rounded" note) in a plain dialog. Reuses Convert.eval maths. Hidden for password/editable/collapsed, multi-line, anything not exactly number+unit. Left out on purpose because the selection cannot tell which is meant: oz, gal, bits/bytes, bare c/f/k. Local only: no network, storage, clipboard or share. Normal and private tabs (nothing leaves, nothing kept). Page-changed check like the other actions. Strings default/hi/ta. Tests: QuantityConvertTest (values, never-guess list, wiring), RenderConvert (b64 real dialog, en/hi). 351 classes, 4 batches green. Not verified: selection bar on the phone.

## v210 - Convert units defects (no count change; classified refinement by main)
No °K input (K only as an output). Below absolute zero refused. "1.200 km" style (three decimals after a short whole part) not offered, as it reads differently by country. Whole part over 15 digits refused; no Infinity/NaN lines (tested). gallon output labelled "US gal". Targeted tests green (QuantityConvertTest, RenderConvert); the 4 full batches were green at v209 and this change touches QuantityConvert only.

## v211 - "Text from this screen" (on-device OCR, English + Hindi) - candidate, not counted by me
Page menu row (normal http(s) tabs only). Tap: confirm dialog (nothing uploaded, nothing saved unless Save to Notes). Read text: engine captures the visible viewport (GeckoView.capturePixels), scaled to max 3000 px side, Tesseract (Tesseract4Android 4.9.0 = Tesseract 5.5.1, Apache-2.0) with bundled tessdata_fast eng+hin (LSTM only, PSM auto) runs on a worker thread with a Cancel button; result dialog with selectable text, reader confidence, "may contain mistakes", Save to Notes (existing Notes), Copy (explicit tap), Close. Page-change/private re-checks at the tap and after capture. Nothing stored: bitmap recycled; models copied once to app-private filesDir/ocr.
Provenance: AAR from jitpack sha256 bce5d641...2a (classes.jar + arm64 .so unchanged); models from tessdata_fast tag 4.1.0 eng 7d4322bd..., hin 4c73ffc5.... Bundle is NOT in the source zips (excluded in bk.sh); copy under recovery repo ocr-vendor/ and recovery/fetch-ocr.sh restores it with checksum checks. APK impact: ~7.5 MB native (arm64) + 5.2 MB models. No new permission; the AAR manifest has none; arm64 libs import no socket/getaddrinfo (test + readelf).
Tests: OcrTextTest (rules, checksums, no-network scan), OcrWiringTest (confirm first, 4000px scaled to 3000, private/changed page, failure/empty), RenderOcr (b65 real dialogs, fixture text). Host check only: system tesseract 4.1.1 with the SAME eng/hin models read synthetic fixtures (English, Hindi, mixed, small) correctly with eng+hin; English-only or Hindi-only misread the other script. That is NOT the app's 5.5.1 build and NOT Android.
NOT verified: native load and recognition on the phone (arm64 .so cannot run here), speed, memory on large screens, accuracy on real pages. Strings exist in English only (hi/ta fall back to English).

## v212 ocr-repairs
- OcrRun.prepare streams assets.open (real APK has eng/hin traineddata DEFLATED, so openFd would fail); SHA-256 pinned (eng 7d4322bd..., hin 4c73ffc5...), .tmp copy + verify + atomic rename, heals cut and same-size corrupt files.
- OcrText.MAX_TEXT = Notes.MAX_CHARS (20000); Save keeps dialog open on failure; busy toast.
- Scale step catches Throwable, recycles bmp0.
- stillSame() page guard at result, Copy, Save.
- NOTICE.md + assets/licenses: OCR section, Leptonica, libpng, IJG texts (not matched to exact AAR builds; no legal read).
- All 4 test batches green. Native recognition on phone UNVERIFIED.

## v213 license-text-fixes
- libpng-LICENSE.txt now the v1.6.48 tag LICENSE; NOTICE relabeled (Leptonica 1.85.0 tag, libpng v1.6.48); IJG acknowledgement line added to NOTICE.md and assets/licenses/NOTICE.txt. Text only; no legal review. Clean-restore check: v212 zip + ocr-vendor + fetch layout rebuilt assembleDebug in a fresh dir, tree diff vs live empty.

## v214 page-reminders
- New: Reminders.kt (rules, storage in prefs "reminders", max 30, one per page address, inexact AlarmManager.setAndAllowWhileIdle, no exact-alarm permission), ReminderReceiver.kt (manifest receiver, exported=false; notification text = host only, VISIBILITY_PRIVATE, reminder stays in list), MainActivity: page-menu "Remind me about this page" (normal http/https tabs only; nothing saved until a time is tapped; page identity re-checked at tap), "Reminders (N)" list sheet (tap opens, cross cancels alarm+entry), rearm on app start (alarms do not survive phone restart; no boot receiver/permission added; past-due show as "Due").
- Tests: RemindersTest (5), RenderReminders (b66 picker pixels). All 4 batches green (355 classes). Phone behaviour UNVERIFIED (Doze/OEM timing, notification permission, notification tap).

## v215 reminder-copy
- Timing copy now says plainly: not exact, phone can delay 15 minutes or more, not for time-critical use (toast + list note; list note wraps fully). setAndAllowWhileIdle kept (AlarmManager docs: inexact, batching). Renders b67 en/hi (hi falls back to English strings). All 4 batches green.

## v216 reminder-hindi-and-picker-warning
- Not-exact/15-minute warning now shown IN the time picker before a time is chosen (custom title: heading, site name, warning). Hindi strings added for every reminder string (values-hi); my own wording, not native-reviewed. Renders b68 en/hi inspected. All 4 batches green.

## v217 backup-and-restore-lists
- New BackupFile.kt: one plain JSON file (app marker, version 1) with 5 lists: notes, saved-for-later pages, blocked sites, custom ! shortcuts, saved sessions. No history/tabs/passwords/settings/private data, no checksum (would not prove authenticity). Strict parse (3 MB cap, every entry validated with existing rules, any bad part refuses the whole file, newer version refused). Restore is ADD-ONLY merge (never deletes/overwrites), plan recomputed at confirm, over-limit or unreadable stored data refuses everything before any write.
- UI: page menu "Back up or restore my lists" (normal side) -> sheet with save/restore rows. Save: warning dialog with counts, "plain readable text, not encrypted", then system file picker (CreateDocument). Restore: system file picker (OpenDocument), dialog shows exact counts to add + skipped, nothing changes until Add.
- Hindi strings added (own wording, unreviewed). Tests: BackupFileTest (8), RenderBackup (b69 en/hi). All 4 batches green (359 classes). System file pickers and real file I/O UNVERIFIED on phone.

## v218 backup-corrections
- Restore now writes all five lists as one step (writeLists): any failure or refusal puts every list back exactly (tested via hook). What a restore added is remembered ("restore_undo", same file format) and "Undo last restore" removes exactly those items by content, keeping later additions.
- Restore dialog lists ALL blocked hosts and every shortcut (key, name, destination template) before Add; wording "Existing entries are not overwritten or deleted" (replaces the misleading "nothing changed" line). Export warning and menu text: full addresses kept, may hold sign-in tokens/tracking codes, not encrypted. Oversize file now shows "too big" in the real read path. Earlier "no tokens" claim retracted. Hindi updated. 12 BackupFileTest, renders b70 en/hi. All 4 batches green.

## v219 backup journal and last-only undo
restore_journal (old text of all 5 lists + restore_undo, committed before the first write, checked rollback, recovered at next start); undo limited to the most recent restore; undo record written inside the same journaled step; Hindi sheet wrap fixed; 13 BackupFileTest; 4 batches green; b71 renders.

## v220 pending-journal protection
restore/undo recover a waiting journal first or refuse leaving it untouched; ordinary edits while a journal waits set it aside as evidence (never applied over the edit) with a toast; unreadable journal set aside not deleted; 14 BackupFileTest; 4 batches green.

## v221 enforced write guard
BackupGuard.locked refuses writes at Notes.save, BookmarkStore.put/enc, CustomBangs.put, Settings blocked-site save, main-screen blocked/sessions/read-later-clear writes while a restore journal waits; modal non-cancelable dialog Try again / Keep lists as they are (explicit); listener and set-aside removed; journal-write failure cleans up; startup dialog independent of recovery try/catch; 14 BackupFileTest; 4 batches green.

## v222 render of recovery dialog (test-only change)
RenderBackup now also renders b72_stuck en/hi.

## v223 guard derived from journal at every write
BackupGuard.blocked(prefs) reads the stored journal at each write boundary (Notes.save, BookmarkStore.put/enc, CustomBangs.put and clear, Settings blocked save, Main direct blocked/sessions/read-later-clear writes); only restore code writes via BackupGuard.writing; no process flag; restore that recovers a waiting journal says so; 14 BackupFileTest; 4 batches green.

## v224 visible refusal while a restore journal waits
BookmarkStore.PENDING via onBlocked for all bookmark/read-later callers; Main session save reopens name dialog with typed name; blocked-site confirm, session delete, read-later clear show toast without success/dismiss; Settings blocked-site add reopens with typed host; Notes editor stays open on refused save; s_bk_pending en/hi; 14 BackupFileTest; 4 batches green.

## v225 refusal flow tests
askSaveSession extracted to an internal member (same behaviour); RefusalFlowTest en/hi with real dialogs: session name, note editor, Settings blocked-site add keep typed text after a refused save; renders b73. Full batches not re-run after the extraction (focused RefusalFlow en/hi + BackupFileTest green).

## v226 - System print (normal tabs, http(s) only)
Menu row "Print this page" + confirm dialog naming that the page goes to Android's print screen/service (may use network, may cost). Our delegate is installed for one request only; the view's own print delegate is saved and restored on every path. Page-identity guard. No "printed" claim. PrintPageTest, b74 renders. Unverified on device.

## v227 - System print: request-scoped handler ownership
Per-request PrintReq owns the handler it installed; restore only if the tab's handler is still ours; no prev-chaining; same-tab overlap refused (s_print_busy); close-tab ends request; timeout/late callbacks guarded and toast only for the on-screen tab. Seams printRequest/printHandoff. 12 PrintPageTest tests drive the real delegate callbacks (same/cross tab, close, timeout, late, failure, private). Unverified on device.

## v228 - two new read-only destinations: tiwari://app-access, tiwari://app-storage (candidates, not counted by me)
App access: lists this app's declared permissions with Android's current setting (runtime allowed/not allowed; install-time; system-only; unknown), phone-level only, purpose lines, button to Android app settings. Nothing requested. App storage: totals of filesDir and cacheDir (links not followed, entry cap, background thread) plus counts of notes/read later/blocked sites/reminders. Nothing cleared. Host tests + fixture renders b75/b76. Unverified on device. 371 classes, 4 batches green.

## v229 - app-storage wording only
"App files" note now says only what is true by construction: everything stored in the app files folder, including anything the browser engine keeps there. No source claim about where the engine profile lives (the pinned API has no profile-dir setting and the app sets none). b76 re-rendered with fixture sizes. No full-suite rerun (strings only; StorageInfoTest and render re-run green).

## v230 - review fixes: app-access rereads on resume; storage marks unlistable folders partial
AppAccessActivity.fill() rebuilds the list on every onResume (test: state flips after pause/resume, no duplicate rows). StorageInfo.measure: a folder whose listFiles() is null sets partial (total shown as "At least ... (some folders could not be fully counted)", en/hi). Test locks a subfolder (runs the partial branch only if the sandbox honors permissions). 371 classes, 4 batches green.

## v231 - release source for the 1.9.38 TEST build (vc50, "Beta 1.9.38")
Only change since v230: deterministic listFiles-null test (File subclass). Built with assembleDebug signed by the beta key (same pipeline as 1.9.37). APK sha256 8d33c2d1882d8d11277e95af2ee7786312ecabb99fa7b3fd6491078e4875adda. Signer cert 10fb7ada3eb7cee25e3b1e21e4245dd4a50328a218be9e266ea1b3fba293eea2, v2 scheme, arm64-v8a, package com.tiwari.browser.one, versionCode 50. Not phone-verified.
- v231 APK sha256 8d33c2d1882d8d11277e95af2ee7786312ecabb99fa7b3fb6491078e4875adda (correct value; draft release 431159862)

## v232 - reliability repair (no count change)
- Start-page search box: tiwari:// and chrome:// addresses typed there (form -> tiwari://search?q=) now open the app screen through the same load() path as the address bar; before, they were passed to the engine and silently dropped. MainActivity.startPageRequest/startPageSearch; StartPageAddressTest (real MainActivity, form URL as the page submits it, address-bar Enter, background tab refused).
- Page menu: first menu is 11 rows (new tab, tabs, private/back to normal, bookmarks, add bookmark, history, downloads, share link, find, desktop site, settings) + "More"; every other row moved behind "More" with a Menu back row, same conditions and confirms (clear history stays a danger row with its confirm). MenuStructureTest + renders b77.
- Build: release build type, NOT debuggable, no shrinking, same beta signer. versionCode 51, "Beta 1.9.38b". 1.9.38 (vc50) was the debuggable debug build.
- Phone-unverified. 374 test classes, 4 batches green.

## v233 - unknown address message (no count change)
- Typed or start-page-submitted tiwari:// text TIWARI does not have, and unsupported chrome:// addresses, now show a clear toast (s_addr_unknown en/hi) instead of nothing. StartPageAddressTest extended; targeted test green; FULL 4-batch suite and a release rebuild NOT yet rerun for v233 (v232 APK predates this change).

## v234 WIP - StartPageCallbackTest (test status NOT yet known at backup time)
- New test file StartPageCallbackTest.kt drives the real navigation delegate's onLoadRequest (home resource vs https origin). Written, not yet run when backed up. v233 batch 1 hit exit 137 (memory) twice on this box; batches 0,2,3 green on v233.
- v234 result: StartPageCallbackTest 5/5 green (real onLoadRequest: home resource form opens notes + list dialog, https page origin opens nothing, unknown address toast, all return DENY). Full suite on v234 source: batches 0,2,3 green, batch 1 green when split in two (1/8 and 5/8) after exit-137 memory kills of the 1/4 batch. Release APK TIWARI-Beta-1.9.38b.apk built from this source: sha256 056cf0af50a049db4baf48e5d779752e5f8c3eb9161a81cda95d93f9113f2e67, vc51, signer 10fb7ada..., not debuggable, contains s_addr_unknown and startPageRequest. Phone-unverified.
