package org.refirio.lastdone.ui.deleted

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.collectLatest
import org.refirio.lastdone.R

private val timestampFormat = DateTimeFormatter.ofPattern("uuuu年M月d日 HH:mm:ss", Locale.JAPAN)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecentlyDeletedScreen(viewModel: RecentlyDeletedViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var action by rememberSaveable { mutableStateOf<DeletedItemAction?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDeletedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedName by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collectLatest { message ->
            val label = when (message) {
                DeletedItemMessage.Restored -> R.string.deleted_item_restored
                DeletedItemMessage.Deleted -> R.string.deleted_item_permanently_deleted
                DeletedItemMessage.Stale -> R.string.deleted_item_stale
                DeletedItemMessage.Expired -> R.string.deleted_item_expired
                DeletedItemMessage.Unavailable -> R.string.deleted_item_unavailable
                DeletedItemMessage.RestoreFailed -> R.string.deleted_item_restore_failed
                DeletedItemMessage.DeleteFailed -> R.string.deleted_item_delete_failed
            }
            snackbar.showSnackbar(resources.getString(label))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recently_deleted)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            when (val current = state) {
                RecentlyDeletedState.Loading -> item { CircularProgressIndicator() }
                RecentlyDeletedState.Empty -> item {
                    Column(
                        modifier = Modifier.padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(stringResource(R.string.recently_deleted_empty), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.recently_deleted_empty_description),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                RecentlyDeletedState.Error -> item {
                    Text(stringResource(R.string.recently_deleted_error), modifier = Modifier.padding(top = 16.dp))
                    TextButton(onClick = viewModel::retryLoad) { Text(stringResource(R.string.retry)) }
                }
                is RecentlyDeletedState.Loaded -> {
                    items(current.items, key = { it.id }) { deleted ->
                        DeletedItemRow(deleted, current.zone, busy) { selectedAction ->
                            selectedId = deleted.id
                            selectedDeletedAt = deleted.deletedAt.toEpochMilli()
                            selectedName = deleted.name
                            action = selectedAction
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    val confirmation = action
    val id = selectedId
    val deletedAt = selectedDeletedAt
    if (confirmation != null && id != null && deletedAt != null) {
        val restore = confirmation == DeletedItemAction.Restore
        AlertDialog(
            onDismissRequest = { action = null },
            title = {
                val title = if (restore) R.string.deleted_item_restore_question else R.string.deleted_item_delete_question
                Text(stringResource(title, selectedName))
            },
            text = {
                if (!restore) Text(stringResource(R.string.deleted_item_delete_explanation))
            },
            dismissButton = {
                TextButton(onClick = { action = null }) { Text(stringResource(R.string.cancel)) }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        action = null
                        viewModel.confirm(confirmation, id, Instant.ofEpochMilli(deletedAt))
                    },
                ) {
                    if (restore) Text(stringResource(R.string.confirm_restore_item))
                    else Text(stringResource(R.string.confirm_permanently_delete_item), color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@Composable
private fun DeletedItemRow(
    item: DeletedItem,
    zone: ZoneId,
    busy: Boolean,
    onAction: (DeletedItemAction) -> Unit,
) {
    Column(
        modifier = Modifier.testTag("deleted-item-${item.id}").padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.icon == null) Icon(painterResource(R.drawable.ic_event), contentDescription = null)
            else Text(item.icon, style = MaterialTheme.typography.titleLarge)
            Text(item.name, style = MaterialTheme.typography.titleMedium)
        }
        Text(stringResource(R.string.deleted_item_timestamp, timestampFormat.format(item.deletedAt.atZone(zone))))
        Text(stringResource(R.string.deleted_item_deadline, timestampFormat.format(item.deadline.atZone(zone))))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = !busy, onClick = { onAction(DeletedItemAction.Restore) }) {
                Text(stringResource(R.string.restore_item))
            }
            TextButton(enabled = !busy, onClick = { onAction(DeletedItemAction.Delete) }) {
                Text(stringResource(R.string.permanently_delete_item))
            }
        }
    }
}
