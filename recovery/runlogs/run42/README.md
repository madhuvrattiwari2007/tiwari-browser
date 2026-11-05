# Run 42 (42023540082, sha 6f37a21, v429 harness, focused R/W/K/A2(5b)/C/X/L)
12:00-12:14 UTC 2026-11-05. Conclusion success (zero FAIL). pass=9 fail=0 notrun=6, elapsed 463s of 570.
- R recents PASS (r10 fully black card, owner-inspected).
- W swipe-away PASS (task removed by up-fling, TaskRecord-verified, w11 shows launcher, relaunch clean).
- K check 5 NOTRUN (honest): tab pids 3648+3804 killed and verified dead, but no port_disconnect_wiped followed
  (1->1) - the secure page survived :tab kills for the second time (run-41 shape confirmed). The page is hosted
  outside :tab processes; WHICH process is still unconfirmed (no stronger claim made).
- A2 check 5b PASS (decisive property verdict): app process 3547 killed with kill -9, relaunched as pid 4161,
  notes text returned only through a FRESH Port accept (3->4; the accept line is timestamped 12:12:26.177 from
  the NEW pid 4161 - provenance bound). In-memory bridge token/state died with the process; the bridge re-handshook.
- C clipboard NOTRUN: variants 0/txt tapped the a11y-centre with no op=act (a11y bounds sit ~178px below the drawn
  control on this page); the -178 variant's third dump came back an EMPTY hierarchy (no webview, no url node), so
  bounds reuse was correctly REFUSED (page/layout unverifiable). Interaction still unestablished; no app defect
  evidenced. c10_passgen.png all black (FLAG_SECURE, expected).
- X PASS (files/mozilla clean; 20 AccessibilityNodeInfoDumper-provenance lines excluded and disclosed; raw logcat kept).
- L lock PASS (same provenance chain as run 41: device readback lockPriv=true, BiometricPrompt focus, PIN unlock back
  to the private tab; l10 black capture is corroboration only).
Standing NOTRUN: a11y/autofill, hostile-sender, actual-crash format, shipped-default flags.
Artifact 13413721837. Full logs in the Actions run.
