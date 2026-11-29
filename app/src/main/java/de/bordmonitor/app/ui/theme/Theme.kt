package de.bordmonitor.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Bernstein wie die Instrumentenbeleuchtung im E39. */
val Amber = Color(0xFFFF8A00)
val ColdBlue = Color(0xFF42A5F5)
val WarmGreen = Color(0xFF43A047)
val WarnRed = Color(0xFFE53935)
val Muted = Color(0xFF8A939E)

private val colors = darkColorScheme(
    primary = Amber,
    onPrimary = Color.Black,
    secondary = Color(0xFFFFB74D),
    onSecondary = Color.Black,
    // Markierung des aktiven Menüpunkts und getönte Buttons; sonst bliebe das Material-Standard-Lila.
    secondaryContainer = Color(0xFF3D2A12),
    onSecondaryContainer = Color(0xFFFFDDB8),
    primaryContainer = Color(0xFF4A2C00),
    onPrimaryContainer = Color(0xFFFFDDB8),
    background = Color(0xFF0B0D10),
    onBackground = Color(0xFFE8EAED),
    surface = Color(0xFF14181D),
    onSurface = Color(0xFFE8EAED),
    surfaceVariant = Color(0xFF1E242B),
    onSurfaceVariant = Color(0xFFB8C0C8),
    surfaceContainer = Color(0xFF14181D),
    error = WarnRed,
)

/** Immer dunkel: Das Display hängt im Auto, auch nachts. */
@Composable
fun BordmonitorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
