package id.streakwick.app.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.streakwick.app.R
import id.streakwick.app.data.domain.RunStatus
import id.streakwick.app.data.domain.SessionIssueState
import id.streakwick.app.engine.LiveRunState
import id.streakwick.app.engine.NotificationSummaryFormatter
import id.streakwick.app.ui.components.ContextualBanner
import id.streakwick.app.ui.components.SemanticStatusChip
import id.streakwick.app.ui.components.StreakFullWidthPrimaryButton
import id.streakwick.app.ui.components.StreakSecondaryButton
import id.streakwick.app.ui.components.SystemPermissionSnapshot
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme
import id.streakwick.app.ui.theme.tactileRaised
import id.streakwick.app.ui.util.DateTimeFormatters
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    permissionSnapshot: SystemPermissionSnapshot,
    onRunNow: () -> Unit,
    onStopRun: () -> Unit,
    onRetryFailedTargets: (List<String>) -> Unit,
    onOpenLogin: (verificationMode: Boolean) -> Unit,
    onOpenTargetsTab: () -> Unit,
    onOpenHistoryDetail: (Long) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    contentPadding: PaddingValues,
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = StreakTheme.colors

    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uiState.prefs.nextScheduledEpochMs, uiState.prefs.isScheduleActive) {
        while (true) {
            nowEpochMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.wine950),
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
                text = stringResource(R.string.app_name),
                style = StreakTheme.text.titleL,
                color = colors.blush100,
            )
        }

        // At most one contextual banner in priority order (DESIGN.md sections 6 & 7.1).
        item {
            HomePriorityBanner(
                uiState = uiState,
                permissionSnapshot = permissionSnapshot,
                onOpenLogin = onOpenLogin,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                onOpenBatterySettings = onOpenBatterySettings,
            )
        }

        item {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(StreakDimens.CardShape)
                            .background(colors.wine900),
                    )
                }

                uiState.errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StreakDimens.CardShape)
                            .background(colors.wine900)
                            .padding(StreakDimens.Space24),
                        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space16),
                    ) {
                        Text(
                            text = uiState.errorMessage.orEmpty(),
                            style = StreakTheme.text.body,
                            color = colors.blush100,
                        )
                        StreakSecondaryButton(
                            label = stringResource(R.string.action_reload),
                            icon = Icons.Rounded.Refresh,
                            onClick = { viewModel.observeHomeData() },
                        )
                    }
                }

                else -> {
                    HomeFocusScheduleCard(
                        uiState = uiState,
                        nowEpochMs = nowEpochMs,
                        onRunNow = onRunNow,
                        onStopRun = onStopRun,
                        onOpenLogin = { onOpenLogin(false) },
                        onOpenTargetsTab = onOpenTargetsTab,
                        onEnableSchedule = { viewModel.enableSchedule() },
                    )
                }
            }
        }

        if (!uiState.isLoading && uiState.errorMessage == null && uiState.latestRun != null) {
            item {
                val latestRun = uiState.latestRun ?: return@item
                HomeLastRunSummaryCard(
                    uiState = uiState,
                    onClickDetail = { onOpenHistoryDetail(latestRun.runLog.id) },
                    onRetryFailed = { onRetryFailedTargets(uiState.failedTargetIdsInLatestRun) },
                )
            }
        }
    }
}

@Composable
private fun HomePriorityBanner(
    uiState: HomeUiState,
    permissionSnapshot: SystemPermissionSnapshot,
    onOpenLogin: (verificationMode: Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    if (uiState.isLoading) return
    val colors = StreakTheme.colors
    when {
        uiState.prefs.sessionIssueState == SessionIssueState.LOGGED_OUT -> {
            ContextualBanner(
                icon = Icons.Rounded.Lock,
                accentColor = colors.statusBad,
                message = stringResource(R.string.banner_session_expired),
                actionLabel = stringResource(R.string.banner_action_login_again),
                onActionClick = { onOpenLogin(false) },
            )
        }

        uiState.prefs.sessionIssueState == SessionIssueState.CAPTCHA_REQUIRED -> {
            ContextualBanner(
                icon = Icons.Rounded.Warning,
                accentColor = colors.statusBad,
                message = stringResource(R.string.banner_captcha_required),
                actionLabel = stringResource(R.string.banner_action_open_verify),
                onActionClick = { onOpenLogin(true) },
            )
        }

        !permissionSnapshot.notificationsGranted -> {
            ContextualBanner(
                icon = Icons.Rounded.NotificationsOff,
                accentColor = colors.statusWarn,
                message = stringResource(R.string.banner_notif_disabled),
                actionLabel = stringResource(R.string.banner_action_allow),
                onActionClick = onRequestNotificationPermission,
            )
        }

        !permissionSnapshot.exactAlarmGranted -> {
            ContextualBanner(
                icon = Icons.Rounded.Alarm,
                accentColor = colors.statusWarn,
                message = stringResource(R.string.banner_exact_alarm_disabled),
                actionLabel = stringResource(R.string.banner_action_open_settings),
                onActionClick = onOpenExactAlarmSettings,
            )
        }

        !permissionSnapshot.batteryUnrestricted -> {
            ContextualBanner(
                icon = Icons.Rounded.BatteryAlert,
                accentColor = colors.statusWarn,
                message = stringResource(R.string.banner_battery_restricted),
                actionLabel = stringResource(R.string.banner_action_configure_battery),
                onActionClick = onOpenBatterySettings,
            )
        }
    }
}

@Composable
private fun HomeFocusScheduleCard(
    uiState: HomeUiState,
    nowEpochMs: Long,
    onRunNow: () -> Unit,
    onStopRun: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenTargetsTab: () -> Unit,
    onEnableSchedule: () -> Unit,
) {
    val colors = StreakTheme.colors
    val reducedMotion = StreakTheme.reducedMotion
    val cardModeKey = when {
        uiState.liveRunState is LiveRunState.Running -> "running"
        uiState.needsLogin -> "login"
        uiState.enabledTargetCount == 0 -> "empty"
        else -> "ready"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactileRaised(shape = StreakDimens.CardShape, containerColor = colors.wine800)
            .animateContentSize(animationSpec = tween(if (reducedMotion) 0 else 200))
            .padding(StreakDimens.Space24),
        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space16),
    ) {
        AnimatedContent(
            targetState = cardModeKey,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(200))
                }
            },
            label = "homeFocusCardMode",
        ) { mode ->
            Column(verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12)) {
                when (mode) {
                    "login" -> {
                        Text(
                            text = stringResource(R.string.home_need_login_title),
                            style = StreakTheme.text.titleM,
                            color = colors.blush100,
                        )
                        Text(
                            text = stringResource(R.string.home_need_login_body),
                            style = StreakTheme.text.body,
                            color = colors.rose300,
                        )
                        StreakFullWidthPrimaryButton(
                            label = stringResource(R.string.home_open_login_button),
                            icon = Icons.Rounded.Lock,
                            onClick = onOpenLogin,
                        )
                    }

                    "empty" -> {
                        Text(
                            text = stringResource(R.string.home_no_targets_title),
                            style = StreakTheme.text.titleM,
                            color = colors.blush100,
                        )
                        Text(
                            text = stringResource(R.string.home_no_targets_body),
                            style = StreakTheme.text.body,
                            color = colors.rose300,
                        )
                        StreakFullWidthPrimaryButton(
                            label = stringResource(R.string.targets_add_button),
                            onClick = onOpenTargetsTab,
                        )
                    }

                    "running" -> {
                        val running = uiState.liveRunState as? LiveRunState.Running
                        val current = running?.currentIndex ?: 0
                        val total = running?.totalTargets ?: 0
                        val label = running?.currentTargetLabel.orEmpty()
                        Text(
                            text = if (running?.stopping == true) {
                                stringResource(R.string.home_stopping_label)
                            } else {
                                stringResource(R.string.home_sending_title)
                            },
                            style = StreakTheme.text.label,
                            color = colors.rose300,
                        )
                        Text(
                            text = if (total > 0) {
                                stringResource(R.string.home_sending_progress, current, total, label)
                            } else {
                                stringResource(R.string.notif_running_preparing)
                            },
                            style = StreakTheme.text.titleM,
                            color = colors.blush100,
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (total > 0) (current.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(StreakDimens.PillShape),
                            color = colors.wine400,
                            trackColor = colors.wine900,
                        )
                        StreakSecondaryButton(
                            label = stringResource(R.string.action_stop_sending),
                            icon = Icons.Rounded.StopCircle,
                            borderColor = colors.statusBad,
                            contentColor = colors.blush100,
                            onClick = onStopRun,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    else -> {
                        Text(
                            text = stringResource(R.string.home_next_run_label),
                            style = StreakTheme.text.label,
                            color = colors.rose300,
                        )
                        if (uiState.prefs.isScheduleActive && uiState.prefs.nextScheduledEpochMs > 0L) {
                            Text(
                                text = DateTimeFormatters.formatCountdown(
                                    targetEpochMs = uiState.prefs.nextScheduledEpochMs,
                                    nowEpochMs = nowEpochMs,
                                ),
                                style = StreakTheme.text.countdown,
                                color = colors.blush100,
                            )
                            val modeLabel = stringResource(
                                if (uiState.prefs.alarmClockMode) {
                                    R.string.settings_mode_alarm_clock
                                } else {
                                    R.string.settings_mode_exact_idle
                                },
                            )
                            Text(
                                text = "${DateTimeFormatters.formatRelativeDayAndClock(uiState.prefs.nextScheduledEpochMs, nowEpochMs)} · $modeLabel",
                                style = StreakTheme.text.label,
                                color = colors.rose300,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.home_schedule_off),
                                style = StreakTheme.text.titleL,
                                color = colors.blush100,
                            )
                            StreakSecondaryButton(
                                label = stringResource(R.string.home_enable_schedule),
                                onClick = onEnableSchedule,
                            )
                        }

                        if (uiState.allEnabledSentToday) {
                            SemanticStatusChip(
                                label = stringResource(R.string.home_all_sent_today),
                                icon = Icons.Rounded.CheckCircle,
                                color = colors.statusOk,
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.home_today_progress,
                                    uiState.sentTodayCount,
                                    uiState.enabledTargetCount,
                                ),
                                style = StreakTheme.text.numericBody,
                                color = colors.blush100,
                            )
                        }

                        StreakFullWidthPrimaryButton(
                            label = stringResource(R.string.action_run_now),
                            icon = Icons.AutoMirrored.Rounded.Send,
                            onClick = onRunNow,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLastRunSummaryCard(
    uiState: HomeUiState,
    onClickDetail: () -> Unit,
    onRetryFailed: () -> Unit,
) {
    val latest = uiState.latestRun ?: return
    val runLog = latest.runLog
    val status = RunStatus.fromWire(runLog.status)
    val colors = StreakTheme.colors
    val failedIds = uiState.failedTargetIdsInLatestRun

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StreakDimens.CardShape)
            .background(colors.wine900)
            .clickable(onClick = onClickDetail)
            .padding(StreakDimens.Space16),
        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.home_last_run_header,
                    DateTimeFormatters.formatRelativeDayAndClock(runLog.startedAtEpochMs),
                ),
                style = StreakTheme.text.label,
                color = colors.rose300,
            )
            val (statusIcon, statusColor, statusText) = when (status) {
                RunStatus.SUCCESS -> Triple(Icons.Rounded.CheckCircle, colors.statusOk, stringResource(R.string.run_status_success))
                RunStatus.PARTIAL -> Triple(Icons.Rounded.Warning, colors.statusWarn, stringResource(R.string.run_status_partial))
                RunStatus.OFFLINE -> Triple(Icons.Rounded.WifiOff, colors.statusWarn, stringResource(R.string.run_status_offline))
                RunStatus.AUTH_REQUIRED -> Triple(Icons.Rounded.Lock, colors.statusBad, stringResource(R.string.run_status_auth))
                RunStatus.CAPTCHA_DETECTED -> Triple(Icons.Rounded.Warning, colors.statusBad, stringResource(R.string.run_status_captcha))
                RunStatus.CANCELLED -> Triple(Icons.Rounded.StopCircle, colors.statusWarn, stringResource(R.string.run_status_cancelled))
                RunStatus.TIMEOUT -> Triple(Icons.Rounded.Warning, colors.statusBad, stringResource(R.string.run_status_timeout))
                RunStatus.RUNNING -> Triple(Icons.AutoMirrored.Rounded.Send, colors.rose300, stringResource(R.string.run_status_running))
                RunStatus.FAILED -> Triple(Icons.Rounded.Cancel, colors.statusBad, stringResource(R.string.run_status_failed))
            }
            SemanticStatusChip(label = statusText, icon = statusIcon, color = statusColor)
        }

        val summaryLine = when (status) {
            RunStatus.OFFLINE -> runLog.summaryNote ?: stringResource(R.string.history_offline_note)
            else -> {
                val base = stringResource(
                    R.string.home_last_run_counts,
                    runLog.sentCount,
                    runLog.failedCount,
                )
                val failedLabels = uiState.failedTargetLabelsInLatestRun
                if (failedLabels.isNotEmpty()) {
                    "$base (${NotificationSummaryFormatter.formatFailedTargetsList(failedLabels)})"
                } else {
                    base
                }
            }
        }
        Text(
            text = summaryLine,
            style = StreakTheme.text.body,
            color = colors.blush100,
        )

        if (failedIds.isNotEmpty() && uiState.liveRunState !is LiveRunState.Running) {
            StreakSecondaryButton(
                label = stringResource(R.string.home_retry_failed_button, failedIds.size),
                icon = Icons.Rounded.Refresh,
                onClick = onRetryFailed,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
