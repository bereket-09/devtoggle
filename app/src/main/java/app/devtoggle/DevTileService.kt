package app.devtoggle

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import android.widget.Toast

/** Quick Settings tile: active = Dev mode, inactive = bank-safe. One tap flips it. */
class DevTileService : TileService() {

    override fun onStartListening() = render()

    private companion object { const val TAG = "DevToggle" }

    override fun onTileAdded() = render()

    override fun onClick() {
        if (!DevMode.hasPermission(this)) {
            openApp()
            return
        }
        DevMode.toggle(this)
        val dev = DevMode.isDev(this)
        Log.i(TAG, "tile click -> " + if (dev) "dev" else "bank-safe")
        Toast.makeText(this, if (dev) R.string.toast_dev else R.string.toast_safe, Toast.LENGTH_SHORT).show()
        render()
    }

    private fun render() {
        val tile = qsTile ?: return
        val granted = DevMode.hasPermission(this)
        val dev = DevMode.isDev(this)
        // Not STATE_UNAVAILABLE when ungranted: an unavailable tile ignores taps, and the
        // tap is what opens the app to show the grant command.
        tile.state = if (granted && dev) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = getString(
                when {
                    !granted -> R.string.tile_needs_grant
                    dev -> R.string.tile_sub_dev
                    Revert.pendingAt(this) > 0 -> R.string.tile_sub_safe_timed
                    else -> R.string.tile_sub_safe
                }
            )
        }
        tile.updateTile()
    }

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
}
