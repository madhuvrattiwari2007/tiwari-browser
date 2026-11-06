# harness v495 (local, qualified 2026-11-06): bounded boot-readiness hardening

Trigger: CUR8 run 42184145387 - install aborted "adb: device offline" after a single boot_completed=1
read; empty getprops + "unable to connect for root: closed" show the device/adbd was NOT stably up.
A single positive read is not a ready state.

## Changes (tools/emu-secure.sh + stub adb; additive, debug-path behavior unchanged when already-ready)
- ready_gate LABEL: explicit ready-state requirement - ALL of get-state=device, sys.boot_completed=1
  (fresh), ro.build.version.sdk non-empty, pm round-trip answers; bounded polls (EMU_READY_TIMEOUT,
  default 90s, poll ~3s), every poll logged; on timeout preserves out/ready_gate_<label>.txt and the
  caller aborts via the existing fatal -> all-stages-NOTRUN cascade.
- Called as ready_gate preinstall after adb root, before install.
- Install retry: on rc=2 with output matching "device offline|device not found|: closed", re-run
  ready_gate install-retry and retry install ONCE (new IR=6 = gate never re-passed; aborts normally).
- Stub adb: get-state (default "device"; readygate_flap = offline x2 then device; readygate_never =
  always offline), install_offline_once (first offline, then Success).

## Local qualification (2026-11-06)
ready-gate.sh 3/3 (rg_flap: ready at poll 3 + install proceeds; rg_never: fatal pre-install + preserved
evidence + all NOTRUN; rg_retry: one bounded retry -> install PASS). Full requal green: audit 0,
navtyped-tray 0, release-tier 0, release-tier-f3 0, stagef-stub 5/5, scroll/replay/pr 0,
f7/rowflow/tapact 0.

## rc mapping (main review 13:38)
adb exit codes through install_apk's wrapper: 124/137 -> rc1 (timeout); ANY other nonzero -> rc2
(adb error, incl. CUR8's adb rc=1); 0 without "Success" -> rc3; 0 without pm listing -> rc5.
The retry activates ONLY on wrapper rc2 AND output matching the transport pattern
("device offline|device not found|: closed"). CUR8's exact case (adb rc=1 + "adb: device offline",
byte-identical install.txt preserved in recovery/runlogs/cur8-42184145387/install.txt) is exercised
by scenario rg_retry through the REAL install path (stub install_offline_once: exit 1 + same string).
Non-transport failures fail closed: rg_nontransport (INSTALL_FAILED) -> normal fatal, NO retry.
