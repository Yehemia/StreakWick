package id.streakwick.app.ui.screens.targets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.streakwick.app.R
import id.streakwick.app.data.backup.BackupImportMode
import id.streakwick.app.data.db.entity.TargetEntity
import id.streakwick.app.data.domain.ChatPriorityOrder
import id.streakwick.app.data.domain.MessageMode
import id.streakwick.app.data.domain.TargetLimits
import id.streakwick.app.data.domain.TargetType
import id.streakwick.app.data.domain.healthLevel
import id.streakwick.app.data.domain.primaryLabel
import id.streakwick.app.ui.components.HealthStatusRow
import id.streakwick.app.ui.components.StreakFilterChip
import id.streakwick.app.ui.components.StreakPrimaryButton
import id.streakwick.app.ui.components.StreakSecondaryButton
import id.streakwick.app.ui.components.StreakSwitch
import id.streakwick.app.ui.components.StreakTextButton
import id.streakwick.app.ui.components.StreakTextField
import id.streakwick.app.ui.components.TargetTypeBadge
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme
import id.streakwick.app.ui.util.DateTimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TargetsScreen(
    viewModel: TargetsViewModel,
    onForceSendTarget: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = StreakTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<TargetEntity?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<TargetEntity?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = viewModel.exportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                        writer.write(json)
                    }
                }
                viewModel.showMessage(context.getString(R.string.targets_export_success))
            } catch (_: Exception) {
                viewModel.showMessage(context.getString(R.string.targets_export_failed))
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        reader.readText()
                    }.orEmpty()
                }
                viewModel.onImportFileRead(raw)
            } catch (_: Exception) {
                viewModel.showMessage(context.getString(R.string.targets_import_invalid))
            }
        }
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
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = StreakDimens.Space16,
                    end = StreakDimens.Space16,
                    top = contentPadding.calculateTopPadding() + StreakDimens.Space16,
                    bottom = contentPadding.calculateBottomPadding() + 92.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.targets_title),
                            style = StreakTheme.text.titleL,
                            color = colors.blush100,
                            modifier = Modifier.weight(1f),
                        )
                        Row {
                            StreakTextButton(
                                label = stringResource(R.string.targets_import),
                                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            )
                            StreakTextButton(
                                label = stringResource(R.string.targets_export),
                                onClick = { exportLauncher.launch("streakwick-export.json") },
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(
                            R.string.targets_summary_counts,
                            uiState.activeCount,
                            uiState.friendCount,
                            uiState.groupCount,
                        ),
                        style = StreakTheme.text.label,
                        color = colors.rose300,
                    )
                }

                if (uiState.activeCount > TargetLimits.RECOMMENDED_ACTIVE_MAX) {
                    item {
                        Text(
                            text = stringResource(R.string.targets_active_recommendation_note),
                            style = StreakTheme.text.caption,
                            color = colors.statusWarn,
                        )
                    }
                }

                item {
                    Column(
                        modifier = Modifier.padding(top = StreakDimens.Space4, bottom = StreakDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                    ) {
                        Text(
                            text = stringResource(R.string.targets_priority_label),
                            style = StreakTheme.text.caption,
                            color = colors.rose300,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                            verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                        ) {
                            StreakFilterChip(
                                label = stringResource(R.string.priority_mixed),
                                selected = uiState.priorityOrder == ChatPriorityOrder.MIXED,
                                onClick = { viewModel.setPriorityOrder(ChatPriorityOrder.MIXED) },
                            )
                            StreakFilterChip(
                                label = stringResource(R.string.priority_friends_first),
                                selected = uiState.priorityOrder == ChatPriorityOrder.FRIENDS_FIRST,
                                onClick = { viewModel.setPriorityOrder(ChatPriorityOrder.FRIENDS_FIRST) },
                            )
                            StreakFilterChip(
                                label = stringResource(R.string.priority_groups_first),
                                selected = uiState.priorityOrder == ChatPriorityOrder.GROUPS_FIRST,
                                onClick = { viewModel.setPriorityOrder(ChatPriorityOrder.GROUPS_FIRST) },
                            )
                        }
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
                                    .padding(vertical = 40.dp),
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
                                    onClick = { viewModel.observeTargets() },
                                )
                            }
                        }
                    }

                    uiState.targets.isEmpty() -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(StreakDimens.CardShape)
                                    .background(colors.wine900)
                                    .padding(StreakDimens.Space24),
                                verticalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
                            ) {
                                Text(
                                    text = stringResource(R.string.targets_empty_body),
                                    style = StreakTheme.text.body,
                                    color = colors.rose300,
                                )
                                StreakPrimaryButton(
                                    label = stringResource(R.string.targets_add_button),
                                    icon = Icons.Rounded.Add,
                                    onClick = {
                                        viewModel.clearSheetError()
                                        editingTarget = null
                                        showEditorSheet = true
                                    },
                                )
                            }
                        }
                    }

                    else -> {
                        // Flat list items inside LazyColumn (no tactile shadows per DESIGN.md section 4.3).
                        items(items = uiState.targets, key = { it.id }) { target ->
                            TargetListRow(
                                target = target,
                                onClick = {
                                    viewModel.clearSheetError()
                                    editingTarget = target
                                    showEditorSheet = true
                                },
                                onToggleEnabled = { enabled -> viewModel.setTargetEnabled(target.id, enabled) },
                            )
                        }
                    }
                }
            }
        }

        if (!uiState.isLoading && uiState.targets.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = StreakDimens.Space16,
                        bottom = contentPadding.calculateBottomPadding() + StreakDimens.Space16,
                    ),
            ) {
                StreakPrimaryButton(
                    label = stringResource(R.string.targets_add_button),
                    icon = Icons.Rounded.Add,
                    onClick = {
                        viewModel.clearSheetError()
                        editingTarget = null
                        showEditorSheet = true
                    },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = StreakDimens.Space16,
                    end = StreakDimens.Space16,
                    bottom = contentPadding.calculateBottomPadding() + 80.dp,
                ),
        )
    }

    if (showEditorSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                viewModel.clearSheetError()
                showEditorSheet = false
            },
            sheetState = sheetState,
            containerColor = colors.wine900,
        ) {
            TargetEditorSheetContent(
                existing = editingTarget,
                errorMessage = uiState.sheetError,
                onSave = { type, username, displayName, mode, customMessage ->
                    viewModel.saveTarget(
                        existing = editingTarget,
                        type = type,
                        rawUsername = username,
                        rawDisplayName = displayName,
                        messageMode = mode,
                        rawCustomMessage = customMessage,
                        onSuccess = { showEditorSheet = false },
                    )
                },
                onForceSend = { target ->
                    showEditorSheet = false
                    onForceSendTarget(target.id)
                },
                onDeleteRequest = { target ->
                    showEditorSheet = false
                    deleteConfirmTarget = target
                },
            )
        }
    }

    deleteConfirmTarget?.let { target ->
        val label = target.primaryLabel()
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            containerColor = colors.wine900,
            title = {
                Text(
                    text = stringResource(R.string.targets_delete_dialog_title, label),
                    style = StreakTheme.text.titleM,
                    color = colors.blush100,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.targets_delete_dialog_body, label),
                    style = StreakTheme.text.body,
                    color = colors.rose300,
                )
            },
            confirmButton = {
                StreakTextButton(
                    label = stringResource(R.string.action_delete),
                    color = colors.statusBad,
                    onClick = {
                        viewModel.deleteTarget(target)
                        deleteConfirmTarget = null
                    },
                )
            },
            dismissButton = {
                StreakTextButton(
                    label = stringResource(R.string.action_cancel),
                    onClick = { deleteConfirmTarget = null },
                )
            },
        )
    }

    if (uiState.pendingImportJson != null) {
        AlertDialog(
            onDismissRequest = { viewModel.cancelPendingImport() },
            containerColor = colors.wine900,
            title = {
                Text(
                    text = stringResource(R.string.targets_import_dialog_title),
                    style = StreakTheme.text.titleM,
                    color = colors.blush100,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.targets_import_dialog_body),
                    style = StreakTheme.text.body,
                    color = colors.rose300,
                )
            },
            confirmButton = {
                StreakTextButton(
                    label = stringResource(R.string.targets_import_merge),
                    color = colors.blush100,
                    onClick = { viewModel.confirmImport(BackupImportMode.MERGE_SKIP_EXISTING) },
                )
            },
            dismissButton = {
                Row {
                    StreakTextButton(
                        label = stringResource(R.string.targets_import_replace),
                        color = colors.statusWarn,
                        onClick = { viewModel.confirmImport(BackupImportMode.REPLACE_ALL) },
                    )
                    StreakTextButton(
                        label = stringResource(R.string.action_cancel),
                        onClick = { viewModel.cancelPendingImport() },
                    )
                }
            },
        )
    }
}

@Composable
private fun TargetListRow(
    target: TargetEntity,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
) {
    val colors = StreakTheme.colors
    val targetType = TargetType.fromWire(target.type)
    val messageMode = MessageMode.fromWire(target.messageMode)

    val subtitleText = buildString {
        if (targetType == TargetType.DM) {
            append("@${target.username} · ")
        }
        if (messageMode == MessageMode.CUSTOM && !target.customMessage.isNullOrBlank()) {
            append(stringResource(R.string.targets_custom_msg_preview, target.customMessage))
        } else {
            append(stringResource(R.string.targets_random_msg_label))
        }
    }

    val healthDetail = when {
        target.consecutiveFailures > 0 -> stringResource(R.string.targets_fail_count, target.consecutiveFailures)
        target.lastSentAtEpochMs != null -> stringResource(
            R.string.targets_last_sent_clock,
            DateTimeFormatters.formatClock(target.lastSentAtEpochMs),
        )
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StreakDimens.RowShape)
            .background(colors.wine900)
            .clickable(onClick = onClick)
            .padding(StreakDimens.Space16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space12),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = target.primaryLabel(),
                    style = StreakTheme.text.bodyStrong,
                    color = if (target.isEnabled) colors.blush100 else colors.rose300,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TargetTypeBadge(type = targetType)
            }
            Text(
                text = subtitleText,
                style = StreakTheme.text.caption,
                color = colors.rose300,
            )
            HealthStatusRow(
                health = target.healthLevel(),
                detailText = healthDetail,
                isDisabled = !target.isEnabled,
            )
        }
        StreakSwitch(
            checked = target.isEnabled,
            onCheckedChange = onToggleEnabled,
            contentDescriptionLabel = target.primaryLabel(),
        )
    }
}

@Composable
private fun TargetEditorSheetContent(
    existing: TargetEntity?,
    errorMessage: String?,
    onSave: (TargetType, String, String, MessageMode, String?) -> Unit,
    onForceSend: (TargetEntity) -> Unit,
    onDeleteRequest: (TargetEntity) -> Unit,
) {
    val colors = StreakTheme.colors
    var selectedType by remember(existing) {
        mutableStateOf(existing?.let { TargetType.fromWire(it.type) } ?: TargetType.DM)
    }
    var username by remember(existing) { mutableStateOf(existing?.username.orEmpty()) }
    var displayName by remember(existing) { mutableStateOf(existing?.displayName.orEmpty()) }
    var messageMode by remember(existing) {
        mutableStateOf(existing?.let { MessageMode.fromWire(it.messageMode) } ?: MessageMode.GLOBAL_RANDOM)
    }
    var customMessage by remember(existing) { mutableStateOf(existing?.customMessage.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StreakDimens.Space16, vertical = StreakDimens.Space8)
            .padding(bottom = StreakDimens.Space32),
        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space16),
    ) {
        Text(
            text = stringResource(
                if (existing == null) R.string.targets_sheet_add_title else R.string.targets_sheet_edit_title,
            ),
            style = StreakTheme.text.titleM,
            color = colors.blush100,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8)) {
            StreakFilterChip(
                label = stringResource(R.string.targets_type_friend),
                selected = selectedType == TargetType.DM,
                onClick = { selectedType = TargetType.DM },
            )
            StreakFilterChip(
                label = stringResource(R.string.targets_type_group),
                selected = selectedType == TargetType.GROUP,
                onClick = { selectedType = TargetType.GROUP },
            )
        }

        if (selectedType == TargetType.DM) {
            StreakTextField(
                label = stringResource(R.string.targets_field_username),
                value = username,
                onValueChange = { username = it },
                placeholder = stringResource(R.string.targets_field_username_hint),
                supportingText = stringResource(R.string.targets_field_username_help),
            )
            StreakTextField(
                label = stringResource(R.string.targets_field_display_name_optional),
                value = displayName,
                onValueChange = { displayName = it },
                placeholder = stringResource(R.string.targets_field_display_name_hint),
            )
        } else {
            StreakTextField(
                label = stringResource(R.string.targets_field_group_name),
                value = displayName,
                onValueChange = { displayName = it },
                placeholder = stringResource(R.string.targets_field_group_name_hint),
                supportingText = stringResource(R.string.targets_field_group_name_help),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8)) {
            Text(
                text = stringResource(R.string.targets_field_message_source),
                style = StreakTheme.text.label,
                color = colors.rose300,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8)) {
                StreakFilterChip(
                    label = stringResource(R.string.targets_mode_random),
                    selected = messageMode == MessageMode.GLOBAL_RANDOM,
                    onClick = { messageMode = MessageMode.GLOBAL_RANDOM },
                )
                StreakFilterChip(
                    label = stringResource(R.string.targets_mode_custom),
                    selected = messageMode == MessageMode.CUSTOM,
                    onClick = { messageMode = MessageMode.CUSTOM },
                )
            }
        }

        if (messageMode == MessageMode.CUSTOM) {
            StreakTextField(
                label = stringResource(R.string.targets_field_custom_message),
                value = customMessage,
                onValueChange = { customMessage = it.take(TargetLimits.MAX_MESSAGE_LENGTH) },
                placeholder = stringResource(R.string.targets_field_custom_message_hint),
                singleLine = false,
                maxLines = 3,
                supportingText = "${customMessage.length}/${TargetLimits.MAX_MESSAGE_LENGTH}",
            )
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = StreakTheme.text.label,
                color = colors.statusBad,
            )
        }

        StreakPrimaryButton(
            label = stringResource(R.string.action_save),
            onClick = {
                onSave(
                    selectedType,
                    username,
                    displayName,
                    messageMode,
                    if (messageMode == MessageMode.CUSTOM) customMessage else null,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )

        if (existing != null) {
            StreakSecondaryButton(
                label = stringResource(R.string.targets_send_now_single),
                icon = Icons.AutoMirrored.Rounded.Send,
                onClick = { onForceSend(existing) },
                modifier = Modifier.fillMaxWidth(),
            )
            StreakTextButton(
                label = stringResource(R.string.action_delete),
                color = colors.statusBad,
                onClick = { onDeleteRequest(existing) },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}
