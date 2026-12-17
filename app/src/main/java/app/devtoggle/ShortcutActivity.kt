package app.devtoggle

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Bundle

/**
 * Runs the action of a launcher shortcut without showing UI. Feedback comes from the
 * status notification.
 *
 * LAUNCH_NORMAL is the reliable way to open an app that checks at startup: Normal mode first, then the app,
 * so even an app that checks the moment it starts sees Developer options off.
 */
class ShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!DevMode.hasPermission(this)) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        when (intent.action) {
            ACTION_NORMAL -> DevMode.goNormal(this)
            ACTION_NORMAL_TIMED -> Revert.normalFor(
                this,
                // Optional "minutes" extra (1–240) for custom shortcuts and scripts.
                intent.getIntExtra(EXTRA_MINUTES, Revert.DEFAULT_MINUTES).coerceIn(1, 240),
            )
            ACTION_DEV -> DevMode.goDev(this)
            ACTION_LAUNCH_NORMAL -> launchInNormal(intent.getStringExtra(EXTRA_PACKAGE))
            else -> DevMode.toggle(this)
        }
        finish()
    }

    private fun launchInNormal(pkg: String?) {
        val launch = pkg?.let { packageManager.getLaunchIntentForPackage(it) } ?: return
        if (DevMode.isDev(this)) {
            DevMode.goNormal(this, auto = true)
            // Without the watcher nothing would switch back; fall back to a timer.
            if (!Watch.shouldRun(this)) Revert.startTimer(this, Revert.DEFAULT_MINUTES)
        }
        startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    companion object {
        const val ACTION_TOGGLE = "app.devtoggle.shortcut.TOGGLE"
        const val ACTION_NORMAL = "app.devtoggle.shortcut.NORMAL"
        const val ACTION_NORMAL_TIMED = "app.devtoggle.shortcut.NORMAL_TIMED"
        const val EXTRA_MINUTES = "minutes"
        const val ACTION_DEV = "app.devtoggle.shortcut.DEV"
        const val ACTION_LAUNCH_NORMAL = "app.devtoggle.shortcut.LAUNCH_NORMAL"
        const val EXTRA_PACKAGE = "pkg"

        fun canPin(ctx: Context) = ctx.getSystemService(ShortcutManager::class.java).isRequestPinShortcutSupported

        /** Asks the launcher to pin "<App>" that switches to Normal mode first, then opens the app. */
        fun pinNormalLaunch(ctx: Context, pkg: String) {
            val pm = ctx.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            val label = pm.getApplicationLabel(info).toString()
            val d = pm.getApplicationIcon(info)
            val size = 192
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, size, size)
            d.draw(Canvas(bmp))
            val sc = ShortcutInfo.Builder(ctx, "normal:$pkg")
                .setShortLabel(label)
                .setLongLabel(ctx.getString(R.string.launch_normal_long, label))
                .setIcon(Icon.createWithBitmap(bmp))
                .setIntent(
                    Intent(ctx, ShortcutActivity::class.java)
                        .setAction(ACTION_LAUNCH_NORMAL)
                        .putExtra(EXTRA_PACKAGE, pkg)
                )
                .build()
            ctx.getSystemService(ShortcutManager::class.java).requestPinShortcut(sc, null)
        }
    }
}
