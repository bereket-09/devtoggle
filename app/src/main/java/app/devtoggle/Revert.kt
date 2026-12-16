package app.devtoggle

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.text.DateFormat
import java.util.Date

/**
 * "Bank-safe for N minutes, then back to Dev": an alarm plus an ongoing notification
 * with "Dev now" and "Stay bank-safe" actions.
 */
object Revert {
    const val DEFAULT_MINUTES = 10

    private const val PREFS = "devtoggle"
    private const val P_REVERT_AT = "revert_at"
    private const val CHANNEL = "revert"
    private const val NOTIF_ID = 1

    /** Goes bank-safe now and schedules the switch back to Dev. */
    fun bankSafeFor(ctx: Context, minutes: Int = DEFAULT_MINUTES): Boolean {
        if (!DevMode.goBankSafe(ctx)) return false
        val at = System.currentTimeMillis() + minutes * 60_000L
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(P_REVERT_AT, at).apply()
        schedule(ctx, at)
        return true
    }

    fun pendingAt(ctx: Context): Long =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(P_REVERT_AT, 0L)

    /** Re-arms the alarm after a reboot, or reverts at once if the time has passed. */
    fun restore(ctx: Context) {
        val at = pendingAt(ctx)
        if (at == 0L) return
        if (at <= System.currentTimeMillis()) DevMode.goDev(ctx) else schedule(ctx, at)
    }

    fun cancel(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(P_REVERT_AT).apply()
        ctx.getSystemService(AlarmManager::class.java).cancel(ActionReceiver.pending(ctx, ActionReceiver.ACTION_REVERT))
        ctx.getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
    }

    private fun schedule(ctx: Context, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = ActionReceiver.pending(ctx, ActionReceiver.ACTION_REVERT)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        notify(ctx, at)
    }

    private fun notify(ctx: Context, at: Long) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.channel_revert), NotificationManager.IMPORTANCE_LOW)
        )
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(at))
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(ctx.getString(R.string.notif_title))
            .setContentText(ctx.getString(R.string.notif_text, time))
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(
                Notification.Action.Builder(
                    null, ctx.getString(R.string.action_dev_now),
                    ActionReceiver.pending(ctx, ActionReceiver.ACTION_REVERT)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null, ctx.getString(R.string.action_stay_safe),
                    ActionReceiver.pending(ctx, ActionReceiver.ACTION_STAY_SAFE)
                ).build()
            )
            .build()
        nm.notify(NOTIF_ID, n)
    }
}
