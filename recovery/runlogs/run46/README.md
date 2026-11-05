run 46 = GH Actions 42054777040 (test-v338 @ d51040c), STAGES=F, app bytes v432b UNCHANGED.
Outcome: job FAILURE; script summary pass=6 fail=2 notrun=11 elapsed=573s.
PASS: install, launch, build identity, ext_installed, F3 control visit landed, F refusal (private-history refusal, measured cur.priv).
FAIL: F1 (tapact's op=act verification can never fire for NATIVE menu rows - harness gap, bookmark itself unverified),
      F5 (Save offline row below the sheet fold; sheet scroll missing - harness gap; cascade left the sheet open and
      blocked later stages, whose navtyped correctly refused to type into a non-foreground app).
NOTRUN: F3 readback+nonpersistence (control write never landed within ~12s; pre/post history files EMPTY - run-as probe
        absent then; cause undetermined: slow async write vs recording gap), F6/F8 (popup cascade), F2/F4/F7 (budget gates).
Harness v445 fixes: tapsheet (native rows verified by disappearance, bounded in-sheet scroll), post-restart fresh NORMAL
tab (SHORTCUT_NEW_TAB), F3 control write polling (6x4s), run-as probe gating readback samples, reserves 337s + measured
overhead ~210s = ~547s worst. Stub: 5/5 scenarios green again after two stub-side fixes (not harness fixes).
