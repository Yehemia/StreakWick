package id.streakwick.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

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

@Immutable
data class StreakWickExtendedColors(
    val wine950: Color = Wine950,
    val wine900: Color = Wine900,
    val wine850: Color = Wine850,
    val wine800: Color = Wine800,
    val wine600: Color = Wine600,
    val wine400: Color = Wine400,
    val rose300: Color = Rose300,
    val blush100: Color = Blush100,
    val outlineMuted: Color = OutlineMuted,
    val highlightEdge: Color = HighlightEdge,
    val shadowDeep: Color = ShadowDeep,
    val statusOk: Color = StatusOk,
    val statusWarn: Color = StatusWarn,
    val statusBad: Color = StatusBad,
)

val LocalStreakWickColors = staticCompositionLocalOf { StreakWickExtendedColors() }
val LocalStreakWickTextStyles = staticCompositionLocalOf { StreakWickTextStyles() }
val LocalReducedMotion = staticCompositionLocalOf { false }

object StreakTheme {
    val colors: StreakWickExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalStreakWickColors.current

    val text: StreakWickTextStyles
        @Composable
        @ReadOnlyComposable
        get() = LocalStreakWickTextStyles.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current
}

/**
 * Fixed dark wine theme (approved override in DESIGN.md section 1: no light mode toggle).
 */
@Composable
fun StreakWickTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { context.isReducedMotionEnabled() }
    val extendedColors = remember { StreakWickExtendedColors() }
    val textStyles = remember { StreakWickTextStyles() }

    CompositionLocalProvider(
        LocalStreakWickColors provides extendedColors,
        LocalStreakWickTextStyles provides textStyles,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = StreakWickDarkColors,
            typography = StreakWickTypography,
            content = content,
        )
    }
}
