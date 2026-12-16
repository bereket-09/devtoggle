package app.devtoggle

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** Handles widget taps, the revert alarm and notification actions. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE -> {
                if (!DevMode.hasPermission(ctx)) {
                    ctx.startActivity(
                        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    return
                }
                DevMode.toggle(ctx)
                Toast.makeText(
                    ctx,
                    if (DevMode.isDev(ctx)) R.string.toast_dev else R.string.toast_safe,
                    Toast.LENGTH_SHORT
                ).show()
            }
            ACTION_REVERT -> DevMode.goDev(ctx)  // also cancels the alarm + notification
            ACTION_STAY_SAFE -> {
                Revert.cancel(ctx)
                DevMode.refreshSurfaces(ctx)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "app.devtoggle.TOGGLE"
        const val ACTION_REVERT = "app.devtoggle.REVERT"
        const val ACTION_STAY_SAFE = "app.devtoggle.STAY_SAFE"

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
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Revert.restore(ctx)
    }
}
