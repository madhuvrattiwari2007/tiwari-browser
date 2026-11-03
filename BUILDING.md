# TIWARI Browser - Beta 1.9.1 (versionCode 13), 30 Oct 2026

Signed APK for this source: tiWARI beta 1.9.1, SHA-256:
f48012cad83b2e90fce510873f0bb8787cfe0190ede22db274580b80ad411c7a

Package: com.tiwari.browser.one. Signed with the beta 1.0 key (CN=beta 1.0, O=Tiwari).

## What changed since Beta 1.9 (vc12)
- Start screen: decorative T badge and yellow dot removed (normal + private); wordmark kept.
- Tab grid: closing the last tab of the shown kind (swipe or card X) now dismisses the grid, so closing
  the last private tab visibly lands on the last-used normal tab.
- Tab grid header: dustbin replaced by a three-dot popup menu:
  New tab / New private tab / New group with this tab / Select tabs / Reopen closed tab (normal) /
  Close all tabs (confirmed; pinned tabs stay) / Clear browsing history (normal) / Settings.
- Select tabs: multi-select with Select all / Close tabs (confirmed) / Add tabs to new group /
  Bookmark tabs / Share tabs / Pin tabs. Private bookmark/share ask first.
- Pin tabs: persisted for normal tabs, pinned sort first, pin badge, Close all skips pinned.
- Tab grid opens with a 180 ms fade + zoom.
- Restart handling: a dead tab process is reopened only while the app is visible; background deaths
  reload on return and the "Tab restarted" notice shows on return, not over other apps.

## Build
JDK 17 + Android SDK. `gradle :browser:assembleDebug` (debug type is signed with the beta key;
provide KS_FILE and KS_PASS_FILE). Unit tests: `gradle testDebugUnitTest` (106 tests).
