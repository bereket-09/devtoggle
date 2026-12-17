package app.devtoggle.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

fun drawableBitmap(d: Drawable?, px: Int): ImageBitmap? = d?.let {
    runCatching {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        it.setBounds(0, 0, px, px)
        it.draw(Canvas(bmp))
        bmp.asImageBitmap()
    }.getOrNull()
}

/** Ticked services are turned off in Normal mode; unticked ones are left alone. */
@Composable
fun A11yScreen(s: Snapshot, a: Actions) {
    BackHandler(onBack = a.closeA11y)
    val off = s.a11yTargets.size

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(a.closeA11y) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text("Accessibility services", style = MaterialTheme.typography.titleLarge)
                Text(
                    "$off of ${s.a11yServices.size} turned off in Normal mode",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            "Ticked services are turned off in Normal mode and back on in Dev mode. " +
                "Untick one to leave it on all the time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        if (s.a11yServices.isEmpty()) {
            Text(
                "No accessibility services are installed.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(20.dp),
            )
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(s.a11yServices, key = { it.component }) { svc ->
                val ticked = svc.component !in s.a11yKeep
                val toggle = {
                    a.setA11yKeep(if (ticked) s.a11yKeep + svc.component else s.a11yKeep - svc.component)
                }
                val icon = remember(svc.component) { drawableBitmap(svc.icon, 96) }
                val status = when {
                    svc.component in s.a11yHeld -> "Off until Dev mode"
                    svc.component in s.a11yEnabled -> "On now"
                    else -> "Off now"
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = toggle)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icon != null) Image(icon, null, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(svc.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val sub = if (svc.label == svc.appLabel || svc.appLabel == svc.pkg) status else "$status · ${svc.appLabel}"
                        Text(
                            sub, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Checkbox(
                        checked = ticked,
                        onCheckedChange = { toggle() },
                        colors = CheckboxDefaults.colors(checkedColor = normalColor(), checkmarkColor = OnAccent),
                    )
                }
            }
        }
    }
}
