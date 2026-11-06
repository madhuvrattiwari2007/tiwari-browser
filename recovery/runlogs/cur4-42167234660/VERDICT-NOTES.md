# CUR4 run 42167234660 (branch test-v338, sha 5f5b603, v489 harness, STAGES=FM FMSUB=F5,F2)
Workflow conclusion: failure. SUMMARY pass=4 fail=2 notrun=9 elapsed=446s. Job 05:14:30Z-05:28:15Z.

## Raw verdicts (result-secure.txt)
- F5 FAIL: "delete confirm row ABSENT after ask (exhaustion-verified)"
- F2 FAIL: "confirm row ABSENT after ask (exhaustion-verified)"
- F1/F4/F6/F7/F8 NOTRUN "excluded by FMSUB scope" (correct scoping behavior; prior verdicts stand)

## VERDICT CORRECTION (owner analysis, 2026-11-06 IST): both FAILs are FALSE app-fail verdicts from a HARNESS selector defect, NOT app regressions. The routes stay UNQUALIFIED.
Evidence chain:
1. Both ask taps dispatched GENUINELY: F5 ack `msg_ok op=act page=offline cls=act.other geo=16,404,368,455 ev=192,430 vp=384,503,484 sr=1` (event inside acknowledged rect); F2 ack `... page=notes cls=act.other geo=16,344,368,395 ev=192,370 vp=384,503,551 sr=1`. F2 row dispatch also sr=1 in-rect (geo=16,444,368,513 ev=192,460) and editorwait confirmed the editor at poll 3 (prefilled EditText + grounded Delete, dump f2_edit_3.xml).
2. The FINAL preserved dump ui.xml CONTAINS the F2 confirm row: clickable container cd="Delete this note? Delete" + text child "Delete this note?" — the app DID render the confirm (real title s_note_delete_q="Delete this note?").
3. Mechanism proven ON THE ACTUAL RUN DUMP: `ui.py ui.xml '=Delete this note' act` -> rc=1 (exact-mode miss: '=' makes hit-detection exact-only; the real title carries a trailing '?'); `ui.py ui.xml 'Delete this note' act` -> 384 447 (substring binds the grounded clickable control, in-viewport). The v489 harness called taexpose with '='-prefixed labels, which can never match the real confirm titles.
4. The stub masked the defect: the stub taground strips '=' and substring-greps, so all 49 stub scenarios passed with the same labels. Stub fix (exact-aware taground) is part of v490.
5. F5's post-ask dumps were NOT individually preserved (taexpose keeps no per-window dumps; F5's tapact_Delete_act.xml was overwritten by F2's — same filename). F5 correction rests on the identical label defect + genuine sr=1 ask dispatch + CUR2 precedent (same substring label bound the confirm row on device, run 42159372491).

## Secondary harness gaps found (v490 scope)
- tapact deciding-dump filenames collide across pages (F5 vs F2 tapact_Delete_act.xml).
- APK sha256 not logged this run (source identity: commit 5f5b603).

## Inventory after correction
F6 PASS (CUR3 42163009884, stands); F2 partial -> route STILL unqualified (Save proven CUR3+CUR4; row dispatch proven genuine CUR4; editor identity confirmed CUR4; ask dispatched CUR4; confirm/ok route unexercised due to harness defect); F5 prior PASS current-route-unqualified (save+entry+readview+ask all re-proven CUR4; confirm/ok unexercised due to harness defect).

## ADDENDUM (v490): APK identity gap CLOSED - result-secure.txt line 1 carries `ARTIFACT: sha256=90b1d31ce2ddecf78b3b5396fceba95be9bf3ba42f81127f5e2a0d1bb82e8d75 path=browser/build/outputs/apk/debug/browser-debug.apk` (the harness logs it every run; my first read only tailed the file). No APK bytes are retained in the artifact (single 640828-byte evidence zip); the sha256 + commit 5f5b603 are the run's exact identity.
