package org.refirio.lastdone.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.flow.collectLatest
import org.refirio.lastdone.R
import org.refirio.lastdone.ui.components.DateSelectionDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailScreen(
    viewModel: DetailViewModel,
    currentDate: () -> LocalDate,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val writing by viewModel.writing.collectAsStateWithLifecycle()
    val dateSaveResult by viewModel.dateSaveResult.collectAsStateWithLifecycle()
    val busy = writing != null
    var dialog by rememberSaveable { mutableStateOf<HistoryDialog?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var initialEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collectLatest { message ->
            val label = when (message) {
                DetailMessage.Recorded -> R.string.recorded_today
                DetailMessage.Duplicate -> R.string.today_already_recorded
                DetailMessage.RecordFailed -> R.string.record_today_error
                DetailMessage.DateSaved -> R.string.history_date_saved
                DetailMessage.DateSaveFailed -> R.string.history_date_save_failed
                DetailMessage.HistoryDeleted -> R.string.history_deleted
                DetailMessage.HistoryDeleteFailed -> R.string.history_delete_failed
                DetailMessage.HistoryMissing -> R.string.history_missing
                DetailMessage.FutureDate -> R.string.first_performed_date_error
            }
            snackbar.showSnackbar(resources.getString(label))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.item_detail)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    if (state is DetailUiState.Loaded) {
                        TextButton(onClick = onEdit, enabled = !busy) {
                            Text(stringResource(R.string.edit_item))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(16.dp),
        ) {
            when (val current = state) {
                DetailUiState.Loading -> item {
                    CircularProgressIndicator()
                }
                DetailUiState.LoadFailed -> item {
                    Text(stringResource(R.string.detail_load_error))
                    TextButton(onClick = viewModel::retryLoad) { Text(stringResource(R.string.retry)) }
                }
                DetailUiState.Missing -> item {
                    Text(stringResource(R.string.detail_item_missing))
                }
                is DetailUiState.Loaded -> {
                    item {
                        DetailSummary(current, writing, viewModel::recordToday) {
                            initialEpochDay = currentDate().toEpochDay()
                            selectedId = null
                            dialog = HistoryDialog.Add
                        }
                    }
                    item {
                        Text(
                            stringResource(R.string.performed_history),
                            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    if (current.history.isEmpty()) {
                        item { Text(stringResource(R.string.history_empty)) }
                    } else {
                        item {
                            Text(
                                stringResource(R.string.history_actions_hint),
                                modifier = Modifier.padding(bottom = 8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        items(current.history, key = { it.id }) { history ->
                            val date = history.performedAt
                            ListItem(
                                modifier = Modifier.clickable(
                                    enabled = !busy,
                                    role = Role.Button,
                                    onClickLabel = stringResource(R.string.history_row_action),
                                ) {
                                    selectedId = history.id
                                    initialEpochDay = date.toEpochDay()
                                    dialog = HistoryDialog.Actions
                                },
                                headlineContent = {
                                    Text(stringResource(R.string.calendar_date, date.year, date.monthValue, date.dayOfMonth))
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
    val loaded = state as? DetailUiState.Loaded
    val initial = initialEpochDay?.let(LocalDate::ofEpochDay)
    val id = selectedId
    val dismiss: () -> Unit = { if (viewModel.dismissDateEditor()) dialog = null }
    val detailUnavailable = state is DetailUiState.Missing || state is DetailUiState.LoadFailed
    LaunchedEffect(dateSaveResult, busy, detailUnavailable) {
        if (!busy && (dateSaveResult == DateSaveResult.Close || detailUnavailable)) dismiss()
    }
    val dateError = dateSaveResult as? DateSaveResult.Retry
    val errorRes = when (dateError?.error) {
        DateSaveError.Duplicate -> R.string.history_duplicate_date
        DateSaveError.Future -> R.string.first_performed_date_error
        DateSaveError.AddFailed -> R.string.record_today_error
        DateSaveError.ChangeFailed -> R.string.history_date_save_failed
        null -> null
    }
    val onSelectionChanged: (LocalDate?) -> Unit = { date ->
        if (dateError != null && date != dateError.date) viewModel.clearDateSaveError(dateError)
    }
    if (!detailUnavailable && initial != null) {
        when (dialog) {
            HistoryDialog.Add -> DateSelectionDialog(
                initialDate = initial,
                today = loaded?.today ?: currentDate(),
                currentDate = currentDate,
                onDismiss = dismiss,
                titleRes = R.string.history_add_date_title,
                confirmRes = R.string.history_add_date_confirm,
                saving = busy,
                errorRes = errorRes,
                onSelectionChanged = onSelectionChanged,
                onConfirm = viewModel::addHistory,
            )
            HistoryDialog.Actions -> HistoryActionsDialog(
                date = initial,
                onDismiss = dismiss,
                onChange = { dialog = HistoryDialog.Change },
                onDelete = { dialog = HistoryDialog.Delete },
            )
            HistoryDialog.Change -> if (id != null) {
                DateSelectionDialog(
                    initialDate = initial,
                    today = loaded?.today ?: currentDate(),
                    currentDate = currentDate,
                    onDismiss = dismiss,
                    titleRes = R.string.history_change_date_title,
                    confirmRes = R.string.history_change_date_confirm,
                    saving = busy,
                    errorRes = errorRes,
                    onSelectionChanged = onSelectionChanged,
                    onConfirm = { date -> viewModel.changeHistoryDate(id, date) },
                )
            }
            HistoryDialog.Delete -> if (id != null) {
                AlertDialog(
                    onDismissRequest = dismiss,
                    title = { Text(stringResource(R.string.history_delete_question)) },
                    text = { Text(stringResource(R.string.history_delete_explanation)) },
                    dismissButton = {
                        TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            dismiss()
                            viewModel.deleteHistory(id)
                        }) { Text(stringResource(R.string.confirm_delete_history), color = MaterialTheme.colorScheme.error) }
                    },
                )
            }
            null -> Unit
        }
    }
}

private enum class HistoryDialog { Add, Actions, Change, Delete }

@Composable
private fun HistoryActionsDialog(
    date: LocalDate,
    onDismiss: () -> Unit,
    onChange: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.calendar_date, date.year, date.monthValue, date.dayOfMonth)) },
        text = {
            Column {
                TextButton(onClick = onChange) { Text(stringResource(R.string.history_change_date)) }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.history_delete_action), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun DetailSummary(
    state: DetailUiState.Loaded,
    writing: HistoryWrite?,
    onRecord: () -> Unit,
    onAddDate: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ListItem(
            headlineContent = { Text(state.item.name, style = MaterialTheme.typography.headlineSmall) },
            leadingContent = {
                val icon = state.item.icon
                if (icon == null) Icon(painterResource(R.drawable.ic_event), contentDescription = null)
                else Text(icon, style = MaterialTheme.typography.titleLarge)
            },
        )
        state.item.memo?.takeIf { it.isNotEmpty() }?.let { memo ->
            val focusManager = LocalFocusManager.current
            var memoHasFocus by remember { mutableStateOf(false) }
            // Back clears selection focus before Navigation can pop the detail screen.
            BackHandler(enabled = memoHasFocus) { focusManager.clearFocus() }
            SelectionContainer(
                modifier = Modifier.onFocusChanged { memoHasFocus = it.hasFocus },
            ) {
                Text(memo)
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().testTag("detail-last-performed"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.last_performed_heading),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val date = state.latest
            Text(
                if (date == null) state.relativeDate else
                    stringResource(R.string.calendar_date, date.year, date.monthValue, date.dayOfMonth),
                style = MaterialTheme.typography.titleLarge,
            )
            if (date != null) {
                Text(
                    state.relativeDate,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Button(onClick = onRecord, enabled = writing == null, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (writing == HistoryWrite.Today) R.string.recording_today else R.string.record_today))
        }
        OutlinedButton(onClick = onAddDate, enabled = writing == null, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_history_by_date))
        }
    }
}
