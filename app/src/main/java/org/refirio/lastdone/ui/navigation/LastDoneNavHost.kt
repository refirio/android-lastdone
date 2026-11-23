package org.refirio.lastdone.ui.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import java.time.LocalDate
import kotlinx.coroutines.flow.StateFlow
import org.refirio.lastdone.R
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.ui.home.HomeScreen
import org.refirio.lastdone.ui.home.HomeViewModel
import org.refirio.lastdone.ui.item.EditItemScreen
import org.refirio.lastdone.ui.item.EditItemViewModel
import org.refirio.lastdone.ui.item.NewItemScreen
import org.refirio.lastdone.ui.item.NewItemViewModel

private const val HOME = "home"
private const val ADD = "add"
private const val DETAIL = "detail"
private const val EDIT = "edit"
private const val DELETED = "deleted"
private const val ITEM_ID = "itemId"

@Composable
fun LastDoneNavHost(
    loadRepository: suspend () -> LastDoneRepository,
    dateChanges: StateFlow<Long>,
    maintenanceFailed: StateFlow<Boolean>,
    retryMaintenance: () -> Unit,
    currentDate: () -> LocalDate = { LocalDate.now() },
) {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }

    NavHost(navController = nav, startDestination = HOME) {
        composable(HOME) {
            val home: HomeViewModel = viewModel(factory = viewModelFactory {
                initializer { HomeViewModel(loadRepository, dateChanges) }
            })
            val state by home.uiState.collectAsStateWithLifecycle()
            val purgeError by maintenanceFailed.collectAsStateWithLifecycle()
            HomeScreen(
                state = state,
                maintenanceFailed = purgeError,
                onRetry = home::retry,
                onRetryMaintenance = retryMaintenance,
                onAddItem = { nav.navigate(ADD) { launchSingleTop = true } },
                onOpenItem = { id -> nav.navigate("$DETAIL/${Uri.encode(id)}") { launchSingleTop = true } },
                onOpenRecentlyDeleted = { nav.navigate(DELETED) { launchSingleTop = true } },
            )
        }

        composable(ADD) { entry ->
            val form: NewItemViewModel = viewModel(factory = viewModelFactory {
                initializer { NewItemViewModel(loadRepository, dateChanges, currentDate) }
            })
            NewItemScreen(
                viewModel = form,
                onBack = back,
                onSaved = { if (nav.currentBackStackEntry == entry) back() },
            )
        }

        composable(
            "$DETAIL/{$ITEM_ID}",
            arguments = listOf(navArgument(ITEM_ID) { type = NavType.StringType }),
        ) { entry ->
            val id = requireNotNull(entry.arguments?.getString(ITEM_ID))
            PlaceholderScreen(R.string.item_detail, back, id) {
                nav.navigate("$EDIT/${Uri.encode(id)}") { launchSingleTop = true }
            }
        }

        composable(
            "$EDIT/{$ITEM_ID}",
            arguments = listOf(navArgument(ITEM_ID) { type = NavType.StringType }),
        ) { entry ->
            val id = requireNotNull(entry.arguments?.getString(ITEM_ID))
            val form: EditItemViewModel = viewModel(factory = viewModelFactory {
                initializer { EditItemViewModel(id, loadRepository) }
            })
            EditItemScreen(
                viewModel = form,
                onBack = back,
                onSaved = { if (nav.currentBackStackEntry == entry) back() },
                onDeleted = {
                    if (nav.currentBackStackEntry == entry) nav.popBackStack(HOME, inclusive = false)
                },
            )
        }

        composable(DELETED) { PlaceholderScreen(R.string.recently_deleted, back) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaceholderScreen(
    @StringRes title: Int,
    onBack: () -> Unit,
    itemId: String? = null,
    onEdit: (() -> Unit)? = null,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (itemId != null) Text(stringResource(R.string.placeholder_item_id, itemId))
            if (onEdit != null) Button(onClick = onEdit) { Text(stringResource(R.string.edit_item)) }
        }
    }
}
