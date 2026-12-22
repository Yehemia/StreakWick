package id.streakwick.app.ui.screens.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.streakwick.app.R
import id.streakwick.app.data.db.entity.MessageTemplateEntity
import id.streakwick.app.data.domain.TargetLimits
import id.streakwick.app.ui.components.StreakPrimaryButton
import id.streakwick.app.ui.components.StreakSecondaryButton
import id.streakwick.app.ui.components.StreakSwitch
import id.streakwick.app.ui.components.StreakTextButton
import id.streakwick.app.ui.components.StreakTextField
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme

@Composable
fun MessagePoolScreen(
    viewModel: MessagePoolViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = StreakTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MessageTemplateEntity?>(null) }
    var deletingItem by remember { mutableStateOf<MessageTemplateEntity?>(null) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedback()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.wine950),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.messages_title),
                        style = StreakTheme.text.titleM,
                        color = colors.blush100,
                    )
                    Text(
                        text = stringResource(R.string.messages_active_summary, uiState.activeCount, uiState.items.size),
                        style = StreakTheme.text.caption,
                        color = colors.rose300,
                    )
                }
                StreakTextButton(
                    label = stringResource(R.string.messages_restore_short),
                    onClick = { showRestoreDialog = true },
                    color = colors.rose300,
                )
            }

            when {
                uiState.isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(StreakDimens.Space16),
                        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                    ) {
                        repeat(5) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(StreakDimens.RowShape)
                                    .background(colors.wine900)
                                    .padding(vertical = 28.dp),
                            )
                        }
                    }
                }

                uiState.errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(StreakDimens.Space24),
                        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space16, Alignment.CenterVertically),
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
                            onClick = { viewModel.loadMessages() },
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            start = StreakDimens.Space16,
                            end = StreakDimens.Space16,
                            top = StreakDimens.Space16,
                            bottom = 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
                    ) {
                        if (uiState.items.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.messages_empty),
                                    style = StreakTheme.text.body,
                                    color = colors.rose300,
                                    modifier = Modifier.padding(vertical = StreakDimens.Space24),
                                )
                            }
                        } else {
                            // Flat rows inside LazyColumn (no tactile shadow per DESIGN.md section 4.3).
                            items(items = uiState.items, key = { it.id }) { item ->
                                MessagePoolRow(
                                    item = item,
                                    onEdit = { editingItem = item },
                                    onToggleEnabled = { enabled -> viewModel.setEnabled(item, enabled) },
                                    onDelete = { deletingItem = item },
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(StreakDimens.Space16),
        ) {
            StreakPrimaryButton(
                label = stringResource(R.string.messages_add_button),
                icon = Icons.Rounded.Add,
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 84.dp, start = StreakDimens.Space16, end = StreakDimens.Space16),
        )
    }

    if (showAddDialog) {
        MessageEditorDialog(
            title = stringResource(R.string.messages_add_dialog_title),
            initialText = "",
            onDismiss = { showAddDialog = false },
            onSave = { text ->
                viewModel.addMessage(text)
                showAddDialog = false
            },
        )
    }

    editingItem?.let { current ->
        MessageEditorDialog(
            title = stringResource(R.string.messages_edit_dialog_title),
            initialText = current.content,
            onDismiss = { editingItem = null },
            onSave = { text ->
                viewModel.updateMessage(current, text)
                editingItem = null
            },
        )
    }

    deletingItem?.let { current ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            containerColor = colors.wine900,
            title = {
                Text(
                    text = stringResource(R.string.messages_delete_dialog_title),
                    style = StreakTheme.text.titleM,
                    color = colors.blush100,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.messages_delete_dialog_body, current.content),
                    style = StreakTheme.text.body,
                    color = colors.rose300,
                )
            },
            confirmButton = {
                StreakTextButton(
                    label = stringResource(R.string.action_delete),
                    color = colors.statusBad,
                    onClick = {
                        viewModel.deleteMessage(current)
                        deletingItem = null
                    },
                )
            },
            dismissButton = {
                StreakTextButton(
                    label = stringResource(R.string.action_cancel),
                    onClick = { deletingItem = null },
                )
            },
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            containerColor = colors.wine900,
            title = {
                Text(
                    text = stringResource(R.string.messages_restore_dialog_title),
                    style = StreakTheme.text.titleM,
                    color = colors.blush100,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.messages_restore_dialog_body),
                    style = StreakTheme.text.body,
                    color = colors.rose300,
                )
            },
            confirmButton = {
                StreakTextButton(
                    label = stringResource(R.string.messages_restore_confirm),
                    color = colors.blush100,
                    onClick = {
                        viewModel.restoreDefaults()
                        showRestoreDialog = false
                    },
                )
            },
            dismissButton = {
                StreakTextButton(
                    label = stringResource(R.string.action_cancel),
                    onClick = { showRestoreDialog = false },
                )
            },
        )
    }
}

@Composable
private fun MessagePoolRow(
    item: MessageTemplateEntity,
    onEdit: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = StreakTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StreakDimens.RowShape)
            .background(colors.wine900)
            .clickable(onClick = onEdit)
            .padding(start = StreakDimens.Space16, end = StreakDimens.Space8, top = StreakDimens.Space8, bottom = StreakDimens.Space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space8),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.content,
                style = StreakTheme.text.body,
                color = if (item.isEnabled) colors.blush100 else colors.rose300,
            )
            Text(
                text = stringResource(
                    if (item.isBuiltIn) R.string.messages_source_builtin else R.string.messages_source_custom,
                ),
                style = StreakTheme.text.caption,
                color = colors.rose300,
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(StreakDimens.MinTouchTarget),
        ) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.action_delete),
                tint = colors.rose300,
                modifier = Modifier.size(20.dp),
            )
        }
        StreakSwitch(
            checked = item.isEnabled,
            onCheckedChange = onToggleEnabled,
            contentDescriptionLabel = item.content,
        )
    }
}

@Composable
private fun MessageEditorDialog(
    title: String,
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val colors = StreakTheme.colors
    var draft by remember(initialText) { mutableStateOf(initialText) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.wine900,
        title = {
            Text(
                text = title,
                style = StreakTheme.text.titleM,
                color = colors.blush100,
            )
        },
        text = {
            StreakTextField(
                label = stringResource(R.string.messages_field_label),
                value = draft,
                onValueChange = { next ->
                    draft = next.take(TargetLimits.MAX_MESSAGE_LENGTH)
                    errorText = null
                },
                placeholder = stringResource(R.string.messages_field_placeholder),
                singleLine = false,
                maxLines = 4,
                errorText = errorText,
                supportingText = "${draft.length}/${TargetLimits.MAX_MESSAGE_LENGTH}",
            )
        },
        confirmButton = {
            StreakTextButton(
                label = stringResource(R.string.action_save),
                color = colors.blush100,
                onClick = {
                    if (draft.trim().isEmpty()) {
                        errorText = "Isi variasi pesan tidak boleh kosong."
                    } else {
                        onSave(draft.trim())
                    }
                },
            )
        },
        dismissButton = {
            StreakTextButton(
                label = stringResource(R.string.action_cancel),
                onClick = onDismiss,
            )
        },
    )
}
