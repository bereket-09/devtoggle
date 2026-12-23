package app.devtoggle.ui

import app.devtoggle.A11y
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
    val watchNotice: Boolean,
    val grantCommand: String,
    val usageCommand: String,
    val canAddTile: Boolean,
    val canPinWidget: Boolean,
    val canPinShortcut: Boolean,
    val a11yOn: Boolean,
    val a11yServices: List<A11y.Svc>,
    val a11yEnabled: Set<String>,
    val a11yKeep: Set<String>,
    val a11yHeld: Set<String>,
) {
    /** Services Normal mode turns off (installed, not kept). */
    val a11yTargets get() = a11yServices.filter { it.component !in a11yKeep }
}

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
    val openWatchNotice: () -> Unit,
    val openApps: () -> Unit,
    val closeApps: () -> Unit,
    val setApps: (Set<String>) -> Unit,
    val pinApp: (String) -> Unit,
    val setA11y: (Boolean) -> Unit,
    val openA11y: () -> Unit,
    val closeA11y: () -> Unit,
    val setA11yKeep: (Set<String>) -> Unit,
    val setStayAwake: (Boolean) -> Unit,
)
