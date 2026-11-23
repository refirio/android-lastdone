package org.refirio.lastdone.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.domain.rules.relativeDateText
import java.time.LocalDate

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Error : HomeUiState
    data class Loaded(val items: List<HomeItem>) : HomeUiState
}

data class HomeItem(
    val id: String,
    val name: String,
    val icon: String?,
    val latestPerformedAt: LocalDate?,
    val relativeDate: String,
)

class HomeViewModel(
    loadRepository: suspend () -> LastDoneRepository,
    dateChanges: Flow<Long>,
) : ViewModel() {
    private val loadAttempts = MutableStateFlow(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = loadAttempts.flatMapLatest {
        flow {
            emit(HomeUiState.Loading)
            val repository = loadRepository()
            emitAll(
                combine(repository.observeActiveItemsWithLatest(), dateChanges) { items, _ ->
                    val today = repository.today()
                    HomeUiState.Loaded(items.map { item ->
                        HomeItem(
                            id = item.id,
                            name = item.name,
                            icon = item.icon,
                            latestPerformedAt = item.latestPerformedAt,
                            relativeDate = relativeDateText(item.latestPerformedAt, today),
                        )
                    })
                },
            )
        }.catch { error ->
            Log.e("LastDone", "Failed to load home items", error)
            emit(HomeUiState.Error)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    fun retry() {
        loadAttempts.update { it + 1 }
    }
}
