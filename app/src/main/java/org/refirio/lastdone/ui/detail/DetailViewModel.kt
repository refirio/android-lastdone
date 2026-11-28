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
    Recorded, Duplicate, RecordFailed, DateSaved, DateSaveFailed,
    HistoryDeleted, HistoryDeleteFailed, HistoryMissing, FutureDate,
}

internal sealed interface DateSaveResult {
    data class Retry(val date: LocalDate, val error: DateSaveError) : DateSaveResult
    data object Close : DateSaveResult
}

internal enum class DateSaveError { Duplicate, Future, AddFailed, ChangeFailed }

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
    private val _dateSaveResult = MutableStateFlow<DateSaveResult?>(null)
    val dateSaveResult = _dateSaveResult.asStateFlow()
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

    fun addHistory(date: LocalDate) = writeHistory(HistoryWrite.Add, date) { addHistory(itemId, date) }

    fun changeHistoryDate(historyId: String, date: LocalDate) =
        writeHistory(HistoryWrite.Change, date) { changeHistoryDate(historyId, date) }

    fun deleteHistory(historyId: String) = writeHistory(HistoryWrite.Delete) { deleteHistory(historyId) }

    fun clearDateSaveError(error: DateSaveResult.Retry) {
        _dateSaveResult.compareAndSet(error, null)
    }

    fun dismissDateEditor(): Boolean {
        if (_writing.value != null) return false
        _dateSaveResult.value = null
        return true
    }

    private fun writeHistory(
        operation: HistoryWrite,
        date: LocalDate? = null,
        execute: suspend LastDoneRepository.() -> OperationResult<*>,
    ) {
        if (state.value !is DetailUiState.Loaded || _dateSaveResult.value == DateSaveResult.Close ||
            !_writing.compareAndSet(null, operation)
        ) return
        if (date != null) _dateSaveResult.value = null
        viewModelScope.launch {
            try {
                when (val result = loadRepository().execute()) {
                    is OperationResult.Success -> {
                        if (date != null) _dateSaveResult.value = DateSaveResult.Close
                        notifications.send(operation.success)
                    }
                    Failure.DuplicateHistory -> {
                        if (date != null) _dateSaveResult.value = DateSaveResult.Retry(date, DateSaveError.Duplicate)
                        else notifications.send(DetailMessage.Duplicate)
                    }
                    Failure.FutureDate -> {
                        if (date != null) _dateSaveResult.value = DateSaveResult.Retry(date, DateSaveError.Future)
                        else notifications.send(DetailMessage.FutureDate)
                    }
                    Failure.InvalidItemState -> {
                        if (date != null) _dateSaveResult.value = DateSaveResult.Close
                        retryLoad()
                    }
                    Failure.NotFound -> {
                        if (date != null) _dateSaveResult.value = DateSaveResult.Close
                        when (operation) {
                            HistoryWrite.Today, HistoryWrite.Add -> retryLoad()
                            HistoryWrite.Change, HistoryWrite.Delete -> notifications.send(DetailMessage.HistoryMissing)
                        }
                    }
                    else -> {
                        Log.e("LastDone", "Unexpected history result: $operation, $result")
                        showWriteFailure(operation, date)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "History operation failed: $operation", error)
                showWriteFailure(operation, date)
            } finally {
                _writing.value = null
            }
        }
    }

    private suspend fun showWriteFailure(operation: HistoryWrite, date: LocalDate?) {
        if (date == null) {
            notifications.send(operation.failure)
        } else {
            val error = if (operation == HistoryWrite.Add) DateSaveError.AddFailed else DateSaveError.ChangeFailed
            _dateSaveResult.value = DateSaveResult.Retry(date, error)
        }
    }
}
