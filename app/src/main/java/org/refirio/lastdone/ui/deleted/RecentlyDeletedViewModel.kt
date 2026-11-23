package org.refirio.lastdone.ui.deleted

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.Instant
import java.time.ZoneId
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.data.repository.OperationResult
import org.refirio.lastdone.data.repository.OperationResult.Failure
import org.refirio.lastdone.domain.rules.restoreDeadline

internal data class DeletedItem(
    val id: String,
    val name: String,
    val icon: String?,
    val deletedAt: Instant,
    val deadline: Instant,
)

internal sealed interface RecentlyDeletedState {
    data object Loading : RecentlyDeletedState
    data object Empty : RecentlyDeletedState
    data object Error : RecentlyDeletedState
    data class Loaded(val items: List<DeletedItem>, val zone: ZoneId) : RecentlyDeletedState
}

internal enum class DeletedItemAction { Restore, Delete }
internal enum class DeletedItemMessage { Restored, Deleted, Expired, Stale, Unavailable, RestoreFailed, DeleteFailed }

internal class RecentlyDeletedViewModel(
    private val loadRepository: suspend () -> LastDoneRepository,
    dateChanges: Flow<Long>,
) : ViewModel() {
    private val loadAttempts = MutableStateFlow(0L)
    private val refreshes = MutableStateFlow(0L)
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val notifications = Channel<DeletedItemMessage>(Channel.BUFFERED)
    val messages = notifications.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = loadAttempts.flatMapLatest {
        flow<RecentlyDeletedState> {
            emit(RecentlyDeletedState.Loading)
            val repository = loadRepository()
            // A wall-clock change can invalidate the repository's scheduled delay.
            val items = combine(dateChanges, refreshes) { _, _ -> Unit }.flatMapLatest {
                repository.observeRecentlyDeletedItems().map { deleted ->
                    if (deleted.isEmpty()) {
                        RecentlyDeletedState.Empty
                    } else {
                        val rows = deleted.map { item ->
                            val deletedAt = checkNotNull(item.deletedAt)
                            DeletedItem(item.id, item.name, item.icon, deletedAt, restoreDeadline(deletedAt))
                        }
                        RecentlyDeletedState.Loaded(rows, repository.currentZoneId())
                    }
                }
            }
            emitAll(items)
        }.catch { error ->
            Log.e("LastDone", "Failed to read recently deleted items", error)
            emit(RecentlyDeletedState.Error)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecentlyDeletedState.Loading)

    fun retryLoad() {
        loadAttempts.update { it + 1 }
    }

    fun confirm(action: DeletedItemAction, id: String, expectedDeletedAt: Instant) {
        // The row may expire while confirmation is open. The repository rechecks eligibility.
        if (!_busy.compareAndSet(false, true)) return
        viewModelScope.launch {
            val failure = when (action) {
                DeletedItemAction.Restore -> DeletedItemMessage.RestoreFailed
                DeletedItemAction.Delete -> DeletedItemMessage.DeleteFailed
            }
            try {
                val repository = loadRepository()
                val result = when (action) {
                    DeletedItemAction.Restore -> repository.restoreItem(id, expectedDeletedAt)
                    DeletedItemAction.Delete -> repository.permanentlyDeleteItem(id, expectedDeletedAt)
                }
                val message = when (result) {
                    is OperationResult.Success -> when (action) {
                        DeletedItemAction.Restore -> DeletedItemMessage.Restored
                        DeletedItemAction.Delete -> DeletedItemMessage.Deleted
                    }
                    Failure.StaleDeletion -> DeletedItemMessage.Stale
                    Failure.RestoreExpired -> DeletedItemMessage.Expired
                    Failure.NotFound, Failure.InvalidItemState -> DeletedItemMessage.Unavailable
                    else -> {
                        Log.e("LastDone", "Unexpected deleted-item result: $action, $result")
                        failure
                    }
                }
                if (message in setOf(DeletedItemMessage.Expired, DeletedItemMessage.Stale, DeletedItemMessage.Unavailable)) {
                    refreshes.update { it + 1 }
                }
                notifications.send(message)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "Deleted-item action failed: $action", error)
                notifications.send(failure)
            } finally {
                _busy.value = false
            }
        }
    }
}
