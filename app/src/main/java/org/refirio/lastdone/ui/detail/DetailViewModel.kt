package org.refirio.lastdone.ui.detail

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.refirio.lastdone.data.local.room.HistoryEntity
import org.refirio.lastdone.data.local.room.ItemEntity
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.data.repository.OperationResult
import org.refirio.lastdone.data.repository.OperationResult.Failure
import org.refirio.lastdone.domain.rules.relativeDateText

internal sealed interface DetailUiState {
    data object Loading : DetailUiState
    data object Missing : DetailUiState
    data object LoadFailed : DetailUiState
    data class Loaded(
        val item: ItemEntity,
        val history: List<HistoryEntity>,
        val latest: LocalDate?,
        val relativeDate: String,
    ) : DetailUiState
}

internal enum class DetailMessage { Recorded, Duplicate, RecordFailed }

internal class DetailViewModel(
    private val itemId: String,
    private val loadRepository: suspend () -> LastDoneRepository,
    dateChanges: Flow<Long>,
) : ViewModel() {
    private val loadAttempts = MutableStateFlow(0L)
    private val _recording = MutableStateFlow(false)
    val recording = _recording.asStateFlow()
    private val notifications = Channel<DetailMessage>(Channel.BUFFERED)
    val messages = notifications.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = loadAttempts.flatMapLatest {
        flow<DetailUiState> {
            emit(DetailUiState.Loading)
            val repository = loadRepository()
            val details = combine(
                repository.observeActiveItem(itemId),
                repository.observeHistory(itemId),
                dateChanges,
            ) { item, histories, _ ->
                if (item == null) {
                    DetailUiState.Missing
                } else {
                    val latest = histories.firstOrNull()?.performedAt
                    DetailUiState.Loaded(item, histories, latest, relativeDateText(latest, repository.today()))
                }
            }
            emitAll(details)
        }.catch { error ->
            Log.e("LastDone", "Failed to load item details", error)
            emit(DetailUiState.LoadFailed)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState.Loading)

    fun retryLoad() {
        loadAttempts.update { it + 1 }
    }

    fun recordToday() {
        if (state.value !is DetailUiState.Loaded || !_recording.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                when (val result = loadRepository().recordToday(itemId)) {
                    is OperationResult.Success -> notifications.send(DetailMessage.Recorded)
                    Failure.DuplicateHistory -> notifications.send(DetailMessage.Duplicate)
                    Failure.NotFound, Failure.InvalidItemState -> retryLoad()
                    else -> {
                        Log.e("LastDone", "Unexpected history record result: $result")
                        notifications.send(DetailMessage.RecordFailed)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "Failed to record today's history", error)
                notifications.send(DetailMessage.RecordFailed)
            } finally {
                _recording.value = false
            }
        }
    }
}
