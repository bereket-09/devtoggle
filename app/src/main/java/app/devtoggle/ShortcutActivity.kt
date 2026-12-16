package app.devtoggle

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/** Runs the action of a launcher shortcut (long-press the app icon) without showing UI. */
class ShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!DevMode.hasPermission(this)) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        val msg = when (intent.action) {
            ACTION_BANK_SAFE -> { DevMode.goBankSafe(this); R.string.toast_safe }
            ACTION_BANK_SAFE_TIMED -> { Revert.bankSafeFor(this); R.string.toast_safe_timed }
            ACTION_DEV -> { DevMode.goDev(this); R.string.toast_dev }
            else -> { DevMode.toggle(this); if (DevMode.isDev(this)) R.string.toast_dev else R.string.toast_safe }
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        finish()
    }

    companion object {
        const val ACTION_TOGGLE = "app.devtoggle.shortcut.TOGGLE"
        const val ACTION_BANK_SAFE = "app.devtoggle.shortcut.BANK_SAFE"
        const val ACTION_BANK_SAFE_TIMED = "app.devtoggle.shortcut.BANK_SAFE_TIMED"
        const val ACTION_DEV = "app.devtoggle.shortcut.DEV"
    }
}
