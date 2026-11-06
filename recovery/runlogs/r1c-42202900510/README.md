# R1c run 42202900510 (d26dbbd, test-v338) - v499 fail-fast WORKED; wedge reproduced; app ANR'd late

Started 2026-11-06 10:28:23 UTC (15:58:23 IST); script elapsed 341s (vs 588s in R1b) - fail-fast saved ~42% of the wedge burn.

## Reproduced positive evidence (2nd consecutive run on the pinned bytes)
- relapk=success: LFS pull + downloaded-byte sha256 == 93400feb...768d45; ARTIFACT record matches.
- PASS install + PASS launch (com.tiwari.browser.one, API 36).
- REL_TIER_LOGS positive again: 2 TIWARI pagestop lines (10:32:37/10:32:39, success=true priv=false).

## v499 mechanics verified live
- dump failures bounded (15-20s each, not 40s); forensic once at +229s; ONE state-preserving recovery probe at +314s
  (pkill of stale uiautomator clients; app untouched); probe failed -> fail-fast abort, all remaining NOTRUN.
- Recovery probe INEFFECTIVE: stale-dump-client mechanism excluded as the cause.

## Wedge evidence (report only what it demonstrates)
- psi-wedge.txt / psi-exit.txt: ONLY the get-state line ("device"). adb TRANSPORT alive; the shell-EXEC channel
  dead (cat /proc/pressure/* never returned). PSI itself demonstrates NOTHING about pressure - its unavailability
  is the evidence: transport alive, shell exec dead.
- adb root FAILED at start this run ("unable to connect for root: closed") - transport fragile from the start.
- screencap dead from +140s (0 bytes again; no visual evidence this run).
- NEW vs R1b: logcat (674KB, ends 10:34:53) shows REAL app ANRs: WindowManager ANR in MainActivity at 10:34:18
  (input dispatch timeout), ActivityManager ANR in com.tiwari.browser.one at 10:34:33, and an input-window ANR in
  system_server at 10:34:48. App pages still loaded at +256s (pagestops); app main thread stalled by +355s.
  INTERPRETATION (labeled): progressive resource exhaustion on the 2-vCPU swiftshader runner is the leading
  candidate; NOT proven (PSI unavailable); NOT an app defect verdict - environment evidence only.
- SUMMARY pass=2 fail=1 notrun=10 elapsed=341s. F-chain NOTRUN, zero captures.

## Next discriminator proposal (v500): capture the QEMU/emulator process's HOST-side CPU at wedge (runner top/ps -
  the host shell is independent of the dead device shell): qemu pegged ~200% = guest starvation; qemu idle with
  dead adbd = guest lock. Cheap, harness-only, decisive for the starvation-vs-lock separation.
