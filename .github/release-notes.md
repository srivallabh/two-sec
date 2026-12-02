two-sec puts a short breathing pause in front of the apps you choose, so you open them on purpose instead of on reflex.

## Install
1. Download the `.apk` below and open it on your phone (allow "install unknown apps").
2. If Android says **App not installed**, turn off *Scan apps with Play Protect* in the Play Store for the install, then turn it back on.
3. Open two-sec, tap **Turn on**, and enable *two-sec app pause* in Accessibility. On Android 13+, first go to Settings › Apps › two-sec › ⋮ › **Allow restricted settings**.
4. Tap **Choose apps**, tick the apps to guard, and tap **Confirm**.

If you installed an earlier test build (v0.1), uninstall it first. If you have v0.2.0, just open this APK and it installs over it. Later updates arrive on their own.

## What's in it
- Pick apps to guard, with search, Confirm and Cancel.
- Breathing pause with countdown and a count of today's attempts; "Open" appears only after the pause.
- Settings: pause length (2 to 30 s), how long an app stays open after you continue (1 to 60 min), custom message.
- Daily stats and a switch to take a break from guarding.
- **Automatic updates** (new in v0.3.0): two-sec checks this Releases page about once an hour and when you open it, then downloads and installs new versions. Android may ask you to allow "install unknown apps" once, and some phones ask you to tap Update. Turn it off in Settings › Updates.
- New in v0.4.0: a screen that explains exactly what the accessibility service sees before you turn it on, a privacy policy link under Settings › About, and smaller APKs (R8). Targets Android 16.
- Works on Android 8.0 and newer. The only network use is the update check against GitHub; your settings and stats stay on the phone.

Builds are signed with the sideload key in this repository, so treat APKs from anywhere other than this Releases page as untrusted.
