package org.refirio.lastdone.ui.item

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.refirio.lastdone.data.local.preferences.RecentIconsStore
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.data.repository.OperationResult
import org.refirio.lastdone.data.repository.OperationResult.Failure

data class NewItemUiState(
    val name: String = "",
    val icon: String = "",
    val memo: String = "",
    val firstPerformedAt: LocalDate? = null,
    val error: NewItemError? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
) {
    val canEdit: Boolean get() = !saving && !saved
}

enum class NewItemError { BlankName, InvalidIcon, FutureDate, SaveFailed }

class NewItemViewModel(
    private val loadRepository: suspend () -> LastDoneRepository,
    dateChanges: Flow<Long>,
    private val currentDate: () -> LocalDate,
    private val recentIcons: RecentIconsStore,
) : ViewModel() {
    private val _state = MutableStateFlow(NewItemUiState())
    val state = _state.asStateFlow()
    val iconSuggestions = recentIcons.icons.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val today = dateChanges.map { currentDate() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, currentDate())

    fun changeName(value: String) = edit(NewItemError.BlankName) { copy(name = value) }

    fun changeIcon(value: String) = edit(NewItemError.InvalidIcon) { copy(icon = value) }

    fun changeMemo(value: String) = edit { copy(memo = value) }

    fun setFirstDateEnabled(enabled: Boolean) = edit(NewItemError.FutureDate) {
        copy(firstPerformedAt = if (enabled) currentDate() else null)
    }

    fun selectFirstDate(date: LocalDate) = edit(NewItemError.FutureDate) {
        when {
            firstPerformedAt == null -> this
            date.isAfter(currentDate()) -> copy(error = NewItemError.FutureDate)
            else -> copy(firstPerformedAt = date)
        }
    }

    fun save() {
        val draft = _state.value
        if (!draft.canEdit) return
        val validationError = when (validateItemFields(draft.name, draft.icon)) {
            ItemFieldError.BlankName -> NewItemError.BlankName
            ItemFieldError.InvalidIcon -> NewItemError.InvalidIcon
            null -> NewItemError.FutureDate.takeIf { draft.firstPerformedAt?.isAfter(currentDate()) == true }
        }
        if (validationError != null) {
            _state.value = draft.copy(error = validationError)
            return
        }

        _state.value = draft.copy(saving = true, error = null)
        viewModelScope.launch {
            val result = try {
                loadRepository().createItem(
                    name = draft.name,
                    icon = draft.icon,
                    memo = draft.memo.takeIf { it.isNotEmpty() },
                    firstPerformedAt = draft.firstPerformedAt,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "Failed to save item", error)
                _state.value = draft.copy(error = NewItemError.SaveFailed)
                return@launch
            }

            _state.value = when (result) {
                is OperationResult.Success -> {
                    recentIcons.recordAfterSave(result.value.icon)
                    draft.copy(saved = true, error = null)
                }
                Failure.BlankName -> draft.copy(error = NewItemError.BlankName)
                Failure.InvalidIcon -> draft.copy(error = NewItemError.InvalidIcon)
                Failure.FutureDate -> draft.copy(error = NewItemError.FutureDate)
                else -> {
                    Log.e("LastDone", "Unexpected item creation result: $result")
                    draft.copy(error = NewItemError.SaveFailed)
                }
            }
        }
    }

    private inline fun edit(clearError: NewItemError? = null, change: NewItemUiState.() -> NewItemUiState) {
        val draft = _state.value
        if (!draft.canEdit) return
        val error = draft.error.takeUnless { it == clearError || it == NewItemError.SaveFailed }
        _state.value = draft.copy(error = error).change()
    }
}
