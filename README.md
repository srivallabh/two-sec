# two-sec

A small Android app that puts a short breathing pause in front of the apps you choose.
When you open one of them, two-sec shows a calm screen first. You breathe for a few
seconds, see how many times you've reached for that app today, and then pick
**I'll skip it** (back to the home screen) or **Open <app>**.

Inspired by the idea behind one sec. This is original code and branding.

## What's in v0.1

| Feature | Where |
| --- | --- |
| Pick which apps to guard: search box, Confirm saves, Cancel discards | `AppPickerActivity` |
| Notice when a guarded app opens (Accessibility Service, foreground-app changes only) | `InterceptService` |
| Breathing pause: growing/shrinking circle, countdown, attempts-today count | `PauseActivity` |
| "Open" only appears after the pause ends; Back always means skip | `PauseActivity` |
| Unlock window: after you continue, that app won't pause again for N minutes | `Prefs.unlock` |
| Settings: pause length (2 to 30 s), unlock window (1 to 60 min), custom message | `SettingsActivity` |
| Home screen: service status, today's stats, "take a break from guarding" switch | `MainActivity` |
| Stats: pauses, went in and skipped per app for today / 7 days / all time, 7-day chart | `StatsActivity` |
| Habit apps: time on screen per day in apps you want to use more, daily goal (default 5 min), streak | `InterceptService`, `StatsActivity` |

Everything is stored on the phone in SharedPreferences. Nothing about you or your apps is
sent anywhere. See the [privacy policy](docs/privacy/index.md).

## Two builds

| Build | For | Updates | Permissions |
| --- | --- | --- | --- |
| `github` | Sideloaded APK from GitHub Releases | Updates itself from GitHub Releases | Internet, install packages, notifications |
| `play` | Google Play (App Bundle) | Through Google Play | None besides the accessibility service |

Play doesn't allow apps to update themselves, so the update code (`Updater`, `UpdateWorker`,
`InstallResultReceiver`) lives in `app/src/github/` and the Play build gets a no-op
`UpdateHooks` from `app/src/play/`. Both builds show an in-app disclosure
(`DisclosureActivity`) before sending the user to turn on the accessibility service.
Publishing steps are in [play/PUBLISHING.md](play/PUBLISHING.md).

## Download

Get the latest APK from the [Releases page](https://github.com/srivallabh/two-sec/releases).

## Build

You need **Android Studio** (Ladybug or newer) or a JDK 17+ with the Android SDK
(platform 36).

**Android Studio:** File › Open, pick this folder, wait for Gradle sync, then
Build › Build App Bundle(s) / APK(s) › Build APK(s).

**Command line:**

```sh
./gradlew assembleGithubDebug
# APK: app/build/outputs/apk/github/debug/app-github-debug.apk

./gradlew bundlePlayRelease   # needs keystore.properties with the Play upload key
# Bundle: app/build/outputs/bundle/playRelease/app-play-release.aab
```

If Gradle can't find the SDK, create `local.properties` with
`sdk.dir=/path/to/Android/Sdk` (Android Studio does this for you).

Every push to GitHub also builds the APK in Actions (`.github/workflows/build.yml`).
You can download it from the run's artifacts.

## Install on your phone

1. On the phone, turn on **Developer options** (Settings › About phone › tap
   *Build number* 7 times), then turn on **USB debugging**.
2. Plug the phone in and accept the prompt, then run:
   ```sh
   adb install -r app/build/outputs/apk/github/debug/app-github-debug.apk
   ```
   Or press ▶ Run in Android Studio with the phone selected.
   You can also copy the APK to the phone and open it, allowing "install unknown apps".
   - **"App not installed"?** Play Protect is the usual cause. Play Store › profile ›
     Play Protect › ⚙ › turn off *Scan apps with Play Protect*, install, then turn it back on.
     Also make sure you extracted the APK from the downloaded zip first.
3. Open two-sec, tap **Turn on**, and enable *two-sec app pause* under
   Accessibility › Installed/Downloaded apps.
   - **Switch greyed out?** On Android 13+, sideloaded apps can't turn on accessibility
     right away. Go to Settings › Apps › two-sec › ⋮ › **Allow restricted settings**, then try again.
4. Tap **Choose apps**, tick a few, and open one of them to see the pause.

Some phones (Xiaomi, Oppo, Samsung and others) stop background services to save battery.
If the pause stops showing, set two-sec's battery use to *Unrestricted*.

## Updating

From v0.3.0, two-sec updates itself from this repository's
[Releases page](https://github.com/srivallabh/two-sec/releases):

- About once an hour while the phone is online (WorkManager), and whenever you open the app,
  it asks GitHub for the latest release. If it's newer than the installed version, it
  downloads the APK, checks its size and SHA-256, and hands it to Android's installer.
- The first time, Android asks you to let two-sec **install unknown apps**. That permission
  only lets two-sec install over itself, because Android rejects any APK not signed with
  the same key.
- On Android 12 and newer, with *Install updates automatically* on (Settings › Updates),
  Android can let the app update itself with no prompt at all. Some phones still show one
  "Update" confirmation; then you get a notification and one tap finishes it. On Android 8
  to 11 that one tap is always needed. A sideloaded app can't do a fully silent install on
  every phone; only app stores and device-owner apps can.
- If the update can't install on its own, you get a notification "two-sec x.y.z is ready";
  tapping it starts the update. The home screen also shows an *Update now* card.

GitHub can't push to a phone directly, so "as soon as a release is out" means within about
an hour, or right away when you open two-sec.

Every GitHub build is signed with the same key (`app/sideload.keystore`), so a new APK installs
over the old one and keeps your settings. If you installed v0.1, uninstall it once first,
because v0.1 was signed with a different key. v0.2.0 has no updater, so install v0.3.0 by
hand once; updates are automatic after that.

### Publishing a release

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts` and merge to `main`.
2. Either run **Actions › Release › Run workflow** with version `v<versionName>` (for example
   `v0.3.1`), or publish a release under Releases with that tag.
3. The *Release* workflow builds the signed APK and attaches it as `two-sec-<tag>.apk`. It
   fails if the tag doesn't match `versionName`, since phones compare the two.

## How it works

`InterceptService` listens for `TYPE_WINDOW_STATE_CHANGED` events. It remembers the
last app in front and ignores the notification shade and keyboards. When the
foreground app changes to a guarded one that isn't inside its unlock window, it logs an
attempt and starts `PauseActivity` in its own task on top. Choosing **Open** starts an
unlock window and relaunches the app. Choosing **I'll skip it** goes to the home screen.
Each pause, open and skip bumps a per-day counter in `Prefs`; days older than 30 are
folded into per-app all-time totals. For habit apps it also runs a clock while the app is
in front and the screen is on and unlocked (screen on/off and unlock broadcasts), and saves
seconds per day when the app leaves the foreground.

## Ideas for next versions

- Other pause types: follow-a-dot, hold-still, type your reason for opening.
- Delay that grows with each attempt in a day.
- Ask "why are you opening this?" and log the answers.
- Reminders after N minutes inside a guarded app.
- Schedules (guard only during work hours).
