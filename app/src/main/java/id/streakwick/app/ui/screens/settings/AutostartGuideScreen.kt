package id.streakwick.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import id.streakwick.app.R
import id.streakwick.app.ui.components.StreakPrimaryButton
import id.streakwick.app.ui.components.SystemPermissionHelper
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme

@Composable
fun AutostartGuideScreen(
    onBack: () -> Unit,
) {
    val colors = StreakTheme.colors
    val context = LocalContext.current
    val guide = remember { SystemPermissionHelper.autostartGuideForManufacturer() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.wine950),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.wine800)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = StreakDimens.Space8, vertical = StreakDimens.Space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(StreakDimens.MinTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.blush100,
                )
            }
            Text(
                text = stringResource(R.string.perm_autostart_guide),
                style = StreakTheme.text.titleM,
                color = colors.blush100,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(StreakDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(StreakDimens.Space16),
        ) {
            Text(
                text = guide.brandLabel,
                style = StreakTheme.text.titleL,
                color = colors.blush100,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(StreakDimens.CardShape)
                    .background(colors.wine900)
                    .padding(StreakDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
            ) {
                guide.steps.forEachIndexed { index, step ->
                    Text(
                        text = "${index + 1}. $step",
                        style = StreakTheme.text.body,
                        color = colors.blush100,
                    )
                }
            }
            StreakPrimaryButton(
                label = stringResource(R.string.autostart_open_app_info),
                onClick = { SystemPermissionHelper.openAppDetailsSettings(context) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
