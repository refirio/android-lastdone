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
        val today: LocalDate,
        val relativeDate: String,
    ) : DetailUiState
}

internal enum class DetailMessage {
    Recorded, Duplicate, DuplicateDate, RecordFailed, DateSaved, DateSaveFailed,
    HistoryDeleted, HistoryDeleteFailed, HistoryMissing, FutureDate,
}

internal enum class HistoryWrite(val success: DetailMessage, val failure: DetailMessage) {
    Today(DetailMessage.Recorded, DetailMessage.RecordFailed),
    Add(DetailMessage.Recorded, DetailMessage.RecordFailed),
    Change(DetailMessage.DateSaved, DetailMessage.DateSaveFailed),
    Delete(DetailMessage.HistoryDeleted, DetailMessage.HistoryDeleteFailed),
}

internal class DetailViewModel(
    private val itemId: String,
    private val loadRepository: suspend () -> LastDoneRepository,
    dateChanges: Flow<Long>,
) : ViewModel() {
    private val loadAttempts = MutableStateFlow(0L)
    private val _writing = MutableStateFlow<HistoryWrite?>(null)
    val writing = _writing.asStateFlow()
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
                    val today = repository.today()
                    DetailUiState.Loaded(item, histories, latest, today, relativeDateText(latest, today))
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

    fun recordToday() = writeHistory(HistoryWrite.Today) { recordToday(itemId) }

    fun addHistory(date: LocalDate) = writeHistory(HistoryWrite.Add) { addHistory(itemId, date) }

    fun changeHistoryDate(historyId: String, date: LocalDate) =
        writeHistory(HistoryWrite.Change) { changeHistoryDate(historyId, date) }

    fun deleteHistory(historyId: String) = writeHistory(HistoryWrite.Delete) { deleteHistory(historyId) }

    private fun writeHistory(
        operation: HistoryWrite,
        execute: suspend LastDoneRepository.() -> OperationResult<*>,
    ) {
        if (state.value !is DetailUiState.Loaded || !_writing.compareAndSet(null, operation)) return
        viewModelScope.launch {
            try {
                when (val result = loadRepository().execute()) {
                    is OperationResult.Success -> notifications.send(operation.success)
                    Failure.DuplicateHistory -> notifications.send(
                        if (operation == HistoryWrite.Today) DetailMessage.Duplicate else DetailMessage.DuplicateDate,
                    )
                    Failure.FutureDate -> notifications.send(DetailMessage.FutureDate)
                    Failure.InvalidItemState -> retryLoad()
                    Failure.NotFound -> when (operation) {
                        HistoryWrite.Today, HistoryWrite.Add -> retryLoad()
                        HistoryWrite.Change, HistoryWrite.Delete -> notifications.send(DetailMessage.HistoryMissing)
                    }
                    else -> {
                        Log.e("LastDone", "Unexpected history result: $operation, $result")
                        notifications.send(operation.failure)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "History operation failed: $operation", error)
                notifications.send(operation.failure)
            } finally {
                _writing.value = null
            }
        }
    }
}
