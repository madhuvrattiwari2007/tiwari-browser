# Known local stub-suite flakes (NOT app results, NOT counted as passed)

Recorded 2026-11-06 (v501 qualification). The clipboard dump-variant scenarios
(clip_drift, clip_drift_changed, clip_emptydump, clip_emptydump_stuck, clip_dialog)
fail intermittently IN THIS SANDBOX on BOTH the pre-v500 and post-v501 harness trees
(verified via git stash A/B). They are timing-sensitive local stub expectations about
uiautomator dump variants; they prove nothing about the app and are unrelated to the
CONTROL-integrity work. They are recorded here so they are neither hidden nor counted
as passed. Repair is a separate, pending harness task.
