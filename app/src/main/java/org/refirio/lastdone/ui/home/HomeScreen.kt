package org.refirio.lastdone.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.refirio.lastdone.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    maintenanceFailed: Boolean,
    onRetry: () -> Unit,
    onRetryMaintenance: () -> Unit,
    onAddItem: () -> Unit,
    onOpenItem: (String) -> Unit,
    onOpenRecentlyDeleted: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.app_name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_options))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.recently_deleted)) },
                            onClick = {
                                menuOpen = false
                                onOpenRecentlyDeleted()
                            },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddItem) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_item))
            }
        },
    ) { insets ->
        val direction = LocalLayoutDirection.current
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = insets.calculateStartPadding(direction),
                top = insets.calculateTopPadding(),
                end = insets.calculateEndPadding(direction),
                bottom = insets.calculateBottomPadding() + 88.dp,
            ),
        ) {
            if (maintenanceFailed) {
                item {
                    HomeMessage(stringResource(R.string.purge_error)) {
                        TextButton(onClick = onRetryMaintenance) { Text(stringResource(R.string.retry_maintenance)) }
                    }
                }
            }

            when (state) {
                HomeUiState.Loading -> item {
                    val label = stringResource(R.string.home_loading)
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
                    }
                }

                HomeUiState.Error -> item {
                    HomeMessage(stringResource(R.string.home_load_error)) {
                        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                    }
                }

                is HomeUiState.Loaded -> if (state.items.isEmpty()) {
                    item {
                        HomeMessage(stringResource(R.string.home_empty_title)) {
                            Text(stringResource(R.string.home_empty_description))
                            Button(onClick = onAddItem) { Text(stringResource(R.string.add_first_item)) }
                        }
                    }
                } else {
                    items(state.items, key = { it.id }) { item ->
                        HomeItemRow(item, onClick = { onOpenItem(item.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMessage(title: String, actions: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        actions()
    }
}

@Composable
private fun HomeItemRow(item: HomeItem, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(item.name) },
        leadingContent = {
            if (item.icon == null) {
                Icon(painterResource(R.drawable.ic_event), contentDescription = null)
            } else {
                Text(item.icon, style = MaterialTheme.typography.titleLarge)
            }
        },
        supportingContent = {
            Column {
                item.latestPerformedAt?.let { date ->
                    Text(stringResource(R.string.last_performed_date, date.year, date.monthValue, date.dayOfMonth))
                }
                Text(item.relativeDate)
            }
        },
    )
}
