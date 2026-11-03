# Bounded opt-in diagnostics (design only, NOT enabled, not implemented)
Status: research. Intent unresolved with the user (his reply stressed security, not a crash mechanism). Rule stays: no crash/hang/kill chrome:// endpoints, no fake endpoints, no count padding.

If the user later confirms he wants deliberate test commands, the only acceptable shape:
1. Entry: a tiwari://diagnostics page, normal tab only, never reachable from a web page or a tiwari://do link without an in-page ask/ok pair (same two-step pattern as other destructive actions, ok rejected without ask).
2. Warning text before ask: what happens, that open tabs and unsaved page text can be lost, that the app may close or restart.
3. Allowed actions (all recoverable, bounded, self-ending):
   - "Slow UI test": busy-wait on a background thread for at most 3 s, then stops itself (no main-thread hang; the UI stays responsive).
   - "Memory pressure test": allocate up to a fixed small cap (e.g. 64 MB), release after 5 s; skip if low-memory flag is set.
   - "Handled error test": throw and catch inside a worker, write one content-free line to the local crash list (no URL, no page text).
   - A simulated-crash screen only as an in-page state (a drawn sample), never killing the process.
4. Excluded: infinite loops on the main thread, Process.killProcess, native aborts, OOM to the point of kill, anything that bypasses the stop path, any network call.
5. Stop path: a Cancel control that ends the test at once; tests also time out by themselves; leaving the page cancels them.
6. Recovery: session/tab restore is unchanged; before any test the page checks that tabs are saved (existing session save) and shows that result.
7. Data-loss risk: none by design (no process kill); disclosed anyway.
8. Privacy/security: no secrets, URLs or page text in the diagnostics log; origin gate = same as other in-tab pages (tiwari:// only, user-initiated); not reachable under private tabs.
9. Tests required before enabling: ok-without-ask rejected, caps enforced, cancel ends the work, leaving the page cancels, log contains no URL.
Not counted as a feature until implemented and approved.
