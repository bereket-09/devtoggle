package app.devtoggle

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import java.text.DateFormat
import java.util.Date

/**
 * Tells the user what changed, as a notification (toasts from background apps are
 * unreliable, and One UI drops them when the app's notifications are off).
 *
 * - Normal mode: stays in the shade with a one-tap "Dev mode" action, plus the timer if one is set.
 * - Dev mode: pops up briefly and clears itself.
 */
object Status {
    private const val CHANNEL = "status"
    private const val ID_NORMAL = 1
    private const val ID_DEV = 2
    private const val DEV_TIMEOUT_MS = 5_000L

    fun enabled(ctx: Context): Boolean = nm(ctx).areNotificationsEnabled()

    fun post(ctx: Context) {
        val nm = nm(ctx)
        if (!nm.areNotificationsEnabled() || !DevMode.hasPermission(ctx)) return
        ensureChannel(ctx)
        val dev = DevMode.isDev(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        if (dev) {
            nm.cancel(ID_NORMAL)
            val n = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_code)
                .setColor(ctx.getColor(R.color.dev))
                .setContentTitle(ctx.getString(R.string.status_dev_title))
                .setContentText(ctx.getString(R.string.status_dev_text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setTimeoutAfter(DEV_TIMEOUT_MS)
                .addAction(action(ctx, R.string.action_normal, ActionReceiver.ACTION_NORMAL))
                .build()
            nm.notify(ID_DEV, n)
        } else {
            nm.cancel(ID_DEV)
            val at = Revert.pendingAt(ctx)
            val text = if (at > 0) ctx.getString(R.string.status_normal_text_timed, time(at))
            else ctx.getString(R.string.status_normal_text)
            val b = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_shield)
                .setColor(ctx.getColor(R.color.normal))
                .setContentTitle(ctx.getString(R.string.status_normal_title))
                .setContentText(text)
                .setContentIntent(open)
                .setOnlyAlertOnce(true)  // timer updates don't pop up again
                .addAction(action(ctx, R.string.action_dev_now, ActionReceiver.ACTION_REVERT))
            if (at > 0) {
                b.setWhen(at).setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true)
                b.addAction(action(ctx, R.string.action_stay_normal, ActionReceiver.ACTION_STAY_NORMAL))
            } else {
                b.addAction(action(ctx, R.string.action_dev_in_10, ActionReceiver.ACTION_TIMER))
            }
            nm.notify(ID_NORMAL, b.build())
        }
    }

    private fun action(ctx: Context, label: Int, act: String) =
        Notification.Action.Builder(null, ctx.getString(label), ActionReceiver.pending(ctx, act)).build()

    private fun ensureChannel(ctx: Context) {
        // High importance so the change pops up like a toast would, but silent.
        val ch = NotificationChannel(CHANNEL, ctx.getString(R.string.channel_status), NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(null, null as AudioAttributes?)
        ch.enableVibration(false)
        ch.setShowBadge(false)
        nm(ctx).createNotificationChannel(ch)
    }

    fun time(at: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(at))

    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)
}
