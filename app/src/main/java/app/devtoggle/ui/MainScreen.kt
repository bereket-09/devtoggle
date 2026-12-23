@file:OptIn(ExperimentalMaterial3Api::class)

package app.devtoggle.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.devtoggle.R
import app.devtoggle.Status
import kotlinx.coroutines.delay

private enum class Tab(val label: String) { Home("Home"), Auto("Automatic"), More("More") }

// Kept outside MainScreen so opening a picker and coming back returns to the same tab.
private val currentTab = mutableStateOf(Tab.Home)

@Composable
fun MainScreen(s: Snapshot, a: Actions) {
    // Switching debugging off drops a live adb session: ask first.
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val guard: (() -> Unit) -> Unit = { act -> if (s.adbInUse) pending = act else act() }
    var tab by currentTab
    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { BottomBar(tab, setupLeft = !s.tileAdded || !s.notificationsOn) { tab = it } },
    ) { inner ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "tab",
            modifier = Modifier.padding(inner),
        ) { t ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (t) {
                    Tab.Home -> {
                        Header()
                        Hero(s, onSwitch = { if (s.state.dev) guard(a.normal) else a.dev() })
                        RightNow(s)
                        if (s.revertAt > 0) TimerRunning(s.revertAt, a) else TimerCard(a, guard)
                    }
                    Tab.Auto -> {
                        PageTitle("Automatic", "Let DevToggle switch for you.")
                        AutoCard(s, a)
                        A11yCard(s, a)
                        StayAwakeCard(s, a)
                    }
                    Tab.More -> {
                        PageTitle("More", "Other ways to switch, and setup.")
                        if (!s.tileAdded || !s.notificationsOn) Checklist(s, a)
                        MoreWays(s, a)
                        About()
                        Footer()
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    pending?.let { act ->
        AlertDialog(
            onDismissRequest = { pending = null },
            icon = { Icon(Icons.Filled.Warning, null) },
            title = { Text("Drop the adb connection?") },
            text = {
                Text(
                    "Normal mode turns USB and wireless debugging off, so a running adb session, " +
                        "logcat or Android Studio deploy disconnects. When you switch back to Dev, " +
                        "unplug and replug the cable if adb doesn't return."
                )
            },
            confirmButton = { TextButton({ pending = null; act() }) { Text("Switch to Normal") } },
            dismissButton = { TextButton({ pending = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BottomBar(tab: Tab, setupLeft: Boolean, onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
        Tab.entries.forEach { t ->
            NavigationBarItem(
                selected = tab == t,
                onClick = { onSelect(t) },
                icon = {
                    val icon = @Composable {
                        when (t) {
                            Tab.Home -> Icon(Icons.Filled.Home, null)
                            Tab.Auto -> Icon(painterResource(R.drawable.ic_auto), null)
                            Tab.More -> Icon(Icons.Filled.Settings, null)
                        }
                    }
                    if (t == Tab.More && setupLeft) BadgedBox(badge = { Badge(containerColor = devColor()) }) { icon() }
                    else icon()
                },
                label = { Text(t.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun Header() {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppLogo(32.dp)
        Spacer(Modifier.width(10.dp))
        Text("DevToggle", style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun PageTitle(title: String, subtitle: String) {
    Column(Modifier.padding(start = 4.dp, top = 16.dp, bottom = 2.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Hero(s: Snapshot, onSwitch: () -> Unit) {
    val dev = s.state.dev
    val accent by animateColorAsState(if (dev) devColor() else normalColor(), tween(400), label = "accent")
    Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent)))) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (dev) "DEV MODE" else "NORMAL MODE",
                    style = MaterialTheme.typography.labelLarge, color = accent,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                )
                Spacer(Modifier.height(22.dp))
                ModeButton(dev, accent, onSwitch)
                Spacer(Modifier.height(22.dp))
                Text(
                    if (dev) "Developer options are on" else "Developer options are off",
                    style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        dev -> "Some apps refuse to open like this. Tap the button to switch to Normal mode."
                        s.revertAt > 0 -> "Apps that check should open now. Dev mode comes back at ${Status.time(s.revertAt)}."
                        s.autoNormal -> "Switched by Auto-switch. Dev mode comes back a few minutes after you leave the app."
                        else -> "Your phone looks like a normal one to other apps. Tap the button to bring Dev mode back."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                AnimatedVisibility(dev && s.adbInUse) {
                    Column {
                        Spacer(Modifier.height(14.dp))
                        Notice(
                            rememberVector(Icons.Filled.Warning),
                            "adb is connected. Normal mode will disconnect it.",
                            devColor(),
                        )
                    }
                }
            }
        }
    }
}

/** The big round switch: a breathing ring around the current mode's icon. */
@Composable
private fun ModeButton(dev: Boolean, accent: Color, onClick: () -> Unit) {
    val breathe by rememberInfiniteTransition(label = "ring").animateFloat(
        initialValue = 0.94f, targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "scale",
    )
    Box(Modifier.size(184.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(184.dp).graphicsLayer { scaleX = breathe; scaleY = breathe }
                .clip(CircleShape).background(accent.copy(alpha = 0.10f))
        )
        Box(Modifier.size(144.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)))
        Box(
            Modifier
                .size(108.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.78f))))
                .clickable(onClickLabel = if (dev) "Switch to Normal mode" else "Switch to Dev mode", onClick = onClick)
                .semantics { role = Role.Button },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(dev, label = "icon") { d ->
                Icon(
                    painterResource(if (d) R.drawable.ic_code else R.drawable.ic_shield),
                    contentDescription = if (d) "Dev mode. Tap to switch to Normal mode" else "Normal mode. Tap to switch to Dev mode",
                    tint = OnAccent, modifier = Modifier.size(46.dp),
                )
            }
        }
    }
}

@Composable
private fun RightNow(s: Snapshot) {
    SectionCard(title = "Right now") {
        StatusRow(rememberVector(Icons.Filled.Build), "Developer options", s.state.dev)
        StatusRow(painterResource(R.drawable.ic_usb), "USB debugging", s.state.adb)
        StatusRow(painterResource(R.drawable.ic_timer), "Stay awake", s.state.stayAwake)
        if (Build.VERSION.SDK_INT >= 30) {
            StatusRow(painterResource(R.drawable.ic_wifi), "Wireless debugging", s.state.adbWifi)
        }
        if (s.a11yServices.isNotEmpty()) {
            val n = s.a11yEnabled.size
            StatusRow(
                rememberVector(Icons.Filled.Face),
                if (n == 0) "Accessibility services" else if (n == 1) "Accessibility services (1)" else "Accessibility services ($n)",
                n > 0,
            )
        }
    }
}

@Composable
private fun StatusRow(icon: androidx.compose.ui.graphics.painter.Painter, label: String, on: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            icon, null, Modifier.size(20.dp),
            tint = if (on) devColor() else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(14.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        StatePill(on, devColor())
    }
}

@Composable
private fun About() {
    val ctx = LocalContext.current
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    }
    SectionCard(title = "About") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppLogo(40.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("DevToggle $version", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Open source. Report issues or read the code on GitHub.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton({
                runCatching {
                    ctx.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://github.com/bereket-09/devtoggle"),
                        )
                    )
                }
            }) { Text("GitHub") }
        }
    }
}

private val DURATIONS = listOf(5, 10, 30, 60)

@Composable
private fun TimerCard(a: Actions, guard: (() -> Unit) -> Unit) {
    var minutes by rememberSaveable { mutableStateOf(10) }
    SectionCard(
        title = "Normal mode for a while",
        subtitle = "Then back to Dev mode by itself.",
        trailing = { IconBadge(painterResource(R.drawable.ic_timer), normalColor()) },
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            DURATIONS.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = minutes == m,
                    onClick = { minutes = m },
                    shape = SegmentedButtonDefaults.itemShape(i, DURATIONS.size),
                    icon = {},
                ) { Text(if (m < 60) "$m min" else "1 h") }
            }
        }
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(
            onClick = { guard { a.normalFor(minutes) } },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(16.dp),
        ) { Text("Start") }
    }
}

@Composable
private fun TimerRunning(at: Long, a: Actions) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(at) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    val left = ((at - now) / 1000).coerceAtLeast(0)
    SectionCard(
        title = "Back to Dev at ${Status.time(at)}",
        subtitle = "in %d:%02d".format(left / 60, left % 60),
        trailing = { IconBadge(painterResource(R.drawable.ic_timer), normalColor()) },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(a.dev, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(16.dp)) {
                Text("Dev now")
            }
            OutlinedButton(a.keepNormal, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(16.dp)) {
                Text("Stay in Normal")
            }
        }
    }
}

private val GRACE = listOf(1, 2, 5, 10)

@Composable
private fun AutoCard(s: Snapshot, a: Actions) {
    val ctx = LocalContext.current
    val ready = s.usageAccess && s.watchApps.isNotEmpty()
    SectionCard(
        title = "Auto-switch for apps",
        subtitle = "Switches to Normal mode when one of your chosen apps opens, and back to Dev after you leave it.",
        trailing = {
            Switch(
                checked = s.watchOn && ready,
                onCheckedChange = { on ->
                    when {
                        on && !s.usageAccess -> a.openUsageAccess()
                        on && s.watchApps.isEmpty() -> a.openApps()
                        else -> a.setWatch(on)
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = normalColor(), checkedThumbColor = Color.White),
            )
        },
    ) {
        if (!s.usageAccess) {
            Notice(
                rememberVector(Icons.Filled.Info),
                "Needs Usage access to see which app is open.",
                devColor(),
            )
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(
                a.openUsageAccess, Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(16.dp),
            ) { Text("Allow Usage access") }
            Spacer(Modifier.height(6.dp))
            Text(
                "Or over adb:", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            CodeBlock(s.usageCommand)
            Spacer(Modifier.height(14.dp))
        }

        // Watched apps
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = a.openApps)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.watchApps.isEmpty()) {
                IconBadge(painterResource(R.drawable.ic_shield), normalColor())
                Spacer(Modifier.width(12.dp))
                Text("Choose apps", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            } else {
                val icons = remember(s.watchApps) { s.watchApps.take(4).mapNotNull { appIcon(ctx, it, 96) } }
                Box(Modifier.width((28 + 20 * (icons.size - 1)).dp)) {
                    icons.forEachIndexed { i, img ->
                        Image(
                            img, null,
                            Modifier
                                .offset(x = (20 * i).dp)
                                .size(28.dp)
                                .border(2.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                                .clip(CircleShape),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    if (s.watchApps.size == 1) "1 app" else "${s.watchApps.size} apps",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                )
            }
            Text("Edit", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "Back to Dev after leaving the app for", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            GRACE.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = s.graceMin == m,
                    onClick = { a.setGrace(m) },
                    shape = SegmentedButtonDefaults.itemShape(i, GRACE.size),
                    icon = {},
                ) { Text("$m min") }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Notification while watching", style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (s.watchNotice) "Android shows one for any app that runs in the background. " +
                        "Turn it off on the next screen; auto-switch keeps working."
                    else "Hidden. Auto-switch still works; switch modes from the tile, widget or round button.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = s.watchNotice,
                onCheckedChange = { a.openWatchNotice() },
                colors = SwitchDefaults.colors(checkedTrackColor = normalColor(), checkedThumbColor = Color.White),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "An app that checks the moment it starts can still notice. For those, add a shortcut " +
                "on the Edit screen: it switches to Normal mode first, then opens the app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun A11yCard(s: Snapshot, a: Actions) {
    val targets = s.a11yTargets
    SectionCard(
        title = "Accessibility services",
        subtitle = "Some banking apps also refuse to open while an accessibility service is on. " +
            "Normal mode turns them off, Dev mode turns them back on.",
        trailing = {
            Switch(
                checked = s.a11yOn,
                onCheckedChange = a.setA11y,
                colors = SwitchDefaults.colors(checkedTrackColor = normalColor(), checkedThumbColor = Color.White),
            )
        },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = a.openA11y)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icons = remember(targets.map { it.component }) {
                targets.take(4).mapNotNull { drawableBitmap(it.icon, 96) }
            }
            if (icons.isEmpty()) {
                IconBadge(painterResource(R.drawable.ic_shield), normalColor())
            } else {
                Box(Modifier.width((28 + 20 * (icons.size - 1)).dp)) {
                    icons.forEachIndexed { i, img ->
                        Image(
                            img, null,
                            Modifier
                                .offset(x = (20 * i).dp)
                                .size(28.dp)
                                .border(2.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                                .clip(CircleShape),
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                when {
                    s.a11yServices.isEmpty() -> "None installed"
                    targets.isEmpty() -> "All left on"
                    targets.size == s.a11yServices.size -> "All services (${targets.size})"
                    else -> "${targets.size} of ${s.a11yServices.size} services"
                },
                Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            )
            Text("Edit", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        if (s.a11yHeld.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                if (s.a11yHeld.size == 1) "1 service is off until Dev mode."
                else "${s.a11yHeld.size} services are off until Dev mode.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StayAwakeCard(s: Snapshot, a: Actions) {
    SectionCard(
        title = "Stay awake",
        subtitle = "Keep the screen on while charging.",
        trailing = {
            Switch(
                checked = s.state.stayAwake,
                onCheckedChange = a.setStayAwake,
                colors = SwitchDefaults.colors(checkedTrackColor = normalColor(), checkedThumbColor = Color.White),
            )
        },
    ) {}
}

@Composable
private fun Checklist(s: Snapshot, a: Actions) {
    SectionCard(title = "Finish setting up") {
        if (!s.tileAdded) {
            ListRow(
                painterResource(R.drawable.ic_tiles), "Quick Settings tile",
                if (s.canAddTile) "Switch with one tap from anywhere."
                else "Swipe down, tap edit (pencil), drag “Dev mode” in.",
                tint = devColor(),
                trailing = if (s.canAddTile) ({ TextButton(a.addTile) { Text("Add") } }) else null,
            )
        }
        if (!s.tileAdded && !s.notificationsOn) {
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (!s.notificationsOn) {
            ListRow(
                rememberVector(Icons.Filled.Notifications), "Notifications",
                "Shows each switch, with a one-tap way back.",
                tint = devColor(),
                trailing = { TextButton(a.allowNotifications) { Text("Allow") } },
            )
        }
    }
}

@Composable
private fun MoreWays(s: Snapshot, a: Actions) {
    SectionCard(title = "More ways to switch") {
        if (s.tileAdded) {
            ListRow(painterResource(R.drawable.ic_tiles), "Quick Settings tile", "Tap to switch. Long-press to open this screen.")
        }
        ListRow(
            rememberVector(Icons.Filled.Home), "Home-screen widget", "A one-tap DEV / NORMAL button.",
            trailing = if (s.canPinWidget) ({ TextButton(a.addWidget) { Text("Add") } }) else null,
        )
        ListRow(rememberVector(Icons.Filled.MoreVert), "App icon shortcuts", "Long-press the DevToggle icon.")
        ListRow(
            painterResource(R.drawable.ic_shield), "Normal-mode app shortcuts",
            "Opens an app with Normal mode already on.",
            trailing = { TextButton(a.openApps) { Text("Set up") } },
        )
    }
}

@Composable
private fun Footer() {
    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
        Icon(
            Icons.Filled.Info, null, Modifier.size(16.dp).padding(top = 2.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "DevToggle only switches Developer options and debugging. Apps that also check for root, " +
                "an unlocked bootloader or Play Integrity will still refuse.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
