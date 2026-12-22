package id.streakwick.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StreakWickDarkColors = darkColorScheme(
    primary = Wine600,
    onPrimary = Blush100,
    primaryContainer = Wine800,
    onPrimaryContainer = Blush100,
    secondary = Wine800,
    onSecondary = Blush100,
    tertiary = Rose300,
    onTertiary = Wine950,
    background = Wine950,
    onBackground = Blush100,
    surface = Wine900,
    onSurface = Blush100,
    surfaceVariant = Wine800,
    onSurfaceVariant = Rose300,
    outline = Wine400,
    outlineVariant = OutlineMuted,
    error = StatusBad,
    onError = Wine950,
)

@Composable
fun StreakWickTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StreakWickDarkColors,
        content = content,
    )
}
