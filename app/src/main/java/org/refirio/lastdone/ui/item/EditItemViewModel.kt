package org.refirio.lastdone.ui.item

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.data.repository.OperationResult
import org.refirio.lastdone.data.repository.OperationResult.Failure

internal sealed interface EditItemUiState {
    data object Loading : EditItemUiState
    data object LoadFailed : EditItemUiState
    data object Missing : EditItemUiState
    data object Saved : EditItemUiState
    data object Deleted : EditItemUiState

    data class Ready(
        val name: String,
        val icon: String,
        val memo: String?,
        val fieldError: ItemFieldError? = null,
        val operation: EditItemOperation? = null,
        val failedOperation: EditItemOperation? = null,
    ) : EditItemUiState
}

internal enum class EditItemOperation { Save, Delete }

internal class EditItemViewModel(
    private val itemId: String,
    private val loadRepository: suspend () -> LastDoneRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<EditItemUiState>(EditItemUiState.Loading)
    val state = _state.asStateFlow()

    init {
        loadItem()
    }

    fun retryLoad() {
        if (_state.value == EditItemUiState.LoadFailed) loadItem()
    }

    private fun loadItem() {
        _state.value = EditItemUiState.Loading
        viewModelScope.launch {
            _state.value = try {
                val item = loadRepository().findActiveItem(itemId)
                if (item == null) EditItemUiState.Missing
                else EditItemUiState.Ready(item.name, item.icon.orEmpty(), item.memo)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "Failed to load item for editing", error)
                EditItemUiState.LoadFailed
            }
        }
    }

    fun changeName(name: String) = editDraft {
        copy(name = name, fieldError = fieldError.takeUnless { it == ItemFieldError.BlankName })
    }

    fun changeIcon(icon: String) = editDraft {
        copy(icon = icon, fieldError = fieldError.takeUnless { it == ItemFieldError.InvalidIcon })
    }

    fun changeMemo(memo: String) = editDraft { copy(memo = memo) }

    fun save() {
        val draft = editableDraft() ?: return
        val fieldError = validateItemFields(draft.name, draft.icon)
        if (fieldError != null) {
            _state.value = draft.copy(fieldError = fieldError, failedOperation = null)
            return
        }

        runOperation(draft, EditItemOperation.Save) {
            editItem(itemId, draft.name, draft.icon, draft.memo)
        }
    }

    fun delete() {
        val draft = editableDraft() ?: return
        runOperation(draft, EditItemOperation.Delete) { softDeleteItem(itemId) }
    }

    private fun editableDraft(): EditItemUiState.Ready? =
        (_state.value as? EditItemUiState.Ready)?.takeIf { it.operation == null }

    private inline fun editDraft(change: EditItemUiState.Ready.() -> EditItemUiState.Ready) {
        val draft = editableDraft() ?: return
        _state.value = draft.change().copy(failedOperation = null)
    }

    private fun runOperation(
        draft: EditItemUiState.Ready,
        operation: EditItemOperation,
        execute: suspend LastDoneRepository.() -> OperationResult<Unit>,
    ) {
        _state.value = draft.copy(operation = operation, failedOperation = null)
        viewModelScope.launch {
            _state.value = try {
                when (val result = loadRepository().execute()) {
                    is OperationResult.Success -> when (operation) {
                        EditItemOperation.Save -> EditItemUiState.Saved
                        EditItemOperation.Delete -> EditItemUiState.Deleted
                    }
                    Failure.BlankName -> draft.copy(fieldError = ItemFieldError.BlankName, failedOperation = null)
                    Failure.InvalidIcon -> draft.copy(fieldError = ItemFieldError.InvalidIcon, failedOperation = null)
                    Failure.NotFound, Failure.InvalidItemState -> EditItemUiState.Missing
                    else -> {
                        Log.e("LastDone", "Unexpected item edit result: $result")
                        draft.copy(failedOperation = operation)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "Item operation failed: $operation", error)
                draft.copy(failedOperation = operation)
            }
        }
    }
}
