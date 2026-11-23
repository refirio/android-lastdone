package org.refirio.lastdone.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.refirio.lastdone.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailScreen(viewModel: DetailViewModel, onBack: () -> Unit, onEdit: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collect { message ->
            val label = when (message) {
                DetailMessage.Recorded -> R.string.recorded_today
                DetailMessage.Duplicate -> R.string.today_already_recorded
                DetailMessage.RecordFailed -> R.string.record_today_error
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
                        TextButton(onClick = onEdit, enabled = !recording) {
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
                    item { DetailSummary(current, recording, viewModel::recordToday) }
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
                        items(current.history, key = { it.id }) { history ->
                            val date = history.performedAt
                            ListItem(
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
}

@Composable
private fun DetailSummary(state: DetailUiState.Loaded, recording: Boolean, onRecord: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ListItem(
            headlineContent = { Text(state.item.name, style = MaterialTheme.typography.headlineSmall) },
            leadingContent = {
                val icon = state.item.icon
                if (icon == null) Icon(painterResource(R.drawable.ic_event), contentDescription = null)
                else Text(icon, style = MaterialTheme.typography.titleLarge)
            },
        )
        state.item.memo?.takeIf { it.isNotEmpty() }?.let { Text(it) }
        state.latest?.let { date ->
            Text(stringResource(R.string.last_performed_date, date.year, date.monthValue, date.dayOfMonth))
        }
        Text(state.relativeDate)
        Button(onClick = onRecord, enabled = !recording, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (recording) R.string.recording_today else R.string.record_today))
        }
    }
}
