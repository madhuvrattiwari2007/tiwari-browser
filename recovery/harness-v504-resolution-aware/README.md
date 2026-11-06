# harness v504: resolution-aware scroll swipes (2026-11-06, LOCAL-QUALIFIED, not pushed to test-v338)

- geom/swp helpers inside the v459 scroll-helper range: W/H from LIVE `wm size` (cached), swipes in viewport
  fractions; fail-closed when wm size unreadable (swipe skipped, steps.txt line).
- 10 fixed-coordinate swipe sites (768x1280 literals x=384, y 300-1000) converted; originals kept in comments.
- Stubs STUB_WM-parameterized (default 768x1280); extraction count check 5->7 (+geom/swp greps).
- Local qualification: 39 stagef-stub scenarios + all wrapper/glue suites + stage-filter-audit rc=0 at BOTH
  768x1280 and 480x800; positive geometry check: 480x800 emits "input swipe 240 624 240 184".
- Profile evidence: cmdline-tools 20.0 (build 14742923, ubuntu-26.04 v20261101.186) has NO plain "Nexus One"
  id; all 480x800-class definitions deprecated. Deterministic route: AVD from 'Nexus 4' + config.ini
  hw.lcd.width=480 hw.lcd.height=800 hw.lcd.density=240, force-avd-creation: false, wm size/density logged.
- Commit on test-v338 (local only): 74be8bb. Purpose: one proposed release-tier smoke+F run at 480x800
  (main review pending; no CI GO given).
