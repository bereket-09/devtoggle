@file:OptIn(ExperimentalMaterial3Api::class)

package app.devtoggle.ui

import android.os.Build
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

@Composable
fun MainScreen(s: Snapshot, a: Actions) {
    // Switching debugging off drops a live adb session: ask first.
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val guard: (() -> Unit) -> Unit = { act -> if (s.adbInUse) pending = act else act() }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Header()
        Hero(s, onSwitch = { if (s.state.dev) guard(a.normal) else a.dev() })
        Debugging(s)
        if (s.revertAt > 0) TimerRunning(s.revertAt, a) else TimerCard(a, guard)
        AutoCard(s, a)
        A11yCard(s, a)
        if (!s.tileAdded || !s.notificationsOn) Checklist(s, a)
        MoreWays(s, a)
        Footer()
        Spacer(Modifier.height(8.dp))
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
private fun Hero(s: Snapshot, onSwitch: () -> Unit) {
    val dev = s.state.dev
    val accent by animateColorAsState(if (dev) devColor() else normalColor(), label = "accent")
    val other = if (dev) normalColor() else devColor()
    Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.20f), Color.Transparent)))) {
            Column(Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        painterResource(if (dev) R.drawable.ic_code else R.drawable.ic_shield),
                        accent, size = 56.dp, iconSize = 28.dp,
                        shape = RoundedCornerShape(18.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (dev) "Dev mode" else "Normal mode",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            if (dev) "Developer options on" else "Developer options off",
                            style = MaterialTheme.typography.bodyMedium, color = accent,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Switch(
                        checked = dev,
                        onCheckedChange = { onSwitch() },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = devColor(),
                            checkedThumbColor = Color.White,
                            uncheckedTrackColor = normalColor().copy(alpha = 0.25f),
                            uncheckedThumbColor = normalColor(),
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    when {
                        dev -> "Some apps refuse to open while Developer options are on. Switch to Normal mode first."
                        s.revertAt > 0 -> "Apps that check for Developer options should open. Dev mode comes back at ${Status.time(s.revertAt)}."
                        s.autoNormal -> "Switched by Auto-switch. Dev mode comes back a few minutes after you leave the app."
                        else -> "Your phone looks like a normal one to other apps. Your developer settings are kept for when you switch back."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AnimatedVisibility(dev && s.adbInUse) {
                    Column {
                        Spacer(Modifier.height(12.dp))
                        Notice(
                            rememberVector(Icons.Filled.Warning),
                            "adb is connected. Normal mode will disconnect it.",
                            devColor(),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onSwitch,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = other, contentColor = OnAccent),
                ) {
                    Icon(
                        painterResource(if (dev) R.drawable.ic_shield else R.drawable.ic_code),
                        null, Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (dev) "Switch to Normal mode" else "Switch to Dev mode",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun Debugging(s: Snapshot) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile(rememberVector(Icons.Filled.Build), "Developer\noptions", s.state.dev, Modifier.weight(1f))
        StatTile(painterResource(R.drawable.ic_usb), "USB\ndebugging", s.state.adb, Modifier.weight(1f))
        if (Build.VERSION.SDK_INT >= 30) {
            StatTile(painterResource(R.drawable.ic_wifi), "Wireless\ndebugging", s.state.adbWifi, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(icon: androidx.compose.ui.graphics.painter.Painter, label: String, on: Boolean, modifier: Modifier) {
    val c = if (on) devColor() else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(modifier, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, null, tint = c, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                label, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, minLines = 2,
            )
            Spacer(Modifier.height(6.dp))
            StatePill(on, devColor())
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
