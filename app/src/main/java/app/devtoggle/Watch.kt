package app.devtoggle

import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings

/**
 * Auto-switch settings: which apps to watch, whether watching is on, and how long
 * after the last watched app leaves the screen to switch back to Dev.
 */
object Watch {
    private const val PREFS = "watch"
    private const val P_ENABLED = "enabled"
    private const val P_APPS = "apps"
    private const val P_GRACE = "grace_min"
    const val DEFAULT_GRACE_MIN = 2

    fun apps(ctx: Context): Set<String> = prefs(ctx).getStringSet(P_APPS, emptySet())!!.toSet()

    fun setApps(ctx: Context, apps: Set<String>) {
        prefs(ctx).edit().putStringSet(P_APPS, apps).apply()
        sync(ctx)
    }

    fun enabled(ctx: Context) = prefs(ctx).getBoolean(P_ENABLED, false)

    fun setEnabled(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean(P_ENABLED, on).apply()
        sync(ctx)
    }

    fun graceMinutes(ctx: Context) = prefs(ctx).getInt(P_GRACE, DEFAULT_GRACE_MIN)

    fun setGraceMinutes(ctx: Context, min: Int) = prefs(ctx).edit().putInt(P_GRACE, min).apply()

    const val CHANNEL = "watch"

    /**
     * Whether the "Auto-switch is on" notification shows. Android forces a foreground
     * service's notification to at least low importance, so the app cannot hide it;
     * only the user can, by turning the channel off in Settings (the watcher keeps running).
     */
    fun noticeShown(ctx: Context): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return false
        val ch = nm.getNotificationChannel(CHANNEL) ?: return true
        return ch.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Opens the system screen where the user can turn that notification off or on. */
    fun noticeSettings(ctx: Context) =
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)

    /** Usage access: lets the watcher see which app is on screen. */
    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageGrantCommand(ctx: Context) = "adb shell appops set ${ctx.packageName} GET_USAGE_STATS allow"

    /** True when the watcher should be running right now. */
    fun shouldRun(ctx: Context) =
        enabled(ctx) && apps(ctx).isNotEmpty() && hasUsageAccess(ctx) && DevMode.hasPermission(ctx)

    /** Starts or stops the watcher service to match the settings. */
    fun sync(ctx: Context) {
        val i = Intent(ctx, WatchService::class.java)
        if (shouldRun(ctx)) ctx.startForegroundService(i) else ctx.stopService(i)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
