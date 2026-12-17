package app.devtoggle

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

/**
 * Quick Settings tile. Lit with a </> icon in Dev mode, dim with a shield in Normal mode.
 * One tap flips it; long-press opens the app. Feedback is the status notification.
 */
class DevTileService : TileService() {

    override fun onStartListening() {
        markAdded(true)
        render()
    }

    override fun onTileAdded() {
        markAdded(true)
        render()
    }

    override fun onTileRemoved() = markAdded(false)

    override fun onClick() {
        if (!DevMode.hasPermission(this)) {
            openApp()
            return
        }
        // Turning USB debugging back on from a locked phone would let anyone holding it
        // plug in a computer; ask for the unlock first. Going to Normal needs no unlock.
        if (!DevMode.isDev(this) && isLocked) {
            unlockAndRun { switchNow() }
            return
        }
        switchNow()
    }

    private fun switchNow() {
        DevMode.toggle(this)
        Log.i(TAG, "tile click -> " + if (DevMode.isDev(this)) "dev" else "normal mode")
        render()
    }

    private fun render() {
        val tile = qsTile ?: return
        val granted = DevMode.hasPermission(this)
        val dev = DevMode.isDev(this)
        // Not STATE_UNAVAILABLE when ungranted: an unavailable tile ignores taps, and the
        // tap is what opens the app to show the setup steps.
        tile.state = if (granted && dev) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, if (dev) R.drawable.ic_code else R.drawable.ic_shield)
        tile.label = getString(if (dev) R.string.tile_label_dev else R.string.tile_label_normal)
        val sub = getString(
            when {
                !granted -> R.string.tile_needs_grant
                dev -> R.string.tile_sub_dev
                Revert.pendingAt(this) > 0 -> R.string.tile_sub_normal_timed
                DevMode.isAutoNormal(this) -> R.string.tile_sub_normal_auto
                else -> R.string.tile_sub_normal
            }
        )
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = sub
        if (Build.VERSION.SDK_INT >= 30) tile.stateDescription = sub
        tile.updateTile()
        Log.d(TAG, "tile render: " + if (dev) "dev" else "normal")
    }

    private fun markAdded(added: Boolean) =
        getSharedPreferences("devtoggle", MODE_PRIVATE).edit().putBoolean(P_TILE_ADDED, added).apply()

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        private const val TAG = "DevToggle"
        const val P_TILE_ADDED = "tile_added"
    }
}
