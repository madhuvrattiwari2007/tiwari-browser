# harness v505 (2026-11-06, LOCAL-QUALIFIED, not pushed to test-v338)

- Resolution gate in emu-secure.sh: EXPECT_WM/EXPECT_WMD armed -> effective wm size/density must match before install/launch, else fatal -> NOTRUN cascade. INERT by default.
- Trip evidence: 'resolution gate: expect 480x800@240 actual 768x1280@320' + 9 NOTRUN lines (ready-gate stub run).
- Workflow wiring for the PROPOSED single run: LAUNCH_IDLE unset; pre-created AVD (Nexus 4 definition + config.ini hw.lcd 480x800@240) + force-avd-creation:false (reuse semantics verified in action source: AVD-dir-exists skip + append-only config.ini).
- Local qualification: stage-filter-audit + ready-gate rc=0 at defaults (gate inert); stage-filter-audit rc=0 armed at 480x800/240.
- test-v338 local commit 5a7659e. Awaiting main's one-run decision; no CI GO.
