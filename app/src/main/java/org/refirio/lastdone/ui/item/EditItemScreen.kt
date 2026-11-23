package org.refirio.lastdone.ui.item

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.refirio.lastdone.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditItemScreen(
    viewModel: EditItemViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val iconSuggestions by viewModel.iconSuggestions.collectAsStateWithLifecycle()
    val ready = state as? EditItemUiState.Ready
    val busy = ready?.operation != null || state == EditItemUiState.Saved || state == EditItemUiState.Deleted
    val focus = LocalFocusManager.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = busy) {}
    LaunchedEffect(state == EditItemUiState.Saved, state == EditItemUiState.Deleted) {
        when (state) {
            EditItemUiState.Saved -> onSaved()
            EditItemUiState.Deleted -> onDeleted()
            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.edit_item)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !busy) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).imePadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (val current = state) {
                EditItemUiState.Loading -> {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.edit_item_loading))
                }
                EditItemUiState.LoadFailed -> {
                    FormError(R.string.edit_item_load_error)
                    Button(onClick = viewModel::retryLoad) { Text(stringResource(R.string.retry)) }
                }
                EditItemUiState.Missing -> Text(stringResource(R.string.edit_item_missing))
                EditItemUiState.Saved, EditItemUiState.Deleted -> Unit
                is EditItemUiState.Ready -> {
                    ItemFields(
                        name = current.name,
                        icon = current.icon,
                        memo = current.memo.orEmpty(),
                        enabled = !busy,
                        error = current.fieldError,
                        onNameChange = viewModel::changeName,
                        onIconChange = viewModel::changeIcon,
                        iconSuggestions = iconSuggestions,
                        onMemoChange = viewModel::changeMemo,
                    )

                    if (current.failedOperation == EditItemOperation.Save) FormError(R.string.item_save_error)
                    Button(
                        onClick = {
                            focus.clearFocus()
                            viewModel.save()
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val label = if (current.operation == EditItemOperation.Save) R.string.item_saving else R.string.save
                        Text(stringResource(label))
                    }

                    HorizontalDivider()
                    if (current.failedOperation == EditItemOperation.Delete) FormError(R.string.delete_item_error)
                    OutlinedButton(
                        onClick = {
                            focus.clearFocus()
                            confirmDelete = true
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        val label = if (current.operation == EditItemOperation.Delete) R.string.item_deleting else R.string.delete_item
                        Text(stringResource(label))
                    }
                }
            }
        }
    }

    if (confirmDelete && ready != null && !busy) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_item_question)) },
            text = { Text(stringResource(R.string.delete_item_explanation)) },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) {
                    Text(stringResource(R.string.confirm_delete), color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}
