package id.airnav.watch.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDeep = Color(0xFF0A0F1A)
val SurfaceCard = Color(0xFF131B2C)
val SurfaceElevated = Color(0xFF1B253B)
val BorderSubtle = Color(0xFF26334E)
val AccentSky = Color(0xFF38BDF8)
val AccentEmerald = Color(0xFF34D399)
val AccentAmber = Color(0xFFFBBF24)
val AccentRose = Color(0xFFFB7185)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val AirNavColorScheme = darkColorScheme(
    primary = AccentSky,
    onPrimary = Color(0xFF062133),
    secondary = AccentEmerald,
    onSecondary = Color(0xFF052B1E),
    background = BgDeep,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = AccentRose
)

@Composable
fun AirNavTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AirNavColorScheme,
        content = content
    )
}
