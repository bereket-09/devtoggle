package app.devtoggle

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log

/**
 * Watches which app is on screen (Usage access, no accessibility service: many banking
 * apps refuse to run while an unknown accessibility service is on).
 *
 * - A watched app comes to the front while in Dev mode → Normal mode at once.
 * - No watched app on screen for [Watch.graceMinutes] → back to Dev, but only if the
 *   normal mode switch was automatic.
 *
 * Polls only while the screen is on.
 */
class WatchService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var usm: UsageStatsManager
    private var lastQuery = 0L
    private var foreground: String? = null
    private var previous: String? = null
    private var lastSeenWatched = 0L
    private var watched: Set<String> = emptySet()

    private val tick = object : Runnable {
        override fun run() {
            check()
            handler.postDelayed(this, POLL_MS)
        }
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            handler.removeCallbacks(tick)
            if (i.action == Intent.ACTION_SCREEN_ON) handler.post(tick)
        }
    }

    override fun onCreate() {
        super.onCreate()
        usm = getSystemService(UsageStatsManager::class.java)
        lastQuery = System.currentTimeMillis() - 10 * 60_000L
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Watch.setEnabled(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Watch.shouldRun(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        watched = Watch.apps(this)
        val n = notification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, n)
        }
        handler.removeCallbacks(tick)
        if (getSystemService(PowerManager::class.java).isInteractive) handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        unregisterReceiver(screen)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun check() {
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(lastQuery, now)
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) foreground = e.packageName
        }
        lastQuery = now

        val fg = foreground
        val arrived = fg != previous
        previous = fg
        if (fg != null && fg in watched) {
            lastSeenWatched = now
            // Only when the app comes to the front: switching back to Dev by hand
            // while it is open is respected.
            if (arrived && DevMode.isDev(this)) {
                Log.i(TAG, "$fg opened -> normal mode")
                DevMode.goNormal(this, auto = true)
            }
        } else if (DevMode.isAutoNormal(this) && !DevMode.isDev(this)) {
            if (lastSeenWatched == 0L) lastSeenWatched = now  // service (re)started while Normal
            if (now - lastSeenWatched >= Watch.graceMinutes(this) * 60_000L) {
                Log.i(TAG, "no watched app for ${Watch.graceMinutes(this)} min -> dev")
                DevMode.goDev(this)
            }
        }
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        // Android needs a notification for the service. Hidden by default: it goes to a
        // channel that is created blocked, so nothing shows and the watcher keeps running.
        val show = Watch.showNotice(this)
        val channel = if (show) CHANNEL else CHANNEL_HIDDEN
        nm.createNotificationChannel(
            if (show) {
                NotificationChannel(CHANNEL, getString(R.string.channel_watch), NotificationManager.IMPORTANCE_MIN)
            } else {
                NotificationChannel(CHANNEL_HIDDEN, getString(R.string.channel_watch_hidden), NotificationManager.IMPORTANCE_NONE)
            }.apply { setShowBadge(false) }
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, WatchService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_shield)
            .setColor(getColor(R.color.normal))
            .setContentTitle(getString(R.string.watch_title))
            .setContentText(resources.getQuantityString(R.plurals.watch_text, watched.size, watched.size))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.watch_stop), stop).build())
            .build()
    }

    companion object {
        private const val TAG = "DevToggle"
        private const val CHANNEL = "watch"
        private const val CHANNEL_HIDDEN = "watch_hidden"
        private const val ID = 3
        private const val POLL_MS = 500L
        const val ACTION_STOP = "app.devtoggle.watch.STOP"
    }
}
