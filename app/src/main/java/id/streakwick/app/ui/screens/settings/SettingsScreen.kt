package id.streakwick.app.ui.screens.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.streakwick.app.BuildConfig
import id.streakwick.app.R
import id.streakwick.app.data.domain.AccountIdentity
import id.streakwick.app.data.domain.ScheduleMode
import id.streakwick.app.data.domain.SessionIssueState
import id.streakwick.app.data.preferences.AppPreferences
import id.streakwick.app.scheduler.ScheduleCalculator
import id.streakwick.app.ui.components.SemanticStatusChip
import id.streakwick.app.ui.components.StreakFilterChip
import id.streakwick.app.ui.components.StreakPrimaryButton
import id.streakwick.app.ui.components.StreakSecondaryButton
import id.streakwick.app.ui.components.StreakSwitch
import id.streakwick.app.ui.components.StreakTextButton
import id.streakwick.app.ui.components.SystemPermissionSnapshot
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme
import id.streakwick.app.ui.theme.tactileRaised
import id.streakwick.app.ui.util.DateTimeFormatters
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    permissionSnapshot: SystemPermissionSnapshot,
    onOpenLoginWebView: (verificationMode: Boolean) -> Unit,
    onOpenMessagePool: () -> Unit,
    onOpenAutostartGuide: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    contentPadding: PaddingValues,
) {
    val uiState by viewModel.uiState.collectAsState()
    val prefs = uiState.prefs
    val colors = StreakTheme.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showLogoutDialog by remember { mutableStateOf(false) }
    var intervalSlider by remember(prefs.intervalHours) { mutableFloatStateOf(prefs.intervalHours.toFloat()) }
    var delayRange by remember(prefs.minDelaySeconds, prefs.maxDelaySeconds) {
        mutableStateOf(prefs.minDelaySeconds.toFloat()..prefs.maxDelaySeconds.toFloat())
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.wine950),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = StreakDimens.Space16,
                end = StreakDimens.Space16,
                top = contentPadding.calculateTopPadding() + StreakDimens.Space16,
                bottom = contentPadding.calculateBottomPadding() + StreakDimens.Space24,
            ),
            verticalArrangement = Arrangement.spacedBy(StreakDimens.Space24),
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = StreakTheme.text.titleL,
                    color = colors.blush100,
                )
            }

            // 1. Raised TikTok Session Card (single focus raised surface on Settings)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactileRaised(shape = StreakDimens.CardShape, containerColor = colors.wine800)
                        .padding(StreakDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
                ) {
                    Text(
                        text = stringResource(R.string.settings_session_title),
                        style = StreakTheme.text.titleM,
                        color = colors.blush100,
                    )
                    when {
                        prefs.sessionIssueState == SessionIssueState.CAPTCHA_REQUIRED -> {
                            SemanticStatusChip(
                                label = stringResource(R.string.settings_session_captcha),
                                icon = Icons.Rounded.Warning,
                                color = colors.statusBad,
                            )
                        }
                        prefs.sessionValid && prefs.lastLoginEpochMs > 0L -> {
                            SemanticStatusChip(
                                label = stringResource(
                                    R.string.settings_session_connected_since,
                                    DateTimeFormatters.formatShortDate(prefs.lastLoginEpochMs),
                                ),
                                icon = Icons.Rounded.CheckCircle,
                                color = colors.statusOk,
                            )
                        }
                        prefs.sessionValid -> {
                            SemanticStatusChip(
                                label = stringResource(R.string.settings_session_connected),
                                icon = Icons.Rounded.CheckCircle,
                                color = colors.statusOk,
                            )
                        }
                        else -> {
                            SemanticStatusChip(
                                label = stringResource(R.string.settings_session_disconnected),
                                icon = Icons.Rounded.Lock,
                                color = colors.statusWarn,
                            )
                        }
                    }

                    if (prefs.sessionValid && prefs.loggedInUsername.isNotBlank()) {
                        val accountLabel = AccountIdentity(
                            username = prefs.loggedInUsername,
                            displayName = prefs.loggedInDisplayName,
                        ).formatLabel()
                        Text(
                            text = stringResource(R.string.settings_session_logged_in_as, accountLabel),
                            style = StreakTheme.text.body,
                            color = colors.blush100,
                        )
                    }

                    StreakPrimaryButton(
                        label = stringResource(R.string.settings_open_webview),
                        onClick = {
                            onOpenLoginWebView(prefs.sessionIssueState == SessionIssueState.CAPTCHA_REQUIRED)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (prefs.sessionValid || prefs.sessionIssueState != SessionIssueState.NONE) {
                        StreakSecondaryButton(
                            label = stringResource(R.string.settings_logout_button),
                            borderColor = colors.statusBad,
                            contentColor = colors.blush100,
                            onClick = { showLogoutDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 2. Schedule settings
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StreakDimens.CardShape)
                        .background(colors.wine900)
                        .padding(StreakDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_schedule_section),
                            style = StreakTheme.text.titleM,
                            color = colors.blush100,
                        )
                        StreakSwitch(
                            checked = prefs.isScheduleActive,
                            onCheckedChange = { viewModel.setScheduleActive(it) },
                            contentDescriptionLabel = stringResource(R.string.settings_schedule_section),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8)) {
                        StreakFilterChip(
                            label = stringResource(R.string.settings_schedule_mode_interval),
                            selected = prefs.scheduleMode == ScheduleMode.INTERVAL,
                            onClick = { viewModel.setScheduleMode(ScheduleMode.INTERVAL) },
                        )
                        StreakFilterChip(
                            label = stringResource(R.string.settings_schedule_mode_fixed),
                            selected = prefs.scheduleMode == ScheduleMode.FIXED_TIME,
                            onClick = { viewModel.setScheduleMode(ScheduleMode.FIXED_TIME) },
                        )
                    }

                    if (prefs.scheduleMode == ScheduleMode.INTERVAL) {
                        Text(
                            text = stringResource(R.string.settings_interval_label, intervalSlider.roundToInt()),
                            style = StreakTheme.text.numericBody,
                            color = colors.blush100,
                        )
                        Slider(
                            value = intervalSlider,
                            onValueChange = { intervalSlider = it },
                            onValueChangeFinished = {
                                viewModel.setIntervalHours(intervalSlider.roundToInt().coerceIn(1, 23))
                            },
                            valueRange = 1f..23f,
                            steps = 21,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.blush100,
                                activeTrackColor = colors.wine600,
                                inactiveTrackColor = colors.wine850,
                            ),
                        )
                    } else {
                        val timeText = "%02d.%02d".format(prefs.fixedTimeHour, prefs.fixedTimeMinute)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_fixed_time_label, timeText),
                                style = StreakTheme.text.numericBody,
                                color = colors.blush100,
                            )
                            StreakSecondaryButton(
                                label = stringResource(R.string.settings_pick_time),
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute -> viewModel.setFixedTime(hour, minute) },
                                        prefs.fixedTimeHour,
                                        prefs.fixedTimeMinute,
                                        true,
                                    ).show()
                                },
                            )
                        }
                        if (ScheduleCalculator.isNearMidnightWarning(prefs.fixedTimeHour)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = colors.statusWarn,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.settings_near_midnight_warning),
                                    style = StreakTheme.text.caption,
                                    color = colors.statusWarn,
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.settings_alarm_mode_title),
                        style = StreakTheme.text.label,
                        color = colors.rose300,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8)) {
                        StreakFilterChip(
                            label = stringResource(R.string.settings_mode_alarm_clock),
                            selected = prefs.alarmClockMode,
                            onClick = { viewModel.setAlarmClockMode(true) },
                        )
                        StreakFilterChip(
                            label = stringResource(R.string.settings_mode_exact_idle),
                            selected = !prefs.alarmClockMode,
                            onClick = { viewModel.setAlarmClockMode(false) },
                        )
                    }
                    Text(
                        text = stringResource(
                            if (prefs.alarmClockMode) {
                                R.string.settings_mode_alarm_clock_desc
                            } else {
                                R.string.settings_mode_exact_idle_desc
                            },
                        ),
                        style = StreakTheme.text.caption,
                        color = colors.rose300,
                    )
                }
            }

            // 3. Delivery & message pool
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StreakDimens.CardShape)
                        .background(colors.wine900)
                        .padding(StreakDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
                ) {
                    Text(
                        text = stringResource(R.string.settings_delivery_section),
                        style = StreakTheme.text.titleM,
                        color = colors.blush100,
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_delay_range_label,
                            delayRange.start.roundToInt(),
                            delayRange.endInclusive.roundToInt(),
                        ),
                        style = StreakTheme.text.numericBody,
                        color = colors.blush100,
                    )
                    RangeSlider(
                        value = delayRange,
                        onValueChange = { delayRange = it },
                        onValueChangeFinished = {
                            viewModel.setDelayRangeSeconds(
                                minSec = delayRange.start.roundToInt(),
                                maxSec = delayRange.endInclusive.roundToInt(),
                            )
                        },
                        valueRange = AppPreferences.MIN_ALLOWED_DELAY_SECONDS.toFloat()..AppPreferences.MAX_ALLOWED_DELAY_SECONDS.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = colors.blush100,
                            activeTrackColor = colors.wine600,
                            inactiveTrackColor = colors.wine850,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_auto_disable_label),
                            style = StreakTheme.text.body,
                            color = colors.blush100,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = StreakDimens.Space12),
                        )
                        StreakSwitch(
                            checked = prefs.autoDisableAfterThreeMisses,
                            onCheckedChange = { viewModel.setAutoDisableAfterThreeMisses(it) },
                            contentDescriptionLabel = stringResource(R.string.settings_auto_disable_label),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StreakDimens.RowShape)
                            .background(colors.wine850)
                            .clickable(onClick = onOpenMessagePool)
                            .padding(StreakDimens.Space12),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_manage_messages),
                                style = StreakTheme.text.bodyStrong,
                                color = colors.blush100,
                            )
                            Text(
                                text = stringResource(R.string.settings_manage_messages_count, uiState.activeMessageCount),
                                style = StreakTheme.text.caption,
                                color = colors.rose300,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.rose300,
                        )
                    }
                }
            }

            // 4. Android system permissions panel
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StreakDimens.CardShape)
                        .background(colors.wine900)
                        .padding(StreakDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
                ) {
                    Text(
                        text = stringResource(R.string.settings_permissions_section),
                        style = StreakTheme.text.titleM,
                        color = colors.blush100,
                    )
                    PermissionRow(
                        label = stringResource(R.string.perm_notifications),
                        granted = permissionSnapshot.notificationsGranted,
                        actionLabel = stringResource(R.string.banner_action_allow),
                        onAction = onRequestNotificationPermission,
                    )
                    PermissionRow(
                        label = stringResource(R.string.perm_exact_alarm),
                        granted = permissionSnapshot.exactAlarmGranted,
                        actionLabel = stringResource(R.string.banner_action_open_settings),
                        onAction = onOpenExactAlarmSettings,
                    )
                    PermissionRow(
                        label = stringResource(R.string.perm_battery),
                        granted = permissionSnapshot.batteryUnrestricted,
                        actionLabel = stringResource(R.string.banner_action_configure_battery),
                        onAction = onOpenBatterySettings,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StreakDimens.RowShape)
                            .background(colors.wine850)
                            .clickable(onClick = onOpenAutostartGuide)
                            .padding(StreakDimens.Space12),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.perm_autostart_guide),
                            style = StreakTheme.text.body,
                            color = colors.blush100,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.rose300,
                        )
                    }
                }
            }

            // 5. About
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StreakDimens.CardShape)
                        .background(colors.wine900)
                        .padding(StreakDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
                ) {
                    Text(
                        text = stringResource(R.string.settings_about_section),
                        style = StreakTheme.text.titleM,
                        color = colors.blush100,
                    )
                    Text(
                        text = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                        style = StreakTheme.text.label,
                        color = colors.rose300,
                    )
                    Text(
                        text = stringResource(R.string.settings_privacy_note),
                        style = StreakTheme.text.caption,
                        color = colors.rose300,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = StreakDimens.Space16,
                    end = StreakDimens.Space16,
                    bottom = contentPadding.calculateBottomPadding() + StreakDimens.Space16,
                ),
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = colors.wine900,
            title = {
                Text(
                    text = stringResource(R.string.settings_logout_dialog_title),
                    style = StreakTheme.text.titleM,
                    color = colors.blush100,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_logout_dialog_body),
                    style = StreakTheme.text.body,
                    color = colors.rose300,
                )
            },
            confirmButton = {
                StreakTextButton(
                    label = stringResource(R.string.settings_logout_confirm),
                    color = colors.statusBad,
                    onClick = {
                        viewModel.logoutAndClearSession()
                        showLogoutDialog = false
                    },
                )
            },
            dismissButton = {
                StreakTextButton(
                    label = stringResource(R.string.action_cancel),
                    onClick = { showLogoutDialog = false },
                )
            },
        )
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val colors = StreakTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = StreakTheme.text.body,
                color = colors.blush100,
            )
            SemanticStatusChip(
                label = stringResource(if (granted) R.string.perm_status_active else R.string.perm_status_off),
                icon = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                color = if (granted) colors.statusOk else colors.statusWarn,
            )
        }
        if (!granted) {
            StreakTextButton(
                label = actionLabel,
                onClick = onAction,
                color = colors.blush100,
            )
        }
    }
}
