# R1 run 42195203668 (b674f07, test-v338) - FAILED CLOSED pre-emulator

Started 2026-11-06 09:27:35 UTC (14:57:35 IST); completed failure ~1 min. NO emulator spend.

Failed step: "Fetch pinned signed release APK (release tier; sha256-verified, fail closed)" - curl exit 22 (HTTP >=400)
0.2s into the step. Env dump in logs confirms RELEASE_TIER=1, RELEASE_ASSET_ID=716308606,
RELEASE_APK_SHA256=93400feb...768d45, scope STAGES=F EXT_ONLY=1, EMU_BUDGET=570. GH_TOKEN was set (masked).

Root-cause hypothesis: Actions GITHUB_TOKEN cannot read DRAFT release assets (HTTP 404 on
/repos/.../releases/assets/716308606). The same download succeeds with a user PAT (verified locally 14:55 IST).

Fail-closed design worked as intended: sha256-pin step failed before any billable emulator minute.
Estimated cost: ~1 min ubuntu-latest setup ~= $0.01-0.02 (within the $0.10 cap; no second run attempted).

Fix options reported to main: (a) publish the draft release (stays inside private repo), (b) PAT as
Actions secret (rejected: violates no-secret-upload), (c) diagnostic visibility run.
