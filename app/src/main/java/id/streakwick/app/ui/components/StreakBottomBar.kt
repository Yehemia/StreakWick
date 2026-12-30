package id.streakwick.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.streakwick.app.R
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme
import id.streakwick.app.ui.theme.streakFocusRing
import id.streakwick.app.ui.theme.tactileRaised

enum class StreakMainTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home),
    TARGETS("targets", R.string.nav_targets, Icons.Rounded.Group),
    HISTORY("history", R.string.nav_history, Icons.Rounded.History),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings),
}

/**
 * Tactile raised bottom navigation bar (DESIGN.md section 6):
 * 4 items always showing icon + label, Wine600 pill behind active icon.
 */
@Composable
fun StreakBottomBar(
    currentRoute: String,
    onSelectTab: (StreakMainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StreakTheme.colors
    val topBarShape = RoundedCornerShape(topStart = StreakDimens.RadiusCard, topEnd = StreakDimens.RadiusCard)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .tactileRaised(
                shape = topBarShape,
                containerColor = colors.wine800,
                shadowOffsetY = (-4).dp,
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = StreakDimens.Space8, vertical = StreakDimens.Space8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StreakMainTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                val interactionSource = remember { MutableInteractionSource() }
                val focused by interactionSource.collectIsFocusedAsState()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = StreakDimens.MinTouchTarget)
                        .streakFocusRing(focused = focused, cornerRadius = StreakDimens.RadiusRow)
                        .clip(StreakDimens.RowShape)
                        .clickable(
                            role = Role.Tab,
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectTab(tab) },
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(32.dp)
                            .clip(StreakDimens.PillShape)
                            .background(if (selected) colors.wine600 else colors.wine800),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (selected) colors.blush100 else colors.rose300,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Text(
                        text = stringResource(tab.labelRes),
                        style = StreakTheme.text.caption.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (selected) colors.blush100 else colors.rose300,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
