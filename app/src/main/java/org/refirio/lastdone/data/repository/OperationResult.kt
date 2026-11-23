package org.refirio.lastdone.data.repository

sealed interface OperationResult<out T> {
    data class Success<T>(val value: T) : OperationResult<T>

    enum class Failure : OperationResult<Nothing> {
        BlankName,
        InvalidIcon,
        FutureDate,
        DuplicateHistory,
        RestoreExpired,
        StaleDeletion,
        NotFound,
        InvalidItemState,
        InvalidOrder,
    }
}
