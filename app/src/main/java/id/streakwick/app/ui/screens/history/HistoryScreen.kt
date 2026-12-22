package id.streakwick.app.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.streakwick.app.R
import id.streakwick.app.data.db.entity.RunLogEntity
import id.streakwick.app.data.domain.RunStatus
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.ui.components.SemanticStatusChip
import id.streakwick.app.ui.components.StreakFilterChip
import id.streakwick.app.ui.components.StreakSecondaryButton
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme
import id.streakwick.app.ui.util.DateTimeFormatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onOpenDetail: (Long) -> Unit,
    contentPadding: PaddingValues,
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = StreakTheme.colors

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
        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
    ) {
        item {
            Text(
                text = stringResource(R.string.history_title),
                style = StreakTheme.text.titleL,
                color = colors.blush100,
                modifier = Modifier.padding(bottom = StreakDimens.Space8),
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                modifier = Modifier.padding(bottom = StreakDimens.Space8),
            ) {
                StreakFilterChip(
                    label = stringResource(R.string.history_filter_all),
                    selected = uiState.filter == HistoryFilter.ALL,
                    onClick = { viewModel.setFilter(HistoryFilter.ALL) },
                )
                StreakFilterChip(
                    label = stringResource(R.string.history_filter_failed),
                    selected = uiState.filter == HistoryFilter.HAS_FAILURE,
                    onClick = { viewModel.setFilter(HistoryFilter.HAS_FAILURE) },
                )
                StreakFilterChip(
                    label = stringResource(R.string.history_filter_offline),
                    selected = uiState.filter == HistoryFilter.OFFLINE,
                    onClick = { viewModel.setFilter(HistoryFilter.OFFLINE) },
                )
            }
        }

        when {
            uiState.isLoading -> {
                items(4) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StreakDimens.RowShape)
                            .background(colors.wine900)
                            .padding(vertical = 36.dp),
                    )
                }
            }

            uiState.errorMessage != null -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = StreakDimens.Space24),
                        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = uiState.errorMessage.orEmpty(),
                            style = StreakTheme.text.body,
                            color = colors.blush100,
                        )
                        StreakSecondaryButton(
                            label = stringResource(R.string.action_reload),
                            icon = Icons.Rounded.Refresh,
                            onClick = { viewModel.loadLogs() },
                        )
                    }
                }
            }

            uiState.filteredLogs.isEmpty() -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StreakDimens.CardShape)
                            .background(colors.wine900)
                            .padding(StreakDimens.Space24),
                    ) {
                        Text(
                            text = stringResource(
                                if (uiState.allLogs.isEmpty()) R.string.history_empty else R.string.history_filter_empty,
                            ),
                            style = StreakTheme.text.body,
                            color = colors.rose300,
                        )
                    }
                }
            }

            else -> {
                // Flat list items inside LazyColumn (no tactile shadow per DESIGN.md section 4.3).
                items(items = uiState.filteredLogs, key = { it.id }) { log ->
                    HistoryListRow(
                        log = log,
                        onClick = { onOpenDetail(log.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryListRow(
    log: RunLogEntity,
    onClick: () -> Unit,
) {
    val colors = StreakTheme.colors
    val status = RunStatus.fromWire(log.status)
    val triggerLabel = triggerLabel(TriggerSource.fromWire(log.triggerSource))
    val (statusIcon, statusColor, statusText) = runStatusVisual(status)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StreakDimens.RowShape)
            .background(colors.wine900)
            .clickable(onClick = onClick)
            .padding(StreakDimens.Space16),
        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = DateTimeFormatters.formatRelativeDayAndClock(log.startedAtEpochMs),
                style = StreakTheme.text.bodyStrong,
                color = colors.blush100,
            )
            SemanticStatusChip(label = statusText, icon = statusIcon, color = statusColor)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (status == RunStatus.OFFLINE) {
                    stringResource(R.string.history_offline_note)
                } else {
                    stringResource(R.string.history_sent_fraction, log.sentCount, log.totalEligible)
                },
                style = StreakTheme.text.label,
                color = colors.rose300,
            )
            Text(
                text = triggerLabel,
                style = StreakTheme.text.caption,
                color = colors.rose300,
            )
        }
    }
}

@Composable
internal fun runStatusVisual(status: RunStatus) = StreakTheme.colors.let { colors ->
    when (status) {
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
}

@Composable
internal fun triggerLabel(source: TriggerSource): String = when (source) {
    TriggerSource.SCHEDULED -> stringResource(R.string.trigger_scheduled)
    TriggerSource.MANUAL -> stringResource(R.string.trigger_manual)
    TriggerSource.RETRY_AUTO -> stringResource(R.string.trigger_retry_auto)
    TriggerSource.RETRY_FAILED_ONLY -> stringResource(R.string.trigger_retry_manual)
    TriggerSource.FALLBACK_WORKER -> stringResource(R.string.trigger_fallback)
}
