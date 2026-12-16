package app.devtoggle

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {

    private lateinit var modeText: TextView
    private lateinit var detailText: TextView
    private lateinit var permText: TextView
    private lateinit var grantBox: View
    private lateinit var grantCmd: TextView
    private lateinit var adbWarn: TextView
    private lateinit var revertText: TextView
    private lateinit var btnSafe: Button
    private lateinit var btnSafeTimed: Button
    private lateinit var btnDev: Button

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        modeText = findViewById(R.id.mode)
        detailText = findViewById(R.id.detail)
        permText = findViewById(R.id.perm)
        grantBox = findViewById(R.id.grant_box)
        grantCmd = findViewById(R.id.grant_cmd)
        adbWarn = findViewById(R.id.adb_warn)
        revertText = findViewById(R.id.revert)
        btnSafe = findViewById(R.id.btn_safe)
        btnSafeTimed = findViewById(R.id.btn_safe_timed)
        btnDev = findViewById(R.id.btn_dev)

        grantCmd.text = DevMode.grantCommand(this)
        findViewById<Button>(R.id.btn_copy).setOnClickListener {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("adb grant", DevMode.grantCommand(this)))
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
        }
        btnSafe.setOnClickListener { confirmIfAdb { DevMode.goBankSafe(this); render() } }
        btnSafeTimed.setOnClickListener {
            confirmIfAdb {
                askNotificationPermission()
                Revert.bankSafeFor(this)
                render()
            }
        }
        btnDev.setOnClickListener { DevMode.goDev(this); render() }

        val addTile = findViewById<Button>(R.id.btn_add_tile)
        if (Build.VERSION.SDK_INT >= 33) {
            addTile.setOnClickListener {
                getSystemService(StatusBarManager::class.java).requestAddTileService(
                    ComponentName(this, DevTileService::class.java),
                    getString(R.string.tile_label),
                    Icon.createWithResource(this, R.drawable.ic_tile),
                    mainExecutor
                ) { }
            }
        } else {
            addTile.visibility = View.GONE
        }
    }

    override fun onResume() {
        super.onResume()
        val cr = contentResolver
        for (key in listOf(DevMode.KEY_DEV, DevMode.KEY_ADB, DevMode.KEY_ADB_WIFI)) {
            cr.registerContentObserver(Settings.Global.getUriFor(key), false, observer)
        }
        render()
    }

    override fun onPause() {
        contentResolver.unregisterContentObserver(observer)
        super.onPause()
    }

    private fun render() {
        val s = DevMode.state(this)
        val granted = DevMode.hasPermission(this)

        modeText.setText(if (s.dev) R.string.mode_dev else R.string.mode_safe)
        modeText.setTextColor(getColor(if (s.dev) R.color.dev else R.color.safe))
        detailText.text = getString(
            R.string.detail,
            onOff(s.dev), onOff(s.adb),
            if (Build.VERSION.SDK_INT >= 30) onOff(s.adbWifi) else getString(R.string.na)
        )

        permText.setText(if (granted) R.string.perm_ok else R.string.perm_missing)
        permText.setTextColor(getColor(if (granted) R.color.safe else R.color.warn))
        grantBox.visibility = if (granted) View.GONE else View.VISIBLE

        adbWarn.visibility = if (granted && DevMode.adbLikelyInUse(this)) View.VISIBLE else View.GONE

        val at = Revert.pendingAt(this)
        revertText.visibility = if (at > 0) View.VISIBLE else View.GONE
        if (at > 0) {
            revertText.text = getString(
                R.string.revert_pending,
                DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(at))
            )
        }

        btnSafe.isEnabled = granted && (s.dev || s.adb || s.adbWifi)
        btnSafeTimed.isEnabled = granted
        btnSafeTimed.text = getString(R.string.btn_safe_timed, Revert.DEFAULT_MINUTES)
        btnDev.isEnabled = granted && !(s.dev && s.adb)
    }

    /** Switching debugging off drops a live adb session; say so before doing it. */
    private fun confirmIfAdb(action: () -> Unit) {
        if (!DevMode.adbLikelyInUse(this)) {
            action(); return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.adb_confirm_title)
            .setMessage(R.string.adb_confirm_msg)
            .setPositiveButton(R.string.adb_confirm_go) { _, _ -> action() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        // The timer was armed before the user answered; re-arm it so the notification appears.
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) Revert.restore(this)
    }

    private fun onOff(b: Boolean) = getString(if (b) R.string.on else R.string.off)
}
