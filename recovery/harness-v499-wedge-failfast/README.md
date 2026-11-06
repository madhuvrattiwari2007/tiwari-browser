# harness v499 - capture-channel fail-fast (qualified 2026-11-06 ~15:56 IST)

Lesson: run 42197579022 (R1b) - a wedged capture channel burned 7x40s of the 570s budget AFTER the wedge was
forensic-captured; all F checks went NOTRUN by budget exhaustion.

Changes (tools/emu-secure.sh):
- dump() bounded to EMU_DUMP_TIMEOUT (default 15s; healthy dump is 2-5s) for BOTH the device dump and the pull.
- Failure cascade: 1st failure -> forensic wedge (once). 2nd -> capture_recovery: ONE bounded, state-preserving
  probe (pkill -f uiautomator kills only the harness's own stale dump CLIENTS - app process, system_server, adbd
  untouched, so no acceptance-chain subject is reset; a successful probe's fresh dump is used in place). Probe
  failure -> fatal abort: remaining checks NOTRUN (no capture = no verdict). A wedge AFTER one recovery -> immediate
  abort (chronically unstable).
- forensic() adds /proc/loadavg + /proc/pressure/{cpu,io,memory} + adb get-state (out/psi-<tag>.txt): R1b left
  CPU-starvation vs lock-wedge UNSEPARATED; PSI discriminates next time.
- shot() unchanged: screenshots stay corroboration, never a substitute for interactive hierarchy proof.

Suite (tools/test-emu-secure.sh, stub adb): +uifail (persistent failure -> fail-fast), +uihang (hanging dump killed
by EMU_DUMP_TIMEOUT -> fail-fast), +uifail_once (2 failures then green via recovery probe). uifail + pullfail
expectations moved from the superseded per-check "UI unreadable FAIL" semantics (tooling failure mislabeled as
app-check failure) to the fail-fast NOTRUN class. 62/62 scenarios pass locally.

R1b root-cause state: emulator ALREADY ran -gpu swiftshader (proven from the job log; a GPU-flag change has no
verified upside). geckoview-config.yaml is honored only on debuggable apps (Mozilla doc), so SWWR was a no-op on
the release bytes. Wedge mechanism unseparated: screencap + uiautomator + top + getprop all died together.
