package app.devtoggle

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.TileService

/**
 * Reads and writes the three Settings.Global keys behind Developer options.
 *
 * Writing the keys directly (instead of using the switch in Settings) leaves every
 * individual developer option as it was, so turning Dev mode back on restores them all.
 */
object DevMode {
    const val KEY_DEV = "development_settings_enabled"   // Settings.Global.DEVELOPMENT_SETTINGS_ENABLED
    const val KEY_ADB = "adb_enabled"                    // Settings.Global.ADB_ENABLED
    const val KEY_ADB_WIFI = "adb_wifi_enabled"          // Android 11+, hidden constant
    const val KEY_STAY_AWAKE = "stay_on_while_plugged_in" // Settings.Global.STAY_ON_WHILE_PLUGGED_IN

    private const val STAY_AWAKE_PLUGGED =
        BatteryManager.BATTERY_PLUGGED_AC or
            BatteryManager.BATTERY_PLUGGED_USB or
            BatteryManager.BATTERY_PLUGGED_WIRELESS

    private const val PREFS = "devtoggle"
    private const val P_SAVED_ADB = "saved_adb"
    private const val P_SAVED_ADB_WIFI = "saved_adb_wifi"
    private const val P_AUTO_NORMAL = "auto_normal"

    data class State(val dev: Boolean, val adb: Boolean, val adbWifi: Boolean, val stayAwake: Boolean)

    fun hasPermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun grantCommand(ctx: Context): String =
        "adb shell pm grant ${ctx.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}"

    fun state(ctx: Context): State {
        val cr = ctx.contentResolver
        return State(
            dev = Settings.Global.getInt(cr, KEY_DEV, 0) == 1,
            adb = Settings.Global.getInt(cr, KEY_ADB, 0) == 1,
            adbWifi = Build.VERSION.SDK_INT >= 30 && Settings.Global.getInt(cr, KEY_ADB_WIFI, 0) == 1,
            stayAwake = Settings.Global.getInt(cr, KEY_STAY_AWAKE, 0) != 0,
        )
    }

    /** Turn Android's "Stay awake" developer option on or off (keeps screen on while charging). */
    fun setStayAwake(ctx: Context, on: Boolean): Boolean {
        if (!hasPermission(ctx)) return false
        Settings.Global.putInt(ctx.contentResolver, KEY_STAY_AWAKE, if (on) STAY_AWAKE_PLUGGED else 0)
        return true
    }

    fun isDev(ctx: Context) = state(ctx).dev

    /**
     * True while normal mode was switched on automatically (by the app watcher or a
     * Normal-mode app shortcut), so the watcher may switch back to Dev by itself.
     * A manual normal mode is never undone automatically.
     */
    fun isAutoNormal(ctx: Context) = prefs(ctx).getBoolean(P_AUTO_NORMAL, false)

    /**
     * Dev options OFF, USB and wireless debugging OFF, accessibility services OFF
     * (see [A11y]). Remembers which debugging
     * flags were on so [goDev] can put them back.
     * Returns false if the permission is missing.
     */
    fun goNormal(ctx: Context, auto: Boolean = false): Boolean {
        if (!hasPermission(ctx)) return false
        val now = state(ctx)
        val p = prefs(ctx).edit()
        // Only remember flags while we are in Dev mode; a second normal mode tap must not
        // overwrite the remembered "on" flags with the current "off" ones.
        if (now.dev || now.adb || now.adbWifi) {
            p.putBoolean(P_SAVED_ADB, now.adb).putBoolean(P_SAVED_ADB_WIFI, now.adbWifi)
        }
        // Already Normal by hand: an automatic switch must not make it "auto".
        val wasManualNormal = !now.dev && !isAutoNormal(ctx)
        p.putBoolean(P_AUTO_NORMAL, auto && !wasManualNormal).apply()
        val cr = ctx.contentResolver
        // Debugging first, then the master switch, as Settings does.
        if (Build.VERSION.SDK_INT >= 30) Settings.Global.putInt(cr, KEY_ADB_WIFI, 0)
        Settings.Global.putInt(cr, KEY_ADB, 0)
        Settings.Global.putInt(cr, KEY_DEV, 0)
        A11y.turnOff(ctx)
        // Switching to Normal by hand means "stay there": drop any running timer
        // (normalFor starts its own timer right after this).
        if (!auto) Revert.cancel(ctx)
        refreshSurfaces(ctx)
        return true
    }

    /**
     * Dev options ON, USB debugging ON, wireless debugging back to what it was
     * before the last normal mode switch, accessibility services back on.
     */
    fun goDev(ctx: Context): Boolean {
        if (!hasPermission(ctx)) return false
        val p = prefs(ctx)
        val cr = ctx.contentResolver
        Settings.Global.putInt(cr, KEY_DEV, 1)
        Settings.Global.putInt(cr, KEY_ADB, 1)
        if (Build.VERSION.SDK_INT >= 30 && p.getBoolean(P_SAVED_ADB_WIFI, false)) {
            Settings.Global.putInt(cr, KEY_ADB_WIFI, 1)
        }
        A11y.restore(ctx)
        p.edit().putBoolean(P_AUTO_NORMAL, false).apply()
        Revert.cancel(ctx)
        refreshSurfaces(ctx)
        return true
    }

    fun toggle(ctx: Context): Boolean = if (isDev(ctx)) goNormal(ctx) else goDev(ctx)

    /**
     * True when switching to normal mode would cut an adb session that may be in use:
     * debugging is on and the phone is on USB, or wireless debugging is on.
     */
    fun adbLikelyInUse(ctx: Context): Boolean {
        val s = state(ctx)
        if (s.adbWifi) return true
        if (!s.adb) return false
        // Sticky USB_STATE broadcast: "connected" and "adb" say a computer has an adb link.
        val usb = ctx.registerReceiver(null, IntentFilter("android.hardware.usb.action.USB_STATE"))
        if (usb != null) return usb.getBooleanExtra("connected", false) && usb.getBooleanExtra("adb", false)
        // Fallback: on USB power from a computer.
        val battery = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return plugged == BatteryManager.BATTERY_PLUGGED_USB
    }

    /** Tile, widget, status notification and the watcher's notification. */
    fun refreshSurfaces(ctx: Context) {
        TileService.requestListeningState(ctx, ComponentName(ctx, DevTileService::class.java))
        ToggleWidget.updateAll(ctx)
        Status.post(ctx)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
