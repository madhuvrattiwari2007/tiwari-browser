run 47 = GH Actions 42061489375 (test-v338 @ a17c4d3), STAGES=F small scope (no FM), bytes rebuilt by CI from source.
Outcome: job FAILURE; script pass=5 fail=1 notrun=6 elapsed=333s (well under the 570s budget).
PASS: install, launch, build identity, ext_installed, F3 control WITH body-marker proof (site.log GET 200,
  PRIVMARK-SAMPLE rendered, normal-tab identity, addr read-back).
NOTRUN F3 readback: control absent from the RENDERED history page (ready-gated) after ~40s of UI polling.
FAIL F3 private: harness bug - PTID read a STALE dump (no dump between SHORTCUT_PRIVATE_TAB and addrtext); fixed in v448.
NOTRUN F3 nonpersistence: guards correct (control=0 private=0, no verdict).
ROOT CAUSE (readbacks): run-as was NEVER broken - every fread since the first version passed the remote sh -c payload
  as MULTIPLE adb args; adb space-joins them, so "sh -c cat files/x" ran "cat" with no args = empty output. The probe's
  "sh -c echo probe" printed an empty line, misread as run-as failure. Fixed in v448 (single-arg frun) incl. stage X.
OPEN: whether the control write lands in the STORE FILE is still undecided - UI said absent, store corroboration was
  blind. Next small run with fixed frun is decisive: store+UI agree (real recording gap vs a11y readback gap exposed).
