package app.devtoggle.ui

import app.devtoggle.DevMode

/** Everything the screens show, read fresh on every change. */
data class Snapshot(
    val granted: Boolean,
    val state: DevMode.State,
    val autoNormal: Boolean,
    val revertAt: Long,
    val notificationsOn: Boolean,
    val tileAdded: Boolean,
    val adbInUse: Boolean,
    val watchOn: Boolean,
    val watchApps: Set<String>,
    val usageAccess: Boolean,
    val graceMin: Int,
    val grantCommand: String,
    val usageCommand: String,
    val canAddTile: Boolean,
    val canPinWidget: Boolean,
    val canPinShortcut: Boolean,
)

/** What the screens can ask the activity to do. */
class Actions(
    val refresh: () -> Unit,
    val normal: () -> Unit,
    val dev: () -> Unit,
    val normalFor: (Int) -> Unit,
    val keepNormal: () -> Unit,
    val copy: (String) -> Unit,
    val share: (String) -> Unit,
    val allowNotifications: () -> Unit,
    val addTile: () -> Unit,
    val addWidget: () -> Unit,
    val openUsageAccess: () -> Unit,
    val setWatch: (Boolean) -> Unit,
    val setGrace: (Int) -> Unit,
    val openApps: () -> Unit,
    val closeApps: () -> Unit,
    val setApps: (Set<String>) -> Unit,
    val pinApp: (String) -> Unit,
)
