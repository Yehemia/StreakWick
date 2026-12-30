package id.streakwick.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme
import id.streakwick.app.ui.theme.streakFocusRing
import id.streakwick.app.ui.theme.tactilePressed
import id.streakwick.app.ui.theme.tactileRaised

/**
 * Primary pill action button (DESIGN.md section 6):
 * 56dp min height, Wine600 tactile raised, 90ms press / 140ms release scale 0.98.
 */
@Composable
fun StreakPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val colors = StreakTheme.colors
    val reducedMotion = StreakTheme.reducedMotion
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val targetScale = if (enabled && pressed) 0.98f else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(
            durationMillis = when {
                reducedMotion -> 0
                pressed -> 90
                else -> 140
            },
        ),
        label = "primaryButtonScale",
    )

    val surfaceModifier = when {
        !enabled -> Modifier
            .clip(StreakDimens.PillShape)
            .background(colors.wine800)
        pressed -> Modifier.tactilePressed(
            shape = StreakDimens.PillShape,
            containerColor = colors.wine850,
        )
        else -> Modifier.tactileRaised(
            shape = StreakDimens.PillShape,
            containerColor = colors.wine600,
        )
    }

    val contentColor = if (enabled) colors.blush100 else colors.rose300

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .streakFocusRing(focused = focused, cornerRadius = 28.dp)
            .heightIn(min = 56.dp)
            .then(surfaceModifier)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = StreakDimens.Space24, vertical = StreakDimens.Space12),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                style = StreakTheme.text.bodyStrong,
                color = contentColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Secondary flat pill button (DESIGN.md section 6):
 * 48dp min height, transparent fill, 1dp border ([borderColor], default Wine400).
 */
@Composable
fun StreakSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = StreakTheme.colors.wine400,
    contentColor: Color = StreakTheme.colors.blush100,
    icon: ImageVector? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val effectiveBorder = if (enabled) borderColor else StreakTheme.colors.outlineMuted
    val effectiveContent = if (enabled) contentColor else StreakTheme.colors.rose300

    Box(
        modifier = modifier
            .streakFocusRing(focused = focused, cornerRadius = 24.dp)
            .heightIn(min = StreakDimens.MinTouchTarget)
            .clip(StreakDimens.PillShape)
            .border(BorderStroke(1.dp, effectiveBorder), StreakDimens.PillShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = StreakDimens.Space16, vertical = StreakDimens.Space12),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = effectiveContent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                style = StreakTheme.text.bodyStrong,
                color = effectiveContent,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun StreakTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = StreakTheme.colors.rose300,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .streakFocusRing(focused = focused, cornerRadius = StreakDimens.RadiusRow)
            .defaultMinSize(minWidth = StreakDimens.MinTouchTarget, minHeight = StreakDimens.MinTouchTarget)
            .clip(StreakDimens.RowShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = StreakDimens.Space8, vertical = StreakDimens.Space8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = StreakTheme.text.label,
            color = if (enabled) color else color.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun StreakFullWidthPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    StreakPrimaryButton(
        label = label,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        icon = icon,
    )
}
