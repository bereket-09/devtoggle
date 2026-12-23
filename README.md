# DevToggle

**One tap to hide Android Developer options, one tap to bring them back.**

Many banking, payment, government-ID and streaming apps refuse to open while Developer options are on. If you build Android apps, you keep switching them off before opening those apps and then tapping "Build number" seven times to get them back. DevToggle replaces that with one tap, and can do it for you automatically.

**[Download the APK](https://github.com/bereket-09/devtoggle/releases/latest)**, then do the [one-time setup](#one-time-setup).

<p align="center">
  <img src="docs/screenshots/dev-mode.png" width="260" alt="Dev mode">
  &nbsp;
  <img src="docs/screenshots/normal-mode.png" width="260" alt="Normal mode">
  &nbsp;
  <img src="docs/screenshots/automatic.png" width="260" alt="Automatic tab">
</p>

The app has three tabs: **Home** (the big round button switches modes, with what's on right now and the timer), **Automatic** (auto-switch for apps, accessibility services) and **More** (tile, widget, shortcuts, setup).

## What it does

DevToggle has two modes:

| | Dev mode | Normal mode |
|---|---|---|
| Developer options | on | off |
| USB debugging | on | off |
| Wireless debugging (Android 11+) | as you left it | off |
| Accessibility services (optional) | as you left them | off |

The app writes the three system settings behind these switches directly (`development_settings_enabled`, `adb_enabled`, `adb_wifi_enabled`). The switch in Settings resets all your individual developer options when you turn it off. DevToggle doesn't, so your animation scales, "Stay awake", USB configuration and so on are all still there when you come back to Dev mode.

### Ways to switch

<img src="docs/screenshots/tile-and-notification.png" width="300" align="right" alt="Quick Settings tile and status notification">

- **Quick Settings tile.** Swipe down and tap it. The tile is lit with `</>` in Dev mode and shows a shield in Normal mode. Long-press it to open the app.
- **Status notification.** Every switch posts a notification. In Normal mode it stays in the shade, with **Dev mode** and **Dev in 10 min** buttons.
- **Normal mode for a while.** Pick 5, 10 or 30 minutes or an hour. Dev mode comes back by itself, even after a reboot.
- **Home-screen widget.** A 1×1 DEV / NORMAL button.
- **App icon shortcuts.** Long-press the DevToggle icon for Normal mode, Normal 10 min, Dev mode and Toggle. Automation apps can send `app.devtoggle.shortcut.NORMAL_TIMED` with an int extra `minutes` (1–240) for a different length.

<br clear="right">

### Auto-switch for apps (optional, off by default)

<p align="center">
  <img src="docs/screenshots/app-picker.png" width="260" alt="Choosing apps">
</p>

Choose the apps that complain. When one of them comes to the front, DevToggle switches to Normal mode. A few minutes after you leave it (1, 2, 5 or 10, your choice), Dev mode comes back. A manual switch to Normal is never undone automatically.

It uses **Usage access** to see which app is in front. It deliberately does not use an accessibility service, because many banking apps refuse to run while an unknown one is enabled.

An app that checks the moment it starts can still notice before the switch happens. For those apps, tap **Shortcut** next to the app in the picker. That adds a home-screen icon that switches to Normal mode first and then opens the app, so it always works.

### Accessibility services (on by default)

<p align="center">
  <img src="docs/screenshots/accessibility-picker.png" width="360" alt="Choosing which services turn off">
</p>

Some banking apps also refuse to open while an accessibility service is on, because malware uses them to read the screen. Normal mode turns accessibility services off and Dev mode turns them back on, so apps like Dynamic Island-style overlays come back by themselves. This also happens with Auto-switch, shortcuts and the timer.

- **Edit** lists every installed service by name. Untick one to leave it on all the time.
- The services DevToggle turned off are saved, so the list survives restarts. If you turn a service on by hand while in Normal mode, it gets added to the saved list rather than replacing it. If a service was uninstalled in the meantime, it's dropped.
- It uses the same one-time permission, so there's nothing new to grant.
- Restoring writes the service list first and then `accessibility_enabled=1`, because some phone makers' builds only restart services when that flag changes. Tested on a Galaxy A34 (One UI, Android 17) with a Dynamic Island app, and on Android 15: the restored service was running again straight away. If a service doesn't come back on your phone, turn it off and on once in Settings → Accessibility and tell us which phone it was.

## Install

Download `devtoggle-<version>.apk` from the [latest release](https://github.com/bereket-09/devtoggle/releases/latest) and open it on your phone, allowing installs from your browser or file manager if Android asks. Or install it from your computer:

```bash
adb install devtoggle-1.3.apk
```

The release APK is signed with the project's own key. A build you make yourself uses a different key, so Android won't install one over the other: uninstall first, then grant the permission again.

### Build it yourself

You need JDK 17+ and the Android SDK (set `sdk.dir` in `local.properties`).

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release builds are signed when a git-ignored `keystore.properties` (with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`) is present; otherwise `assembleRelease` gives an unsigned APK.

## One-time setup

<img src="docs/screenshots/setup.png" width="220" align="right" alt="Setup screen">

Android only lets a computer grant the permission to change these settings. You do it once, with the phone connected over USB debugging:

```bash
adb shell pm grant app.devtoggle android.permission.WRITE_SECURE_SETTINGS
```

The app shows this exact command, with Copy and Share buttons, and moves on by itself once the permission arrives. The grant survives reboots and lasts until you uninstall the app. Updating with `adb install -r` keeps it.

Optional, for Auto-switch: allow Usage access in the app, or run

```bash
adb shell appops set app.devtoggle GET_USAGE_STATS allow
```

To add the tile, use **Add** in the app's setup checklist (Android 13+), or swipe down, tap the pencil and drag **Dev mode** into your tiles.

<br clear="right">

## Good to know

- **adb disconnects in Normal mode.** Normal mode turns USB and wireless debugging off, so logcat, Android Studio deploys and `scrcpy` disconnect. When adb looks connected, the app warns you and asks before switching. After switching back to Dev, some phones (Samsung, for example) need the cable unplugged and replugged before adb returns.
- **Lock screen.** From a locked phone, the tile switches to Normal straight away, but asks you to unlock before switching to Dev. That way nobody holding your phone can turn USB debugging back on.
- **Reopen apps that already complained.** An app that is already open may only check when it starts. Switch first, then fully close the app and open it again.
- **This hides Developer options, nothing else.** It does not hide root, an unlocked bootloader, a custom ROM, a failing Play Integrity verdict or hooking frameworks. Apps that check for those will still refuse to run. Without root, no app can keep Developer options on and hide them from other apps, because any app can read these settings.
- **Some OEM settings are untouched.** Some Android versions from phone makers (MIUI/HyperOS, some ColorOS builds) have extra "USB debugging (Security settings)" switches that DevToggle leaves alone.
- **Checking what changed:**
  ```bash
  adb shell dumpsys settings | grep -A12 "name:development_settings_enabled pkg:app.devtoggle"
  ```
  This lists each change, with the time and the app that made it.

## How it's built

Kotlin, Jetpack Compose (Material 3), no other dependencies. minSdk 26, targetSdk 36. Tested on a Galaxy A34 (Android 17, One UI) and an Android 15 emulator.

| File | Role |
|---|---|
| `DevMode.kt` | Reads and writes the settings; remembers debugging flags |
| `DevTileService.kt` | Quick Settings tile |
| `Status.kt` | Status notification |
| `Revert.kt` | "Normal mode for a while" timer |
| `A11y.kt` | Turns accessibility services off and back on |
| `Watch.kt`, `WatchService.kt` | Auto-switch for apps (foreground service, Usage access) |
| `ShortcutActivity.kt` | App icon shortcuts and per-app Normal-mode shortcuts |
| `ToggleWidget.kt` | Home-screen widget |
| `ui/` | Compose screens: setup, main (Home / Automatic / More tabs), app picker, accessibility picker |
