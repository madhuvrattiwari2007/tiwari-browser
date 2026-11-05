# Run 43 (42029171750, sha 54f270d, v431 C-only minimal run, STAGES=C)
12:40:39-12:51:22 UTC [18:10-18:21 IST], conclusion success, script 254s (vs 463s full focused), pass=4 fail=0 notrun=5.
STAGES filter worked: only infra + C ran; header marked "FILTERED to: C".
C NOTRUN (3rd consecutive): tap variant 0 (a11y centre 384,768) OPENED the passgen length-chooser dialog
(final ui.xml: android:id/alertTitle, "Choose", options 8-16, CANCEL) - the tap landed ~178px BELOW the drawn
Copy control, on the length row. All later dumps show the modal dialog (no webview/url node) -> both empty-hierarchy
re-dumps (v431 mechanism fired, 2/2, logged) returned dialog state -> -178 variant correctly REFUSED reuse.
The Copy control at its drawn position was never tapped. Interaction unproven; page proven interactive at tapped coords.
PASS: install/launch/identity/ext. Caps 570/600/16/25 respected. App bytes = v422 (unchanged).
