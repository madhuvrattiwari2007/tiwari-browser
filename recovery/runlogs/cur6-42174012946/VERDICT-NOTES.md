# CUR6 - run 42174012946 - v491 harness (test-v338 @ f1d6129) - 2026-11-06 11:52-12:07 IST (~06:22-06:35 UTC)

## Verdict: SUMMARY pass=6 fail=0 notrun=8, elapsed=257s. Workflow conclusion: success.
APK: browser-debug.apk sha256=cd2e6d48019ed570ec788c5d33ed6a3eee1e558631641e613ff9dd70511e1d44 (result-secure.txt ARTIFACT line). TEST_BUILD debug, API36 SWWR.
pass=6: install, launch, build identity, ext, F1, F4. notrun=8: F5/F6/F2/F7 (FMSUB exclusions) + check7/3b/crash/release-flags.

## F1 PASS (bookmark add) - positive chain
tapsheet(Add bookmark) tapped 452,691 on the native page menu of the loaded fixture page; rebuilt
tiwari://bookmarks page identity-bound (navtyped addr=[tiwari://bookmarks]); bookmark listed by the
identity-guarded scrolling readback AND present in the prefs store readback (f_bm_prefs.xml preserved).

## F4 PASS (passgen) - positive chain
tapact "Make a new one" grounded by ui.py act at 384,489 (tapact_Makeanewone_act.xml); ack op=act
page=passgen cls=act.pg.gen geo=16,131,368,181 ev=192,156 vp=384,503,0 sr=1. tapact "Copy" grounded at
384,591; ack cls=act.pg.copy geo=16,181,368,232 ev=192,207 sr=1. clipboard_readback match=true chars=16
(length only, content never logged). logcat FATAL/ANR count 0.

## F8 - owner pixel inspection (owner agent, 2026-11-06 12:07 IST) - VERDICT: PASS on current bytes
Captured this run: f_passgen_page.png + f_tabs_page.png (F2/F5 excluded by scope, so notes/offline were
not re-captured - their CUR5 current-byte verdicts stand). Both captures BYTE-IDENTICAL, 768x1280,
per-channel extrema (0,102), 2454/983040 non-black pixels = system nav-bar glyphs only; visually
inspected f_passgen_page.png myself: fully black except the nav bar. Page identity independently proven
this run: passgen by the F4 functional chain (acks page=passgen), tabs by fbind
(port_accepted/doc_reply/ready page=tabs). F8 protection is now current-byte + owner-verified for all
four sensitive pages (notes/offline CUR5, passgen/tabs CUR6).

## SCOPE CORRECTION (F3)
F3 emitted ZERO lines - not even NOTRUN. Structural cause (verified in source): the F3 chain runs under
the stage token F (emu-secure.sh:884 `if stage_on F`), the menu samples under FM (:1006); stage_on uses
comma-delimited token matching, so STAGES=FM can never execute F3. FMSUB=F1,F4,F3,F8 scoped samples only.
CUR3/CUR4/CUR5 (all STAGES=FM) also never ran F3; the last F3 attempt was run51 (STAGES=F). The F3 requal
needs STAGES=F (or F,FM) - a scope change for main to authorize. Harness gap flagged: an approved-but-
unreachable leg produced SILENCE rather than an explicit NOTRUN line; stage-filter-audit does not cover it.
