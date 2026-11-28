package org.refirio.lastdone.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.net.toUri
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.refirio.lastdone.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    viewModel: HomeViewModel,
    maintenanceFailed: Boolean,
    onRetry: () -> Unit,
    onRetryMaintenance: () -> Unit,
    onAddItem: () -> Unit,
    onOpenItem: (String) -> Unit,
    onOpenRecentlyDeleted: () -> Unit,
    launchExternalActivity: (Intent) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val drag = remember(viewModel, listState) { HomeDragGesture(listState, viewModel) }
    val loaded = state as? HomeUiState.Loaded
    val draggedId = loaded?.draggedId
    val saving = loaded?.savingOrder == true
    val canReorder = (loaded?.items?.size ?: 0) > 1
    val density = LocalDensity.current
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    DisposableEffect(drag) {
        onDispose { viewModel.cancelDrag() }
    }
    LaunchedEffect(draggedId) {
        if (draggedId == null) drag.clear()
    }
    LaunchedEffect(drag.activeId) {
        if (drag.activeId != null) {
            drag.autoScroll(with(density) { 64.dp.toPx() }, with(density) { 900.dp.toPx() })
        }
    }
    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collectLatest { message ->
            val label = when (message) {
                OrderMessage.ListChanged -> R.string.reorder_list_changed
                OrderMessage.SaveFailed -> R.string.reorder_save_failed
            }
            snackbar.showSnackbar(resources.getString(label))
        }
    }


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
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.privacy_policy)) },
                            onClick = {
                                menuOpen = false
                                val url = resources.getString(R.string.privacy_policy_url).toUri()
                                val error = try {
                                    launchExternalActivity(Intent(Intent.ACTION_VIEW, url))
                                    null
                                } catch (_: ActivityNotFoundException) {
                                    R.string.privacy_policy_no_handler
                                } catch (_: SecurityException) {
                                    R.string.privacy_policy_open_failed
                                }
                                if (error != null) {
                                    scope.launch { snackbar.showSnackbar(resources.getString(error)) }
                                }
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
        snackbarHost = { SnackbarHost(snackbar) },
    ) { insets ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(insets).testTag("home-item-list")
                .then(if (canReorder) with(drag) { Modifier.reorderOnLongPress() } else Modifier),
            contentPadding = PaddingValues(bottom = 88.dp),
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
                    if (canReorder) {
                        item {
                            Text(
                                stringResource(R.string.reorder_hint),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                        val active = draggedId == item.id
                        val modifier = if (active) {
                            Modifier.zIndex(1f).graphicsLayer { translationY = drag.translation(item.id) }
                        } else {
                            Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                        }
                        val actions = if (canReorder && draggedId == null && !saving) {
                            val moveUp = stringResource(R.string.reorder_move_up)
                            val moveDown = stringResource(R.string.reorder_move_down)
                            buildList {
                                if (index > 0) add(CustomAccessibilityAction(moveUp) { viewModel.moveItem(item.id, -1) })
                                if (index < state.items.lastIndex) {
                                    add(CustomAccessibilityAction(moveDown) { viewModel.moveItem(item.id, 1) })
                                }
                            }
                        } else emptyList()
                        Column(modifier) {
                            HomeItemRow(
                                item = item,
                                clickEnabled = draggedId == null && !saving,
                                active = active,
                                actions = actions,
                                onClick = { onOpenItem(item.id) },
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
private fun HomeItemRow(
    item: HomeItem,
    clickEnabled: Boolean,
    active: Boolean,
    actions: List<CustomAccessibilityAction>,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(enabled = clickEnabled, onClick = onClick)
            .semantics { customActions = actions },
        colors = ListItemDefaults.colors(
            containerColor = if (active) MaterialTheme.colorScheme.surfaceContainerHighest
            else MaterialTheme.colorScheme.surface,
        ),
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
