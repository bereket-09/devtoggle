package app.devtoggle

import android.app.AlarmManager
import android.content.Context
import android.os.Build

/** "Normal mode for N minutes, then back to Dev": a stored deadline plus an alarm. */
object Revert {
    const val DEFAULT_MINUTES = 10

    private const val PREFS = "devtoggle"
    private const val P_REVERT_AT = "revert_at"

    /** Switches to Normal mode now and schedules the switch back to Dev. */
    fun normalFor(ctx: Context, minutes: Int = DEFAULT_MINUTES): Boolean {
        if (!DevMode.goNormal(ctx)) return false
        startTimer(ctx, minutes)
        return true
    }

    /** Schedules the switch back to Dev without changing the current mode. */
    fun startTimer(ctx: Context, minutes: Int) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        prefs(ctx).edit().putLong(P_REVERT_AT, at).apply()
        schedule(ctx, at)
        DevMode.refreshSurfaces(ctx)
    }

    fun pendingAt(ctx: Context): Long = prefs(ctx).getLong(P_REVERT_AT, 0L)

    /** Re-arms the alarm after a reboot, or reverts at once if the time has passed. */
    fun restore(ctx: Context) {
        val at = pendingAt(ctx)
        if (at == 0L) return
        if (at <= System.currentTimeMillis()) DevMode.goDev(ctx)
        else { schedule(ctx, at); DevMode.refreshSurfaces(ctx) }
    }

    /** Drops the timer. Callers refresh the tile/widget/notification. */
    fun cancel(ctx: Context) {
        prefs(ctx).edit().remove(P_REVERT_AT).apply()
        ctx.getSystemService(AlarmManager::class.java).cancel(ActionReceiver.pending(ctx, ActionReceiver.ACTION_REVERT))
    }

    private fun schedule(ctx: Context, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = ActionReceiver.pending(ctx, ActionReceiver.ACTION_REVERT)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
