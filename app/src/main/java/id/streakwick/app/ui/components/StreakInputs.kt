package id.streakwick.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme
import id.streakwick.app.ui.theme.streakFocusRing

/**
 * Custom tactile switch (DESIGN.md section 6):
 * 52x32dp track, recessed Wine850 + Wine400 border when off, Wine600 + check thumb when on.
 */
@Composable
fun StreakSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescriptionLabel: String? = null,
) {
    val colors = StreakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val trackColor = when {
        !enabled -> colors.wine900
        checked -> colors.wine600
        else -> colors.wine850
    }
    val borderStroke = if (checked && enabled) null else BorderStroke(1.dp, colors.wine400)
    val thumbOffsetX = if (checked) 22.dp else 4.dp

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = StreakDimens.MinTouchTarget)
            .semantics {
                if (contentDescriptionLabel != null) {
                    contentDescription = contentDescriptionLabel
                }
            }
            .streakFocusRing(focused = focused, cornerRadius = 16.dp)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(32.dp)
                .clip(StreakDimens.PillShape)
                .background(trackColor)
                .then(
                    if (borderStroke != null) {
                        Modifier.border(borderStroke, StreakDimens.PillShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffsetX)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (enabled) colors.blush100 else colors.rose300),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.wine600,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Always-labeled input field (DESIGN.md section 6):
 * Wine900 fill, 12dp radius, Wine400 border (2dp Rose300 on focus), StatusBad error row below.
 */
@Composable
fun StreakTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    errorText: String? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    supportingText: String? = null,
) {
    val colors = StreakTheme.colors
    var isFocused by remember { mutableStateOf(false) }

    val borderColor = when {
        errorText != null -> colors.statusBad
        isFocused -> colors.rose300
        else -> colors.wine400
    }
    val borderWidth = if (isFocused || errorText != null) 2.dp else 1.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
    ) {
        Text(
            text = label,
            style = StreakTheme.text.label,
            color = colors.rose300,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = StreakDimens.MinTouchTarget)
                .clip(StreakDimens.RowShape)
                .background(colors.wine900)
                .border(borderWidth, borderColor, StreakDimens.RowShape)
                .padding(horizontal = StreakDimens.Space16, vertical = StreakDimens.Space12),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    style = StreakTheme.text.body,
                    color = colors.rose300.copy(alpha = 0.65f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = StreakTheme.text.body.copy(color = colors.blush100),
                singleLine = singleLine,
                maxLines = maxLines,
                keyboardOptions = keyboardOptions,
                cursorBrush = SolidColor(colors.rose300),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused },
            )
        }
        if (errorText != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cancel,
                    contentDescription = null,
                    tint = colors.statusBad,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = errorText,
                    style = StreakTheme.text.caption,
                    color = colors.statusBad,
                )
            }
        } else if (supportingText != null) {
            Text(
                text = supportingText,
                style = StreakTheme.text.caption,
                color = colors.rose300,
            )
        }
    }
}

/**
 * Filter / option chip (DESIGN.md section 6):
 * 12dp radius, selected uses Wine800 + Wine400 border + check icon.
 */
@Composable
fun StreakFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StreakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val background = if (selected) colors.wine800 else colors.wine900
    val border = if (selected) colors.wine400 else colors.outlineMuted
    val textColor = if (selected) colors.blush100 else colors.rose300

    Row(
        modifier = modifier
            .streakFocusRing(focused = focused, cornerRadius = StreakDimens.RadiusRow)
            .defaultMinSize(minHeight = 40.dp)
            .clip(StreakDimens.RowShape)
            .background(background)
            .border(1.dp, border, StreakDimens.RowShape)
            .clickable(
                role = Role.RadioButton,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = StreakDimens.Space12, vertical = StreakDimens.Space8),
        horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.blush100,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = StreakTheme.text.label,
            color = textColor,
        )
    }
}
