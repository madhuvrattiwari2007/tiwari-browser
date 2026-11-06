# R505 42218464656 (2026-11-06 18:02 IST): SETUP-ONLY failure, zero checks ran

- test-v338 @ a0ef4112 (v505a). Failed at the new AVD pre-step in 2m03s: avdmanager NOT on PATH (exit 127).
- The emulator step never started; the resolution gate never executed; NO app evidence of any kind; install/launch/smoke/F all not reached (not NOTRUN verdicts - never started).
- Cost: ~2 min standard Linux (~$0.012 gross, included allowance).
- Root cause class already documented in-file for sdkmanager (run 5); fix v505b mirrors that resolution. Job logs preserved here.
