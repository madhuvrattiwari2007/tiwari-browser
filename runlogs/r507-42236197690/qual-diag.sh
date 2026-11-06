#!/bin/bash
# Local qualification of the capture_diag / stderr-preservation patch. Stub-only: proves shell control flow,
# nothing about app or emulator. Reuses the committed hdr.sh run() wrapper.
source /tmp/suitechunks/hdr.sh
export DIAG_TO=2 DIAG_TO_LOGCAT=2 DTO=2 ATO=5
# Q0: success path - capture_diag never called, no diag artifacts, zero added overhead
run happy 0 -x capture_diag "STEPS-NOT:capture_diag"
# Q1: dump hangs (raw 124) + ANR files present - diag pulls both device-reported files, dumpsys all answer
STUB_UIHANG=1 run diag_anr 1 200 "capture channel unrecoverable" "STEPS:dump rc=2 raw=124" "STEPS:capture_diag\(dumpfail\): anr artifacts pulled=2" "STEPS:dumpsys SurfaceFlinger rc=0" "STEPS:capture_diag\(dumpfail\): logcat -d snapshot rc=0"
# Q2: dump hangs + /data/anr ls fails (rc=1) - fail closed, pulled=0, other probes still run
STUB_UIHANG=1 run happy 1 200 "capture channel unrecoverable" "STEPS:anr dir ls rc=1" "STEPS:anr artifacts pulled=0" "STEPS:dumpsys window rc=0"
# Q3: dump hangs + /data/anr empty (rc=0, no names) - no pull attempted, fail closed
STUB_UIHANG=1 run diag_anr_empty 1 200 "STEPS:anr artifacts pulled=0" "capture channel unrecoverable"
# Q4: dumpsys SurfaceFlinger hangs - its own 2s timeout only, partial output preserved, later probes unaffected
STUB_UIHANG=1 STUB_SF_HANG=1 run diag_anr 1 200 "STEPS:dumpsys SurfaceFlinger rc=124 bytes=[1-9]" "STEPS:anr artifacts pulled=2"
echo "FAILS=$FAILS"
