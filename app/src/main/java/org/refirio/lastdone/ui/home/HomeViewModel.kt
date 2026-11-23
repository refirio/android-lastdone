package org.refirio.lastdone.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.data.repository.OperationResult
import org.refirio.lastdone.domain.rules.relativeDateText

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Error : HomeUiState
    data class Loaded(
        val items: List<HomeItem>,
        val draggedId: String? = null,
        val savingOrder: Boolean = false,
    ) : HomeUiState
}

data class HomeItem(
    val id: String,
    val name: String,
    val icon: String?,
    val latestPerformedAt: LocalDate?,
    val relativeDate: String,
)

internal enum class OrderMessage { ListChanged, SaveFailed }

class HomeViewModel(
    private val loadRepository: suspend () -> LastDoneRepository,
    private val dateChanges: Flow<Long>,
) : ViewModel() {
    private data class OrderPreview(val itemId: String, val original: List<String>, val order: List<String>)

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState = _uiState.asStateFlow()
    private val notifications = Channel<OrderMessage>(Channel.BUFFERED)
    internal val messages = notifications.receiveAsFlow()
    private var listJob: Job? = null
    private var persistedItems: List<HomeItem>? = null
    private var preview: OrderPreview? = null
    private var saving = false

    init {
        observeItems()
    }

    fun retry() {
        if (saving) return
        _uiState.value = HomeUiState.Loading
        observeItems()
    }

    private fun observeItems(afterSave: Boolean = false) {
        listJob?.cancel()
        listJob = viewModelScope.launch {
            var waitingForSavedOrder = afterSave
            try {
                val repository = loadRepository()
                combine(repository.observeActiveItemsWithLatest(), dateChanges) { items, _ ->
                    val today = repository.today()
                    items.map { item ->
                        HomeItem(
                            id = item.id,
                            name = item.name,
                            icon = item.icon,
                            latestPerformedAt = item.latestPerformedAt,
                            relativeDate = relativeDateText(item.latestPerformedAt, today),
                        )
                    }
                }.collect { items ->
                    persistedItems = items
                    if (waitingForSavedOrder) {
                        waitingForSavedOrder = false
                        saving = false
                        preview = null
                    } else if (preview?.original?.toSet()?.let { it != items.map(HomeItem::id).toSet() } == true) {
                        preview = null
                        if (!saving) notifications.trySend(OrderMessage.ListChanged)
                    }
                    publishItems()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "Failed to load home items", error)
                persistedItems = null
                preview = null
                if (waitingForSavedOrder) saving = false
                _uiState.value = HomeUiState.Error
            }
        }
    }

    internal fun beginDrag(id: String): Boolean {
        if (saving || preview != null) return false
        val ids = persistedItems?.map(HomeItem::id) ?: return false
        if (ids.size < 2 || id !in ids) return false

        preview = OrderPreview(id, ids, ids)
        publishItems()
        return true
    }

    internal fun moveDrag(targetId: String) {
        if (saving) return
        val current = preview ?: return
        val moved = moveInOrder(current.order, current.itemId, targetId) ?: return
        preview = current.copy(order = moved)
        publishItems()
    }

    internal fun cancelDrag() {
        if (saving || preview == null) return
        preview = null
        publishItems()
    }

    internal fun finishDrag() {
        if (saving) return
        val current = preview ?: return
        if (current.order == current.original) {
            cancelDrag()
            return
        }

        saving = true
        publishItems()
        viewModelScope.launch {
            val message = try {
                when (loadRepository().reorderItems(current.order, expectedOrder = current.original)) {
                    is OperationResult.Success -> null
                    OperationResult.Failure.InvalidOrder -> OrderMessage.ListChanged
                    else -> OrderMessage.SaveFailed
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "Failed to save item order", error)
                OrderMessage.SaveFailed
            }
            if (message != null) {
                preview = null
                if (message == OrderMessage.SaveFailed) saving = false
                publishItems()
                notifications.trySend(message)
            }
            if (message != OrderMessage.SaveFailed) {
                // Keep a successful preview until a fresh Room observation confirms the saved list.
                observeItems(afterSave = true)
            }
        }
    }

    internal fun moveItem(id: String, steps: Int): Boolean {
        val items = persistedItems ?: return false
        val from = items.indexOfFirst { it.id == id }
        if (from < 0) return false
        val target = items.getOrNull(from + steps) ?: return false
        if (!beginDrag(id)) return false
        moveDrag(target.id)
        finishDrag()
        return true
    }

    private fun publishItems() {
        val items = persistedItems ?: return
        val current = preview
        val ordered = if (current == null) items else {
            val byId = items.associateBy(HomeItem::id)
            current.order.map(byId::getValue)
        }
        _uiState.value = HomeUiState.Loaded(ordered, current?.itemId?.takeUnless { saving }, saving)
    }
}

internal fun moveInOrder(order: List<String>, itemId: String, targetId: String): List<String>? {
    val from = order.indexOf(itemId)
    val to = order.indexOf(targetId)
    if (from < 0 || to < 0 || from == to) return null
    return order.toMutableList().apply { add(to, removeAt(from)) }
}
