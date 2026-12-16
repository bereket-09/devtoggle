package app.devtoggle

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles widget taps, the revert alarm and notification actions. Feedback comes from [Status]. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (!DevMode.hasPermission(ctx)) {
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        when (intent.action) {
            ACTION_TOGGLE -> DevMode.toggle(ctx)
            ACTION_NORMAL -> DevMode.goNormal(ctx)
            ACTION_REVERT -> DevMode.goDev(ctx)  // also clears the timer
            ACTION_TIMER -> Revert.startTimer(ctx, Revert.DEFAULT_MINUTES)
            ACTION_STAY_NORMAL -> {
                Revert.cancel(ctx)
                DevMode.refreshSurfaces(ctx)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "app.devtoggle.TOGGLE"
        const val ACTION_NORMAL = "app.devtoggle.NORMAL"
        const val ACTION_REVERT = "app.devtoggle.REVERT"
        const val ACTION_TIMER = "app.devtoggle.TIMER"
        const val ACTION_STAY_NORMAL = "app.devtoggle.STAY_NORMAL"

        fun pending(ctx: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            ctx,
            action.hashCode(),
            Intent(ctx, ActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}

/** Alarms do not survive a reboot; re-arm a pending auto-revert. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Revert.restore(ctx)
            Watch.sync(ctx)
        }
    }
}
