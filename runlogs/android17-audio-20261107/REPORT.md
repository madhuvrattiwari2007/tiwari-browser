# Scoped source fix: media audio focus

Existing path: Gecko onPlay -> MediaFlow optional normal-tab notification -> foreground media service -> post/startForeground -> takeFocus. Foreground service is established before focus request. Existing request results and request exceptions were ignored and request stored as held regardless; permanent loss did not clear the stored request, preventing reacquisition on next play. This is a source lifecycle bug relevant before Android17 too; not evidence of the prior ANR cause.

Android guidance says verify GRANTED before playback, do not continue when FAILED (focus locked, e.g. call), permanent LOSS will not receive future GAIN and user must explicitly resume; transient loss retains state. From API35 target, app must be top or foreground service. Gecko docs state focus-loss interrupt suspends audible sources separately from transport pause/play.

Repair scope: retain request only on GRANTED, explicit engine gain on success or permanent-loss interruption on denied/exception; clear ownership on permanent loss; retain transient ownership; main-handler callback and identity guard discard old callbacks; clear before abandon. No delayed-gain opt-in, no automatic retry/timer. Other service/button/feature/privacy settings untouched. API26 floor compatible.

Host proof: six new test methods x API26/34 =12 executions. Parent baseline same tests:12 total,6 failures(denial ownership,unexpected delayed response,permanent-loss reacquisition at both APIs). Fixed:12/12 pass. Existing MediaFlow8 and MediaNotification5 =13/13 pass. Selected total25/25,0fail,0skip. First test compilation had5unresolved method references, fixed using reflection for hidden Android listener getter. All changed production Kotlin compiled successfully. Shadow tests have no Gecko engine instance; they prove request/ownership lifecycle, not audible-source suspension, no audio playback or hardware claims.

A full host-suite attempt was killed by the command120second limit while tests running; no finished result. Do not count it as pass. Selected25test final rerun completed successfully after interruption. No CI, new APK, install, upload, reservation or delivery. Original signedvc53APK is unchanged and does not contain this source fix. Remaining runtime: interruption/recovery through actual Gecko sources, call/competing player/background restrictions and notification controls on Android17/OneUI9. All-tests gate remains unmet.

Sources:
https://developer.android.com/media/optimize/audio-focus
https://developer.android.com/reference/android/media/AudioManager#requestAudioFocus(android.media.AudioFocusRequest)
https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/MediaSession.html
