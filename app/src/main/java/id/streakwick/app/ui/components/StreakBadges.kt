package id.streakwick.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.streakwick.app.R
import id.streakwick.app.data.domain.TargetHealthLevel
import id.streakwick.app.data.domain.TargetType
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme

@Composable
fun TargetTypeBadge(
    type: TargetType,
    modifier: Modifier = Modifier,
) {
    val label = when (type) {
        TargetType.DM -> stringResource(R.string.badge_dm)
        TargetType.GROUP -> stringResource(R.string.badge_group)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(StreakTheme.colors.wine800)
            .padding(horizontal = StreakDimens.Space8, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = StreakTheme.text.caption,
            color = StreakTheme.colors.blush100,
        )
    }
}

/**
 * Semantic status indicator pairing icon + text + color (DESIGN.md sections 2.3 & 6).
 */
@Composable
fun HealthStatusRow(
    health: TargetHealthLevel,
    detailText: String,
    modifier: Modifier = Modifier,
    isDisabled: Boolean = false,
) {
    val colors = StreakTheme.colors
    val (icon, tint, statusLabel) = when {
        isDisabled && health == TargetHealthLevel.BAD ->
            Triple(Icons.Rounded.Cancel, colors.statusBad, stringResource(R.string.health_disabled))
        health == TargetHealthLevel.OK ->
            Triple(Icons.Rounded.CheckCircle, colors.statusOk, stringResource(R.string.health_ok))
        health == TargetHealthLevel.WARN ->
            Triple(Icons.Rounded.Warning, colors.statusWarn, stringResource(R.string.health_warn))
        else ->
            Triple(Icons.Rounded.Cancel, colors.statusBad, stringResource(R.string.health_bad))
    }

    val fullText = if (detailText.isNotBlank()) "$statusLabel · $detailText" else statusLabel
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = fullText,
            style = StreakTheme.text.label,
            color = tint,
        )
    }
}

@Composable
fun SemanticStatusChip(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = StreakTheme.text.label,
            color = color,
        )
    }
}

/**
 * Single contextual warning banner (DESIGN.md section 6):
 * flat Wine900, 1dp semantic border, icon + one-sentence message + one action button.
 */
@Composable
fun ContextualBanner(
    icon: ImageVector,
    accentColor: Color,
    message: String,
    actionLabel: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StreakTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(StreakDimens.RowShape)
            .background(colors.wine900)
            .border(1.dp, accentColor, StreakDimens.RowShape)
            .padding(StreakDimens.Space16),
        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = StreakTheme.text.body,
                color = colors.blush100,
                modifier = Modifier.weight(1f),
            )
        }
        StreakSecondaryButton(
            label = actionLabel,
            onClick = onActionClick,
            borderColor = accentColor,
            modifier = Modifier.align(Alignment.End),
        )
    }
}
