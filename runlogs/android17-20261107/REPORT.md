# TIWARI Android17 readiness research, 2026-11-07 09:37IST

User reports GalaxyS25FE,Android17,OneUI9. Software-information screenshot pending. No runtime acceptance claim. No run/install/reservation/upload authorized or executed.

Pinned vc53 release: min26,target36,compile37; ARM64 present. Offline ELF audit passes all17arm64 files for PT_LOAD>=16384 and offset/vaddr modulo16384 congruence. Necessary native-format check only, no execution proof.

Android17 all-app behavior: app memory limits, background audio lifecycle/focus denial, keyboard state after unhandled config changes. Source MediaService.kt takeFocus sets focus field then ignores AudioManager.requestAudioFocus return. Risk: denied focus may be treated as held and not retried. No patch, no runtime reproduction. MainActivity handles orientation/config changes and uses FLAG_SECURE; those source facts do not prove keyboard/privacy behavior. Target37-specific restrictions must not be conflated with current target36.

Runtime alternative: Samsung RTL public model search shows9S25FE devices, allAndroid16/OneUI8.0or8.5. Other models showAndroid17/OneUI9. Not exact reported model+OS. Samsung account unsigned-in, balance unverified. Official rules20credits/day,15min/credit,min30min2credits. Must not reserve without authority. Shared device: uninstall required; official warning that leftover app/data can be obtained by next user. Not a verified private APK-upload environment. Synthetic-only use and cleanup verification would mitigate device leftovers, not eliminate Samsung disclosure. Owner-device explicit test-only installation permission would match exact device if OS confirmed, but original all-tests-before-delivery gate still applies absent clear exception.

Sources read:
- https://developer.android.com/about/versions/17/behavior-changes-all (official, lastupdated2026-10-28; all-target changes)
- https://developer.android.com/about/versions/17/behavior-changes-17 (official,target37changes)
- https://developer.android.com/about/versions/17/migration (official,test existing target before migration)
- https://developer.android.com/guide/practices/page-sizes (official,native16KB compatibility)
- https://developer.samsung.com/remotetestlab/devices (livebrowser inventory transient)
- https://developer.samsung.com/remotetestlab/doc/about-remote-test-lab (livebrowser,current account credit policy)
- https://developer.samsung.com/remotetestlab/doc/get-started-with-web-client (official,upload/client)
- https://developer.samsung.com/remotetestlab/doc/tests-on-devices (official,install/uninstall/logs)
- https://developer.samsung.com/sdp/blog/en/2022/08/23/troubleshooting-common-issues-while-using-the-remote-test-lab-service (official privacy warning)

Open: screenshot,actual Android17 runtime access,explicit test-only installation or informed shared-labupload/credits authority. No release qualification gained.
