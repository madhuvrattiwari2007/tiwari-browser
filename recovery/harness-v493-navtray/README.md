# Harness v493 (LOCAL, unpushed): navtyped post-cold-restart tab-tray recovery - 2026-11-06
Trigger: CUR7/run-42176679068 F3 nonpersistence NOTRUN - post-restart navtyped(tiwari://history) FAILED 3x.

## Actual cause (from preserved CUR7 artifacts)
nv_fail_ui.xml shows the app restored into the TAB SWITCHER after the cold restart + SHORTCUT_NEW_TAB
("Tabs 2", "Search your tabs", "Start page" card, focused "New tab" button). navtyped's blind fallback tap
(start-page search input at 245,1107) hit the tray; the typed text went nowhere; addr read-back empty x3.
App behaved as designed (session restore shows the tray); harness heuristic was blind to the tray state.

## Fix (tools/emu-secure.sh navtyped only; real user route, no test-only bypass)
When the url bar is absent and the dump shows the tray marker "Search your tabs" (s_search_your_tabs,
strings_ui.xml:246), tap the fresh tab's card (ui.py EXACT "=Start page", s_start_page:251) once, re-try the
url bar, then fall back to the legacy start-page tap. Unchanged when no tray is present; a stuck tray still
fails closed after 3 tries with nv_fail evidence. No manifest route exists for tiwari:// (verified: no
intent-filter), so an intent open would be a test-only bypass - NOT used.

## Qualification (local, harness-only)
- tools/test/navtyped-tray.sh (NEW): extracts the REAL navtyped+type_in and drives them against a mini adb
  stub: tray scenario passes (card tapped at 384,450, then typed navigation lands); stuck-tray scenario
  fails closed rc=1 after 3 tries. NAVTYPED-TRAY-SUMMARY failures=0.
- stage-filter-audit failures=0; stagef-stub 47/47; tapact-glue/rowflow-glue/stagef-scroll/stagef-replay/
  stagef-pr/f7-store-count/ui-map all GREEN.

## Routing fact established during investigation (release-acceptance material)
tiwari://history has FOUR app routes: typed address -> openInternal -> secureOpenOf -> IN-TAB secure page
(production; native branch at MainActivity:3563 unreachable when secure loads); menu "History" row
(MainActivity:2302) -> NATIVE HistoryActivity; start-page shortcut (:2216) -> NATIVE; intent extra (:52) ->
NATIVE. The typed address is the ONLY in-tab route. HistoryActivity reads the same LocalHistory store and
carries no FLAG_SECURE (history is PRIVATE_DATA, not SENSITIVE). Typed-address usability post-restart was
the harness gap fixed here; no app defect evidence.
