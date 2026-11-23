package org.refirio.lastdone.data.repository

import androidx.room.withTransaction
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import org.refirio.lastdone.data.local.room.HistoryEntity
import org.refirio.lastdone.data.local.room.ItemEntity
import org.refirio.lastdone.data.local.room.LastDoneDatabase
import org.refirio.lastdone.data.repository.OperationResult.Failure
import org.refirio.lastdone.data.repository.OperationResult.Success
import org.refirio.lastdone.domain.rules.RESTORE_PERIOD
import org.refirio.lastdone.domain.rules.isValidItemIcon
import org.refirio.lastdone.domain.rules.restoreDeadline

class LastDoneRepository(
    private val database: LastDoneDatabase,
    private val clock: Clock = Clock.systemUTC(),
    private val zoneId: () -> ZoneId = { ZoneId.systemDefault() },
) {
    private val items = database.itemDao()
    private val histories = database.historyDao()

    fun today(): LocalDate = localDate(clock.instant())

    fun currentZoneId(): ZoneId = zoneId()

    suspend fun findActiveItem(id: String): ItemEntity? =
        items.findById(id)?.takeIf { it.deletedAt == null }

    fun observeActiveItem(id: String): Flow<ItemEntity?> = items.observeActiveById(id)

    fun observeActiveItems(): Flow<List<ItemEntity>> = items.observeActive()

    fun observeActiveItemsWithLatest() = items.observeActiveWithLatest()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeRecentlyDeletedItems(): Flow<List<ItemEntity>> =
        items.observeDeleted().transformLatest { deleted ->
            var now = clock.instant()
            while (true) {
                val restorable = deleted.filter { now.isBefore(restoreDeadline(checkNotNull(it.deletedAt))) }
                emit(restorable)
                val nextDeadline = restorable.minOfOrNull { restoreDeadline(checkNotNull(it.deletedAt)) }
                    ?: break
                delay(Duration.between(now, nextDeadline).toMillis().coerceAtLeast(1))
                now = clock.instant()
            }
        }.distinctUntilChanged()

    fun observeHistory(itemId: String): Flow<List<HistoryEntity>> =
        histories.observeByItemId(itemId).map { history ->
            // ISO text ordering differs from chronological order for extended years.
            history.sortedByDescending { it.performedAt }
        }

    fun observeLatestPerformedAt(itemId: String): Flow<LocalDate?> =
        observeHistory(itemId).map { it.firstOrNull()?.performedAt }.distinctUntilChanged()

    suspend fun createItem(
        name: String,
        icon: String? = null,
        memo: String? = null,
        firstPerformedAt: LocalDate? = null,
    ): OperationResult<ItemEntity> = database.withTransaction {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return@withTransaction Failure.BlankName
        if (!isValidItemIcon(icon)) return@withTransaction Failure.InvalidIcon
        val now = clock.instant()
        if (firstPerformedAt != null && firstPerformedAt.isAfter(localDate(now))) {
            return@withTransaction Failure.FutureDate
        }

        val createdAt = Instant.ofEpochMilli(now.toEpochMilli())
        val item = ItemEntity(
            id = newId(),
            name = trimmedName,
            icon = icon?.takeUnless { it.isBlank() },
            memo = memo,
            sortOrder = nextSortOrder(),
            createdAt = createdAt,
        )
        items.insert(item)
        if (firstPerformedAt != null) {
            insertHistory(item.id, firstPerformedAt, createdAt)
        }
        Success(item)
    }

    suspend fun editItem(id: String, name: String, icon: String?, memo: String?): OperationResult<Unit> =
        database.withTransaction {
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) return@withTransaction Failure.BlankName
            if (!isValidItemIcon(icon)) return@withTransaction Failure.InvalidIcon
            val item = items.findById(id) ?: return@withTransaction Failure.NotFound
            if (item.deletedAt != null) return@withTransaction Failure.InvalidItemState
            items.update(item.copy(name = trimmedName, icon = icon?.takeUnless { it.isBlank() }, memo = memo))
            Success(Unit)
        }

    suspend fun softDeleteItem(id: String): OperationResult<Unit> = database.withTransaction {
        val item = items.findById(id) ?: return@withTransaction Failure.NotFound
        if (item.deletedAt != null) return@withTransaction Failure.InvalidItemState
        items.update(item.copy(deletedAt = Instant.ofEpochMilli(clock.millis())))
        Success(Unit)
    }

    suspend fun restoreItem(id: String, expectedDeletedAt: Instant): OperationResult<Unit> = database.withTransaction {
        val item = items.findById(id) ?: return@withTransaction Failure.NotFound
        val deletedAt = item.deletedAt ?: return@withTransaction Failure.InvalidItemState
        if (deletedAt != expectedDeletedAt) return@withTransaction Failure.StaleDeletion
        if (!clock.instant().isBefore(restoreDeadline(deletedAt))) {
            return@withTransaction Failure.RestoreExpired
        }
        items.update(item.copy(deletedAt = null, sortOrder = nextSortOrder()))
        Success(Unit)
    }

    suspend fun permanentlyDeleteItem(id: String, expectedDeletedAt: Instant): OperationResult<Unit> = database.withTransaction {
        val item = items.findById(id) ?: return@withTransaction Failure.NotFound
        val deletedAt = item.deletedAt ?: return@withTransaction Failure.InvalidItemState
        if (deletedAt != expectedDeletedAt) return@withTransaction Failure.StaleDeletion
        items.deleteById(id)
        Success(Unit)
    }

    suspend fun purgeExpiredItems(): Int = database.withTransaction {
        items.deleteExpired(clock.instant().minus(RESTORE_PERIOD))
    }

    suspend fun reorderItems(
        orderedIds: List<String>,
        expectedOrder: List<String>? = null,
    ): OperationResult<Unit> {
        val requested = orderedIds.toList()
        val expected = expectedOrder?.toList()
        return database.withTransaction {
            val active = items.activeIds()
            if ((expected != null && expected != active) ||
                requested.size != active.size || requested.toSet() != active.toSet()
            ) {
                return@withTransaction Failure.InvalidOrder
            }
            if (requested != active) writeSortOrder(requested)
            Success(Unit)
        }
    }

    suspend fun recordToday(itemId: String): OperationResult<HistoryEntity> =
        addHistoryForDay(itemId, null)

    suspend fun addHistory(itemId: String, performedAt: LocalDate): OperationResult<HistoryEntity> =
        addHistoryForDay(itemId, performedAt)

    private suspend fun addHistoryForDay(
        itemId: String,
        performedAt: LocalDate?,
    ): OperationResult<HistoryEntity> = database.withTransaction {
        val item = items.findById(itemId) ?: return@withTransaction Failure.NotFound
        if (item.deletedAt != null) return@withTransaction Failure.InvalidItemState

        val now = clock.instant()
        val today = localDate(now)
        val date = performedAt ?: today
        if (date.isAfter(today)) return@withTransaction Failure.FutureDate
        if (histories.findIdByDay(itemId, date) != null) return@withTransaction Failure.DuplicateHistory

        Success(insertHistory(itemId, date, Instant.ofEpochMilli(now.toEpochMilli())))
    }

    suspend fun changeHistoryDate(id: String, performedAt: LocalDate): OperationResult<Unit> =
        database.withTransaction {
            val history = histories.findById(id) ?: return@withTransaction Failure.NotFound
            val item = items.findById(history.itemId) ?: return@withTransaction Failure.NotFound
            if (item.deletedAt != null) return@withTransaction Failure.InvalidItemState
            if (performedAt.isAfter(today())) return@withTransaction Failure.FutureDate

            val existingId = histories.findIdByDay(history.itemId, performedAt)
            if (existingId != null && existingId != id) {
                return@withTransaction Failure.DuplicateHistory
            }
            if (performedAt != history.performedAt) histories.update(history.copy(performedAt = performedAt))
            Success(Unit)
        }

    suspend fun deleteHistory(id: String): OperationResult<Unit> = database.withTransaction {
        val history = histories.findById(id) ?: return@withTransaction Failure.NotFound
        val item = items.findById(history.itemId) ?: return@withTransaction Failure.NotFound
        if (item.deletedAt != null) return@withTransaction Failure.InvalidItemState
        histories.deleteById(id)
        Success(Unit)
    }

    private suspend fun insertHistory(itemId: String, date: LocalDate, createdAt: Instant): HistoryEntity {
        val history = HistoryEntity(newId(), itemId, date, createdAt)
        histories.insert(history)
        return history
    }

    // The caller holds the same transaction as the subsequent insert or restore.
    private suspend fun nextSortOrder(): Int {
        val highest = items.maxActiveSortOrder() ?: return 0
        if (highest < Int.MAX_VALUE) return highest + 1

        val ids = items.activeIds()
        writeSortOrder(ids)
        return ids.size
    }

    private suspend fun writeSortOrder(ids: List<String>) {
        ids.forEachIndexed { index, id -> items.updateActiveSortOrder(id, index) }
    }

    private fun localDate(instant: Instant): LocalDate = instant.atZone(zoneId()).toLocalDate()

    private fun newId(): String = UUID.randomUUID().toString()
}
