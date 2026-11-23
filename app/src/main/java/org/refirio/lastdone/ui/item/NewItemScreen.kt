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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import org.refirio.lastdone.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewItemScreen(viewModel: NewItemViewModel, onBack: () -> Unit, onSaved: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::changeName,
                label = { Text(stringResource(R.string.item_name_required)) },
                isError = state.error == NewItemError.BlankName,
                supportingText = if (state.error == NewItemError.BlankName) {
                    { Text(stringResource(R.string.item_name_error)) }
                } else null,
                singleLine = true,
                enabled = state.canEdit,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.icon,
                onValueChange = viewModel::changeIcon,
                label = { Text(stringResource(R.string.item_icon_optional)) },
                leadingIcon = if (state.icon.isBlank()) {
                    { Icon(painterResource(R.drawable.ic_event), contentDescription = null) }
                } else null,
                isError = state.error == NewItemError.InvalidIcon,
                supportingText = if (state.error == NewItemError.InvalidIcon) {
                    { Text(stringResource(R.string.item_icon_error)) }
                } else null,
                singleLine = true,
                enabled = state.canEdit,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.memo,
                onValueChange = viewModel::changeMemo,
                label = { Text(stringResource(R.string.item_memo_optional)) },
                minLines = 3,
                enabled = state.canEdit,
                modifier = Modifier.fillMaxWidth(),
            )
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
                Text(stringResource(R.string.first_performed_date), modifier = Modifier.weight(1f))
                Switch(checked = state.firstPerformedAt != null, onCheckedChange = null, enabled = state.canEdit)
            }
            state.firstPerformedAt?.let { date ->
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
        key(today) {
            FirstDateDialog(
                selected = selected.coerceAtMost(today),
                today = today,
                onDismiss = { showCalendar = false },
                onConfirm = {
                    viewModel.selectFirstDate(it)
                    showCalendar = false
                },
            )
        }
    }
}

@Composable
private fun FormError(message: Int) {
    Text(
        text = stringResource(message),
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FirstDateDialog(
    selected: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val allowedDates = remember(today) { PastAndPresentDates(today) }
    val defaultYears = DatePickerDefaults.YearRange
    val yearRange = minOf(defaultYears.first, selected.year)..maxOf(defaultYears.last, today.year)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = selected.toPickerMillis(),
        yearRange = yearRange,
        selectableDates = allowedDates,
    )
    val candidate = state.selectedDateMillis?.toPickerDate()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { candidate?.let(onConfirm) },
                enabled = candidate != null && !candidate.isAfter(today),
            ) { Text(stringResource(R.string.confirm_date)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) {
        DatePicker(state = state)
    }
}
