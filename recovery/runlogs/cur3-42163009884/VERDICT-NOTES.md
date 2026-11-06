# CUR3 run 42163009884 (test-v338 @ 879e534, v488 harness, FM F5,F6,F2)
Job: failure conclusion (FAIL verdicts present), 2026-11-06T04:31:28Z -> 04:43:13Z (~11m45s).
APK: browser-debug.apk sha256 a0669dc507e38f68a87c5130cf744892c2d8ff88899daef0ccef85c6251dca70 (TEST_BUILD, package com.tiwari.browser.one, sdk=36).
SUMMARY pass=5 fail=2 notrun=8. F1/F4/F7/F8 NOTRUN (FMSUB exclusions, prior verdicts kept).

## F6 PASS (link-cleaner Clean) - positive evidence
tapfield(Web address) bound 384,595; typed value confirmed on bound input (length 50, value never logged);
tapact(Clean) grounded 136,709, op=act after ~2s; verdict line: tracking params stripped in-page, cleaned output
marker-verified, real param kept. Deciding dump tapact_Clean_act.xml.

## F2 FAIL (notes Delete) - causal chain verified in raw dumps
Save now WORKS: tapact(Save) grounded 130,997, op=act after ~2s; note persisted with timestamp "06 Nov 04:42"
(positive save evidence). Blocker moved past CUR2's Save defect to row activation:
the note row renders as a 3-7px CLIPPED SLIVER at the viewport bottom (text node a11y [64,1277][448,1280],
clickable ancestor [64,1273][704,1280], nested inside clickable list container [32,1245][736,1280]).
tapact grounded innermost -> tapped device 384,1098; op=act seen after ~2s; but the edit view never opened:
the deciding dump (tapact_Delete_act.xml, taken ~35s later) is still the list view and NO Delete node exists
in any dump. tapact(Delete) correctly fail-closed rc=1 (label absent).
Attribution UNDETERMINED: (a) harness tapped a clipped sliver / wrong nested container vs (b) app row
activation emitted op=act but did not open the editor. The row-activation -> Delete route is UNEXERCISED
with positive evidence. NOT an established app defect; NOT exoneration.
Harness gap: F2 flow has no expose-scroll before the row tap (taexpose exists only in the offline-list flow).

## F5 FAIL (offline Delete) - harness probe defect, NOT an app regression
Reading view ESTABLISHED (back_structural=1, identity bound to tiwari://offline, marker visible);
entry tap tapact(PRIVMARK-SAMPLE) grounded 384,927, op=act seen - that path still works.
f5readview probe criterion is `ui.py "=Delete"` DEFAULT mode (first-hit presence, no bounds requirement):
at probe 2 it matched the Delete node content-desc="Delete" clickable=true bounds=[0,0][0,0] - a ZERO-SIZE
unlaid-out node (Gecko exposes off-viewport rows with empty bounds) - and declared "row visible", stopping
the swipe loop. tapact act mode then correctly refused the zero-size target (fail-closed rc=1).
In CUR2 the same probe only matched at probe 3 when the node had real bounds, so the weakness stayed latent.
Fix: probe visibility must equal act-mode groundability (nonzero bounds, in-viewport, clickable) before
declaring the row exposed; otherwise keep swiping.
