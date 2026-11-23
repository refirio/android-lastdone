package org.refirio.lastdone.ui.item

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import org.refirio.lastdone.R
import org.refirio.lastdone.ui.components.DateSelectionDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewItemScreen(
    viewModel: NewItemViewModel,
    currentDate: () -> LocalDate,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val iconSuggestions by viewModel.iconSuggestions.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    var showCalendar by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = !state.canEdit) {}
    LaunchedEffect(state.saved) {
        if (state.saved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_item)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = state.canEdit) {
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
            ItemFields(
                name = state.name,
                icon = state.icon,
                memo = state.memo,
                enabled = state.canEdit,
                error = when (state.error) {
                    NewItemError.BlankName -> ItemFieldError.BlankName
                    NewItemError.InvalidIcon -> ItemFieldError.InvalidIcon
                    else -> null
                },
                onNameChange = viewModel::changeName,
                onIconChange = viewModel::changeIcon,
                iconSuggestions = iconSuggestions,
                onMemoChange = viewModel::changeMemo,
                showNameExample = true,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                        value = state.firstPerformedAt != null,
                        enabled = state.canEdit,
                        role = Role.Switch,
                        onValueChange = viewModel::setFirstDateEnabled,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.record_first_performed_date), modifier = Modifier.weight(1f))
                    Switch(checked = state.firstPerformedAt != null, onCheckedChange = null, enabled = state.canEdit)
                }
                Text(
                    stringResource(R.string.first_performed_date_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.firstPerformedAt?.let { date ->
                    Text(stringResource(R.string.first_performed_date), style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            showCalendar = true
                        },
                        enabled = state.canEdit,
                    ) {
                        Text(stringResource(R.string.calendar_date, date.year, date.monthValue, date.dayOfMonth))
                    }
                }
            }
            if (state.error == NewItemError.FutureDate) FormError(R.string.first_performed_date_error)
            if (state.error == NewItemError.SaveFailed) FormError(R.string.item_save_error)

            Button(
                onClick = {
                    focusManager.clearFocus()
                    viewModel.save()
                },
                enabled = state.canEdit,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (state.saving) R.string.item_saving else R.string.save))
            }
        }
    }

    val selected = state.firstPerformedAt
    if (showCalendar && selected != null && state.canEdit) {
        DateSelectionDialog(
            initialDate = selected,
            today = today,
            currentDate = currentDate,
            onDismiss = { showCalendar = false },
            onConfirm = {
                viewModel.selectFirstDate(it)
                showCalendar = false
            },
        )
    }
}
