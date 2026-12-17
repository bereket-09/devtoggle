package app.devtoggle.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberVector(v: ImageVector): Painter = rememberVectorPainter(v)

fun appIcon(ctx: Context, pkg: String, px: Int): ImageBitmap? = try {
    val d = ctx.packageManager.getApplicationIcon(pkg)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    d.setBounds(0, 0, px, px)
    d.draw(Canvas(bmp))
    bmp.asImageBitmap()
} catch (e: Exception) {
    null
}

private class AppEntry(val pkg: String, val label: String, val icon: ImageBitmap?, val suggested: Boolean)

/** Names that usually mean money. Suggested apps are listed first. */
private val MONEY = Regex(
    "bank|pay|wallet|money|finance|cash|card|credit|loan|invest|trade|broker|crypto|birr|" +
        "mpesa|m-pesa|cbe|awash|dashen|abyssinia|coop|amole|chapa|revolut|wise|paypal|venmo",
    RegexOption.IGNORE_CASE,
)

private fun entry(ctx: Context, pkg: String): AppEntry? = try {
    val pm = ctx.packageManager
    val label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    AppEntry(pkg, label, appIcon(ctx, pkg, 96), MONEY.containsMatchIn(label) || MONEY.containsMatchIn(pkg))
} catch (e: Exception) {
    null  // uninstalled since it was chosen
}

private fun loadApps(ctx: Context, have: List<AppEntry>): List<AppEntry> {
    val known = have.associateBy { it.pkg }
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return ctx.packageManager.queryIntentActivities(launcher, 0)
        .map { it.activityInfo.packageName }
        .distinct()
        .filter { it != ctx.packageName }
        .mapNotNull { known[it] ?: entry(ctx, it) }
        .sortedBy { it.label.lowercase() }
}

/** Full list from the last visit, so the picker opens instantly the next time. */
private object AppCache {
    @Volatile var all: List<AppEntry>? = null
}

@Composable
fun AppsScreen(s: Snapshot, a: Actions) {
    BackHandler(onBack = a.closeApps)
    val ctx = LocalContext.current
    // Sections use the choice as it was when the screen opened, so a row doesn't jump
    // away from under your finger when you tick it.
    val initial = remember { s.watchApps }
    var apps by remember { mutableStateOf(AppCache.all) }
    var loadingRest by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        // Chosen apps first (a handful, quick), then every other app in the background.
        if (apps == null) {
            apps = withContext(Dispatchers.Default) {
                initial.mapNotNull { entry(ctx, it) }.sortedBy { it.label.lowercase() }
            }
        }
        val all = withContext(Dispatchers.Default) { loadApps(ctx, apps.orEmpty()) }
        AppCache.all = all
        apps = all
        loadingRest = false
    }
    val selected = s.watchApps

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(a.closeApps) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text("Auto-switch apps", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (selected.isEmpty()) "None chosen" else "${selected.size} chosen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )

        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val shown = list.filter {
            query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true)
        }
        val chosen = shown.filter { it.pkg in initial }
        val suggested = shown.filter { it.pkg !in initial && it.suggested }
        val rest = shown.filter { it.pkg !in initial && !it.suggested }
        val toggle: (String) -> Unit = { pkg ->
            a.setApps(if (pkg in selected) selected - pkg else selected + pkg)
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            section("Chosen", chosen, selected, s.canPinShortcut, toggle, a.pinApp)
            section("Suggested", suggested, selected, s.canPinShortcut, toggle, a.pinApp)
            section("All apps", rest, selected, s.canPinShortcut, toggle, a.pinApp)
            if (loadingRest && AppCache.all == null) {
                item(key = "loading") {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Loading your other apps…", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    entries: List<AppEntry>,
    selected: Set<String>,
    canPin: Boolean,
    toggle: (String) -> Unit,
    pin: (String) -> Unit,
) {
    if (entries.isEmpty()) return
    item(key = "h:$title") {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 6.dp),
        )
    }
    items(entries, key = { "$title:${it.pkg}" }) { app ->
        val on = app.pkg in selected
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable { toggle(app.pkg) }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (app.icon != null) Image(app.icon, null, Modifier.size(40.dp))
            else Spacer(Modifier.size(40.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    app.pkg, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (on && canPin) {
                TextButton({ pin(app.pkg) }) { Text("Shortcut") }
            }
            Checkbox(
                checked = on,
                onCheckedChange = { toggle(app.pkg) },
                colors = CheckboxDefaults.colors(checkedColor = normalColor(), checkmarkColor = OnAccent),
            )
        }
    }
    item(key = "s:$title") { Spacer(Modifier.height(4.dp)) }
}
