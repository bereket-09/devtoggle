package app.devtoggle.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Dark = darkColorScheme(
    primary = Color(0xFFF59E0B),
    onPrimary = Color(0xFF1A1200),
    secondary = Color(0xFF22C55E),
    primaryContainer = Color(0xFF3A2A0A),
    onPrimaryContainer = Color(0xFFFCD9A0),
    secondaryContainer = Color(0xFF2A2F38),
    onSecondaryContainer = Color(0xFFE7E9EE),
    background = Color(0xFF0E1014),
    onBackground = Color(0xFFE7E9EE),
    surface = Color(0xFF0E1014),
    onSurface = Color(0xFFE7E9EE),
    surfaceVariant = Color(0xFF1C2028),
    onSurfaceVariant = Color(0xFF9BA1AC),
    surfaceContainerLow = Color(0xFF13161B),
    surfaceContainer = Color(0xFF171A20),
    surfaceContainerHigh = Color(0xFF1E222A),
    surfaceContainerHighest = Color(0xFF262B34),
    outline = Color(0xFF353B46),
    outlineVariant = Color(0xFF262B34),
)

private val Light = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    secondary = Color(0xFF15803D),
    primaryContainer = Color(0xFFFDEBC8),
    onPrimaryContainer = Color(0xFF4A2E00),
    secondaryContainer = Color(0xFFE6E8EC),
    onSecondaryContainer = Color(0xFF14161B),
    background = Color(0xFFF4F5F7),
    onBackground = Color(0xFF14161B),
    surface = Color(0xFFF4F5F7),
    onSurface = Color(0xFF14161B),
    surfaceVariant = Color(0xFFE9EBEF),
    onSurfaceVariant = Color(0xFF5E6470),
    surfaceContainerLow = Color(0xFFF9FAFB),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF0F1F4),
    surfaceContainerHighest = Color(0xFFE6E8EC),
    outline = Color(0xFFCDD1D8),
    outlineVariant = Color(0xFFE3E5EA),
)

private val Type = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp),
    )
}

/** Amber for Dev mode, green for Normal mode; a shade darker in light theme for contrast. */
@Composable
fun devColor() = if (isSystemInDarkTheme()) Color(0xFFF59E0B) else Color(0xFFD97706)

@Composable
fun normalColor() = if (isSystemInDarkTheme()) Color(0xFF22C55E) else Color(0xFF16A34A)

val OnAccent = Color(0xFF0B0D10)

val Mono = TextStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)

@Composable
fun DevToggleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Type,
        content = content,
    )
}
