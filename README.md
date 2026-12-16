# DevToggle

One tap to turn Android **Developer options** off before opening a banking app, and one tap to turn them back on. You no longer have to tap "Build number" seven times.

It writes the three `Settings.Global` keys behind Developer options:

| Key | Bank-safe | Dev |
|---|---|---|
| `development_settings_enabled` | 0 | 1 |
| `adb_enabled` (USB debugging) | 0 | 1 |
| `adb_wifi_enabled` (wireless debugging, Android 11+) | 0 | restored to what it was |

The app writes these keys itself instead of using the switch in Settings. The Settings switch resets every individual developer option. Writing the keys leaves those options alone, so your animation scales, "Stay awake", USB config and other settings come back as they were when you switch to Dev again.

## Build and install

Requires JDK 17+ and the Android SDK (`local.properties` → `sdk.dir`).

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## One-time permission grant

The app needs `WRITE_SECURE_SETTINGS`. A normal app cannot request this permission; you grant it once over adb:

```bash
adb shell pm grant app.devtoggle android.permission.WRITE_SECURE_SETTINGS
```

The grant survives reboots and lasts until you uninstall the app. Reinstalling with `adb install -r` keeps it. The main screen shows whether the permission is granted. If it is not, the screen shows this exact command with a Copy button.

## Ways to switch

- **Quick Settings tile (main one):** swipe down twice, tap the pencil (edit), and drag **Dev mode** into your tiles. On Android 13+ you can use the **Add Quick Settings tile** button in the app instead. Tap the tile to flip between Dev and Bank-safe. The tile is lit in Dev mode, and long-pressing it opens the app.
- **App shortcuts:** long-press the app icon to get *Bank-safe*, *Bank-safe 10 min*, *Dev mode* and *Toggle*. You can drag any of these to the home screen.
- **Widget:** long-press the home screen, open Widgets, and add **DevToggle**, a 1×1 button that shows DEV or SAFE.
- **Bank-safe for 10 min, then Dev:** this option is in the app and in the shortcuts. It turns dev mode off and sets a timer that turns Dev back on. While the timer runs, a notification offers **Dev now** and **Stay bank-safe**. A pending timer is re-armed after a reboot.

## Using it while connected over adb

Bank-safe turns USB and wireless debugging off, so any adb session drops (logcat, Android Studio deploys, `scrcpy`). The app warns you before this happens, and asks you to confirm if the phone is on USB with debugging on or has wireless debugging on. The tile and widget switch at once without asking, because that is their purpose. Switching to Dev turns USB debugging on again; you may be asked to re-accept the computer's RSA key.

### Samsung / One UI notes (tested on a Galaxy A34, Android 17)

- After switching back to Dev with the cable still plugged in, One UI may not restart adb over that cable. Unplug and replug it, then tap **Allow** if it asks.
- If notifications are off for DevToggle, One UI also blocks its toasts. The tile still works, and its colour and subtitle show the mode. To get the toasts and the auto-revert notification, allow notifications for DevToggle.
- `adb shell cmd statusbar click-tile …` does nothing on One UI, so you have to tap the tile by hand to test it.
- To check what the app changed, use `adb shell dumpsys settings | grep -A12 "name:development_settings_enabled pkg:app.devtoggle"`, which lists each change with a timestamp and the package that made it.

## Caveats

- This hides Developer options. It does **not** hide root, an unlocked bootloader, a custom ROM, a failing Play Integrity verdict, emulator signs or hooking frameworks. Some banking apps check those too, and they will still refuse to run.
- An app that is already open may only check when it starts. Switch to Bank-safe first, then fully close the banking app and reopen it.
- Without root there is no way to keep Developer options on and hide them from particular apps. Any app can read these global settings. Root hiding modules (Magisk/LSPosed) are the only route to that.
- Some OEM skins (MIUI/HyperOS, some ColorOS builds) have their own "USB debugging (Security settings)" toggles that this app does not touch.
