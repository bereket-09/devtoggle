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

    private const val PREFS = "devtoggle"
    private const val P_SAVED_ADB = "saved_adb"
    private const val P_SAVED_ADB_WIFI = "saved_adb_wifi"

    data class State(val dev: Boolean, val adb: Boolean, val adbWifi: Boolean)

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
        )
    }

    fun isDev(ctx: Context) = state(ctx).dev

    /**
     * Dev options OFF, USB and wireless debugging OFF. Remembers which debugging
     * flags were on so [goDev] can put them back.
     * Returns false if the permission is missing.
     */
    fun goBankSafe(ctx: Context): Boolean {
        if (!hasPermission(ctx)) return false
        val now = state(ctx)
        // Only remember flags while we are in Dev mode; a second bank-safe tap must not
        // overwrite the remembered "on" flags with the current "off" ones.
        if (now.dev || now.adb || now.adbWifi) {
            prefs(ctx).edit()
                .putBoolean(P_SAVED_ADB, now.adb)
                .putBoolean(P_SAVED_ADB_WIFI, now.adbWifi)
                .apply()
        }
        val cr = ctx.contentResolver
        // Debugging first, then the master switch, as Settings does.
        if (Build.VERSION.SDK_INT >= 30) Settings.Global.putInt(cr, KEY_ADB_WIFI, 0)
        Settings.Global.putInt(cr, KEY_ADB, 0)
        Settings.Global.putInt(cr, KEY_DEV, 0)
        refreshSurfaces(ctx)
        return true
    }

    /**
     * Dev options ON, USB debugging ON, wireless debugging back to what it was
     * before the last bank-safe switch.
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
        Revert.cancel(ctx)
        refreshSurfaces(ctx)
        return true
    }

    fun toggle(ctx: Context): Boolean = if (isDev(ctx)) goBankSafe(ctx) else goDev(ctx)

    /**
     * True when switching to bank-safe would cut an adb session that may be in use:
     * debugging is on and the phone is on USB, or wireless debugging is on.
     */
    fun adbLikelyInUse(ctx: Context): Boolean {
        val s = state(ctx)
        if (s.adbWifi) return true
        if (!s.adb) return false
        val battery = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return plugged == BatteryManager.BATTERY_PLUGGED_USB
    }

    fun refreshSurfaces(ctx: Context) {
        TileService.requestListeningState(ctx, ComponentName(ctx, DevTileService::class.java))
        ToggleWidget.updateAll(ctx)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
