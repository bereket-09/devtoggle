package app.devtoggle

import android.Manifest
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.devtoggle.ui.A11yScreen
import app.devtoggle.ui.Actions
import app.devtoggle.ui.AppsScreen
import app.devtoggle.ui.DevToggleTheme
import app.devtoggle.ui.MainScreen
import app.devtoggle.ui.SetupScreen
import app.devtoggle.ui.Snapshot

class MainActivity : ComponentActivity() {

    private var snapshot by mutableStateOf<Snapshot?>(null)
    private var showApps by mutableStateOf(false)
    private var showA11y by mutableStateOf(false)

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) Status.post(this)
        refresh()
    }

    private val actions by lazy {
        Actions(
            refresh = ::refresh,
            normal = { DevMode.goNormal(this); refresh() },
            dev = { DevMode.goDev(this); refresh() },
            normalFor = { Revert.normalFor(this, it); refresh() },
            keepNormal = { Revert.cancel(this); DevMode.refreshSurfaces(this); refresh() },
            copy = { text ->
                getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("adb command", text))
            },
            share = { text ->
                startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                        null,
                    )
                )
            },
            allowNotifications = ::allowNotifications,
            addTile = ::addTile,
            addWidget = {
                getSystemService(AppWidgetManager::class.java)
                    .requestPinAppWidget(ComponentName(this, ToggleWidget::class.java), null, null)
            },
            openUsageAccess = ::openUsageAccess,
            setWatch = { Watch.setEnabled(this, it); refresh() },
            setGrace = { Watch.setGraceMinutes(this, it); refresh() },
            openWatchNotice = { startActivity(Watch.noticeSettings(this)) },
            openApps = { showApps = true },
            closeApps = { showApps = false; refresh() },
            setApps = { apps ->
                Watch.setApps(this, apps)
                // Choosing the first app turns Auto-switch on; that is why they are here.
                if (apps.isNotEmpty() && !Watch.enabled(this)) Watch.setEnabled(this, true)
                refresh()
            },
            pinApp = { ShortcutActivity.pinNormalLaunch(this, it) },
            setA11y = { A11y.setOn(this, it); refresh() },
            openA11y = { showA11y = true },
            closeA11y = { showA11y = false; refresh() },
            setA11yKeep = { A11y.setKeep(this, it); refresh() },
            setStayAwake = { DevMode.setStayAwake(this, it); refresh() },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        refresh()
        setContent {
            DevToggleTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val s = snapshot ?: return@Surface
                    when {
                        !s.granted -> SetupScreen(s, actions)
                        showApps -> AppsScreen(s, actions)
                        showA11y -> A11yScreen(s, actions)
                        else -> MainScreen(s, actions)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        for (key in listOf(DevMode.KEY_DEV, DevMode.KEY_ADB, DevMode.KEY_ADB_WIFI, DevMode.KEY_STAY_AWAKE)) {
            contentResolver.registerContentObserver(Settings.Global.getUriFor(key), false, observer)
        }
        // Accessibility services turned on or off in Settings
        contentResolver.registerContentObserver(Settings.Secure.getUriFor(A11y.KEY_SERVICES), false, observer)
        Watch.sync(this)  // Usage access may have just been granted in Settings
        refresh()
    }

    override fun onPause() {
        contentResolver.unregisterContentObserver(observer)
        super.onPause()
    }

    private fun refresh() {
        snapshot = Snapshot(
            granted = DevMode.hasPermission(this),
            state = DevMode.state(this),
            autoNormal = DevMode.isAutoNormal(this),
            revertAt = Revert.pendingAt(this),
            notificationsOn = Status.enabled(this),
            tileAdded = getSharedPreferences("devtoggle", MODE_PRIVATE)
                .getBoolean(DevTileService.P_TILE_ADDED, false),
            adbInUse = DevMode.adbLikelyInUse(this),
            watchOn = Watch.enabled(this),
            watchApps = Watch.apps(this),
            usageAccess = Watch.hasUsageAccess(this),
            graceMin = Watch.graceMinutes(this),
            watchNotice = Watch.noticeShown(this),
            grantCommand = DevMode.grantCommand(this),
            usageCommand = Watch.usageGrantCommand(this),
            canAddTile = Build.VERSION.SDK_INT >= 33,
            canPinWidget = getSystemService(AppWidgetManager::class.java).isRequestPinAppWidgetSupported,
            canPinShortcut = ShortcutActivity.canPin(this),
            a11yOn = A11y.isOn(this),
            a11yServices = A11y.installed(this),
            a11yEnabled = A11y.enabled(this),
            a11yKeep = A11y.keep(this),
            a11yHeld = A11y.held(this),
        )
    }

    private fun allowNotifications() {
        val prefs = getSharedPreferences("devtoggle", MODE_PRIVATE)
        val asked = prefs.getBoolean("asked_notifications", false)
        if (Build.VERSION.SDK_INT >= 33 && !asked &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            prefs.edit().putBoolean("asked_notifications", true).apply()
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Asked before (or turned off by hand): only Settings can turn them back on.
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
    }

    private fun addTile() {
        if (Build.VERSION.SDK_INT < 33) return
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, DevTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_code),
            mainExecutor,
        ) { refresh() }
    }

    private fun openUsageAccess() {
        val withPkg = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName"))
        try {
            startActivity(withPkg)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }
}
