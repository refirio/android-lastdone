package org.refirio.lastdone.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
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
import org.refirio.lastdone.data.local.preferences.RecentIconsStore
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.ui.deleted.RecentlyDeletedScreen
import org.refirio.lastdone.ui.deleted.RecentlyDeletedViewModel
import org.refirio.lastdone.ui.detail.DetailScreen
import org.refirio.lastdone.ui.detail.DetailViewModel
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
    recentIcons: RecentIconsStore,
    dateChanges: StateFlow<Long>,
    maintenanceFailed: StateFlow<Boolean>,
    retryMaintenance: () -> Unit,
    currentDate: () -> LocalDate = { LocalDate.now() },
    launchExternalActivity: (Intent) -> Unit = LocalContext.current::startActivity,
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
                viewModel = home,
                maintenanceFailed = purgeError,
                onRetry = home::retry,
                onRetryMaintenance = retryMaintenance,
                onAddItem = { nav.navigate(ADD) { launchSingleTop = true } },
                onOpenItem = { id -> nav.navigate("$DETAIL/${Uri.encode(id)}") { launchSingleTop = true } },
                onOpenRecentlyDeleted = { nav.navigate(DELETED) { launchSingleTop = true } },
                launchExternalActivity = launchExternalActivity,
            )
        }

        composable(ADD) { entry ->
            val form: NewItemViewModel = viewModel(factory = viewModelFactory {
                initializer { NewItemViewModel(loadRepository, dateChanges, currentDate, recentIcons) }
            })
            NewItemScreen(
                viewModel = form,
                currentDate = currentDate,
                onBack = back,
                onSaved = { if (nav.currentBackStackEntry == entry) back() },
            )
        }

        composable(
            "$DETAIL/{$ITEM_ID}",
            arguments = listOf(navArgument(ITEM_ID) { type = NavType.StringType }),
        ) { entry ->
            val id = requireNotNull(entry.arguments?.getString(ITEM_ID))
            val detail: DetailViewModel = viewModel(factory = viewModelFactory {
                initializer { DetailViewModel(id, loadRepository, dateChanges) }
            })
            DetailScreen(
                viewModel = detail,
                currentDate = currentDate,
                onBack = back,
                onEdit = { nav.navigate("$EDIT/${Uri.encode(id)}") { launchSingleTop = true } },
            )
        }

        composable(
            "$EDIT/{$ITEM_ID}",
            arguments = listOf(navArgument(ITEM_ID) { type = NavType.StringType }),
        ) { entry ->
            val id = requireNotNull(entry.arguments?.getString(ITEM_ID))
            val form: EditItemViewModel = viewModel(factory = viewModelFactory {
                initializer { EditItemViewModel(id, recentIcons, loadRepository) }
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

        composable(DELETED) {
            val deleted: RecentlyDeletedViewModel = viewModel(factory = viewModelFactory {
                initializer { RecentlyDeletedViewModel(loadRepository, dateChanges) }
            })
            RecentlyDeletedScreen(deleted, onBack = back)
        }
    }
}
