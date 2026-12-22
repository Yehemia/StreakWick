package id.streakwick.app.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import id.streakwick.app.data.db.entity.RunLogItemEntity
import id.streakwick.app.data.domain.RunStatus
import id.streakwick.app.data.domain.TargetType
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.ui.components.SemanticStatusChip
import id.streakwick.app.ui.components.TargetTypeBadge
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme
import id.streakwick.app.ui.util.DateTimeFormatters

@Composable
fun HistoryDetailScreen(
    runLogId: Long,
    viewModel: HistoryViewModel,
    onBack: () -> Unit,
) {
    val detail by viewModel.observeDetail(runLogId).collectAsState(initial = null)
    val colors = StreakTheme.colors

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
                text = stringResource(R.string.history_detail_title),
                style = StreakTheme.text.titleM,
                color = colors.blush100,
            )
        }

        val current = detail
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(StreakDimens.Space24),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.state_loading),
                    style = StreakTheme.text.body,
                    color = colors.rose300,
                )
            }
        } else {
            val runLog = current.runLog
            val status = RunStatus.fromWire(runLog.status)
            val (statusIcon, statusColor, statusText) = runStatusVisual(status)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                contentPadding = PaddingValues(StreakDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StreakDimens.CardShape)
                            .background(colors.wine900)
                            .padding(StreakDimens.Space16),
                        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = DateTimeFormatters.formatRelativeDayAndClock(runLog.startedAtEpochMs),
                                style = StreakTheme.text.titleM,
                                color = colors.blush100,
                            )
                            SemanticStatusChip(label = statusText, icon = statusIcon, color = statusColor)
                        }
                        Text(
                            text = "${triggerLabel(TriggerSource.fromWire(runLog.triggerSource))} · " +
                                stringResource(R.string.history_sent_fraction, runLog.sentCount, runLog.totalEligible),
                            style = StreakTheme.text.label,
                            color = colors.rose300,
                        )
                        if (runLog.skippedAlreadySentCount > 0) {
                            Text(
                                text = stringResource(R.string.history_skipped_count, runLog.skippedAlreadySentCount),
                                style = StreakTheme.text.caption,
                                color = colors.rose300,
                            )
                        }
                        if (!runLog.summaryNote.isNullOrBlank()) {
                            Text(
                                text = runLog.summaryNote,
                                style = StreakTheme.text.body,
                                color = colors.blush100,
                            )
                        }
                    }
                }

                if (current.items.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.history_detail_targets_header),
                            style = StreakTheme.text.label,
                            color = colors.rose300,
                            modifier = Modifier.padding(top = StreakDimens.Space8),
                        )
                    }
                    items(items = current.items, key = { it.id }) { item ->
                        HistoryDetailItemRow(item = item)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryDetailItemRow(item: RunLogItemEntity) {
    val colors = StreakTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StreakDimens.RowShape)
            .background(colors.wine900)
            .padding(StreakDimens.Space16),
        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = item.targetLabel,
                    style = StreakTheme.text.bodyStrong,
                    color = colors.blush100,
                )
                TargetTypeBadge(type = TargetType.fromWire(item.targetType))
            }
            if (item.success) {
                SemanticStatusChip(
                    label = stringResource(R.string.status_sent),
                    icon = Icons.Rounded.CheckCircle,
                    color = colors.statusOk,
                )
            } else {
                SemanticStatusChip(
                    label = stringResource(R.string.status_failed),
                    icon = Icons.Rounded.Cancel,
                    color = colors.statusBad,
                )
            }
        }
        if (!item.messageSent.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.history_item_message, item.messageSent),
                style = StreakTheme.text.caption,
                color = colors.rose300,
            )
        }
        Text(
            text = stringResource(
                R.string.history_item_meta,
                DateTimeFormatters.formatClock(item.timestampEpochMs),
                item.attemptsUsed,
            ),
            style = StreakTheme.text.caption,
            color = colors.rose300,
        )
        if (!item.success) {
            Text(
                text = HistoryViewModel.readableErrorMessage(item.errorCode, item.errorMessage),
                style = StreakTheme.text.label,
                color = colors.statusBad,
            )
        }
    }
}
