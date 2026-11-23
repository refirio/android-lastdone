package org.refirio.lastdone.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.refirio.lastdone.data.local.room.LastDoneDatabase
import org.refirio.lastdone.data.repository.OperationResult.Failure
import org.refirio.lastdone.data.repository.OperationResult.Success
import org.refirio.lastdone.domain.rules.relativeDateText

@RunWith(AndroidJUnit4::class)
class LastDoneRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseFile = File(context.cacheDir, "repository-test-${UUID.randomUUID()}.db")
    private val initialTime = Instant.parse("2024-03-08T23:30:00Z")
    private val clock = TestClock(initialTime)
    private var zone: ZoneId = ZoneOffset.UTC
    private lateinit var database: LastDoneDatabase
    private lateinit var repository: LastDoneRepository

    @Before
    fun openDatabase() {
        database = Room.databaseBuilder(
            context,
            LastDoneDatabase::class.java,
            databaseFile.absolutePath,
        ).build()
        repository = LastDoneRepository(database, clock) { zone }
    }

    @After
    fun closeDatabase() {
        database.close()
        context.deleteDatabase(databaseFile.absolutePath)
    }

    @Test
    fun registrationAndEditingValidateNameAndPreserveMemo() = runTest {
        val memo = "  first\nsecond  "
        assertEquals(Failure.BlankName, repository.createItem("　\t "))
        assertTrue(repository.observeActiveItems().first().isEmpty())

        val first = repository.createItem("　Same name \t", "　", memo).value()
        val second = repository.createItem("Same name").value()
        assertEquals("Same name", first.name)
        assertEquals(first.name, second.name)
        assertNull(first.icon)
        assertEquals(memo, first.memo)
        assertEquals(listOf(first.id, second.id), activeIds())

        assertEquals(Failure.BlankName, repository.editItem(first.id, "\n ", null, null))
        assertEquals(first, repository.observeActiveItems().first().first())
        repository.editItem(first.id, "  Edited  ", "猫", memo).value()
        val edited = repository.observeActiveItems().first().first()
        assertEquals(first.copy(name = "Edited", icon = "猫"), edited)
    }

    @Test
    fun invalidGraphemeInputCannotBeStoredOnCreationOrEdit() = runTest {
        assertEquals(Failure.InvalidIcon, repository.createItem("Item", icon = "猫A"))
        assertTrue(repository.observeActiveItems().first().isEmpty())

        val item = repository.createItem("Item", icon = "🧑🏽‍🚀").value()
        assertEquals("🧑🏽‍🚀", item.icon)
        assertEquals(Failure.InvalidIcon, repository.editItem(item.id, "Edited", "😀😀", null))
        assertEquals(item, repository.observeActiveItems().first().single())

        repository.editItem(item.id, "Item", "　 ", null).value()
        assertNull(repository.observeActiveItems().first().single().icon)
    }

    @Test
    fun historyValidationAndLatestDateFollowChanges() = runTest {
        val today = repository.today()
        val oldDay = today.minusDays(2)
        assertEquals(Failure.FutureDate, repository.createItem("Future", firstPerformedAt = today.plusDays(1)))
        assertTrue(repository.observeActiveItems().first().isEmpty())

        val item = repository.createItem("Item", firstPerformedAt = oldDay).value()
        val initialHistory = repository.observeHistory(item.id).first().single()
        assertEquals(oldDay, initialHistory.performedAt)
        assertEquals(item.createdAt, initialHistory.createdAt)

        val todayHistory = repository.recordToday(item.id).value()
        assertEquals(today, todayHistory.performedAt)
        assertEquals(Failure.DuplicateHistory, repository.recordToday(item.id))
        assertEquals(Failure.DuplicateHistory, repository.addHistory(item.id, oldDay))
        assertEquals(Failure.DuplicateHistory, repository.changeHistoryDate(initialHistory.id, today))
        assertEquals(Failure.FutureDate, repository.addHistory(item.id, today.plusDays(1)))
        assertEquals(Failure.FutureDate, repository.changeHistoryDate(initialHistory.id, today.plusDays(1)))
        repository.changeHistoryDate(initialHistory.id, oldDay).value()
        assertEquals(listOf(todayHistory, initialHistory), repository.observeHistory(item.id).first())
        assertEquals(today, repository.observeLatestPerformedAt(item.id).first())

        val earlierDay = oldDay.minusDays(1)
        repository.changeHistoryDate(todayHistory.id, earlierDay).value()
        assertEquals(listOf(initialHistory, todayHistory.copy(performedAt = earlierDay)), repository.observeHistory(item.id).first())
        assertEquals(oldDay, repository.observeLatestPerformedAt(item.id).first())
        repository.deleteHistory(initialHistory.id).value()
        assertEquals(earlierDay, repository.observeLatestPerformedAt(item.id).first())
        repository.deleteHistory(todayHistory.id).value()
        assertNull(repository.observeLatestPerformedAt(item.id).first())
        assertEquals(Failure.NotFound, repository.deleteHistory(todayHistory.id))
    }

    @Test
    fun zoneChangeKeepsSavedDateAndChangesToday() = runTest {
        zone = ZoneId.of("Asia/Tokyo")
        val item = repository.createItem("Item").value()
        val recorded = repository.recordToday(item.id).value()
        assertEquals(LocalDate.of(2024, 3, 9), recorded.performedAt)

        zone = ZoneId.of("America/New_York")
        val today = repository.today()
        assertEquals(LocalDate.of(2024, 3, 8), today)
        assertEquals(recorded.performedAt, repository.observeLatestPerformedAt(item.id).first())
        assertEquals("明日", relativeDateText(recorded.performedAt, today))
        assertEquals(Failure.FutureDate, repository.changeHistoryDate(recorded.id, recorded.performedAt))
        assertEquals(today, repository.recordToday(item.id).value().performedAt)
    }

    @Test
    fun restoreBoundaryIsStrictAndSuccessfulRestoreAppends() = runTest {
        val first = repository.createItem("First", firstPerformedAt = repository.today()).value()
        val exact = repository.createItem("Exact", firstPerformedAt = repository.today()).value()
        val later = repository.createItem("Later", firstPerformedAt = repository.today()).value()
        val active = repository.createItem("Active").value()
        val deadline = initialTime.plus(168, ChronoUnit.HOURS)
        val firstHistory = repository.observeHistory(first.id).first()
        for (item in listOf(first, exact, later)) repository.softDeleteItem(item.id).value()

        zone = ZoneId.of("America/New_York")
        clock.now = deadline.minusNanos(1)
        assertEquals(3, repository.observeRecentlyDeletedItems().first().size)
        assertEquals(0, repository.purgeExpiredItems())
        repository.restoreItem(first.id, initialTime).value()
        assertEquals(listOf(active.id, first.id), activeIds())
        assertEquals(firstHistory, repository.observeHistory(first.id).first())

        clock.now = deadline
        assertTrue(repository.observeRecentlyDeletedItems().first().isEmpty())
        assertEquals(Failure.RestoreExpired, repository.restoreItem(exact.id, initialTime))
        clock.now = deadline.plusNanos(1)
        assertEquals(Failure.RestoreExpired, repository.restoreItem(later.id, initialTime))
        assertEquals(2, repository.purgeExpiredItems())
        assertEquals(0, repository.purgeExpiredItems())
        assertEquals(Failure.NotFound, repository.restoreItem(exact.id, initialTime))
        assertTrue(repository.observeHistory(exact.id).first().isEmpty())
        assertTrue(repository.observeHistory(later.id).first().isEmpty())
        assertEquals(firstHistory, repository.observeHistory(first.id).first())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun deletedListEmitsAgainAtDeadlineWithoutDatabaseWrite() = runTest {
        val item = repository.createItem("Item").value()
        repository.softDeleteItem(item.id).value()
        val deadline = initialTime.plus(168, ChronoUnit.HOURS)
        clock.now = deadline.minusMillis(10)

        val emissions = Channel<List<String>>(Channel.UNLIMITED)
        val collector = backgroundScope.launch {
            repository.observeRecentlyDeletedItems().collect { entries ->
                emissions.send(entries.map { it.id })
            }
        }
        assertEquals(listOf(item.id), emissions.receive())
        clock.now = deadline
        advanceTimeBy(11)
        assertTrue(emissions.receive().isEmpty())
        assertTrue(database.itemDao().findById(item.id) != null)
        collector.cancel()
    }

    @Test
    fun permanentlyDeletingRequiresDeletedItemAndCascadesOnlyItsHistory() = runTest {
        val first = repository.createItem("First", firstPerformedAt = repository.today()).value()
        val other = repository.createItem("Other", firstPerformedAt = repository.today()).value()
        val history = repository.observeHistory(first.id).first().single()
        assertEquals(Failure.InvalidItemState, repository.permanentlyDeleteItem(first.id, initialTime))
        repository.softDeleteItem(first.id).value()
        assertEquals(Failure.InvalidItemState, repository.deleteHistory(history.id))
        assertEquals(Failure.InvalidItemState, repository.addHistory(first.id, repository.today().minusDays(1)))
        assertEquals(listOf(history), repository.observeHistory(first.id).first())

        repository.permanentlyDeleteItem(first.id, initialTime).value()
        assertTrue(repository.observeHistory(first.id).first().isEmpty())
        assertEquals(1, repository.observeHistory(other.id).first().size)
        assertEquals(Failure.NotFound, repository.permanentlyDeleteItem(first.id, initialTime))
    }

    @Test
    fun staleConfirmationsLeaveNewDeletionAndHistoryIntact() = runTest {
        val item = repository.createItem("Item", firstPerformedAt = repository.today()).value()
        val history = repository.observeHistory(item.id).first()
        repository.softDeleteItem(item.id).value()
        repository.restoreItem(item.id, initialTime).value()

        val secondDeletion = initialTime.plusMillis(1)
        clock.now = secondDeletion
        repository.softDeleteItem(item.id).value()

        assertEquals(Failure.StaleDeletion, repository.restoreItem(item.id, initialTime))
        assertEquals(Failure.StaleDeletion, repository.permanentlyDeleteItem(item.id, initialTime))
        assertEquals(secondDeletion, database.itemDao().findById(item.id)?.deletedAt)
        assertEquals(history, repository.observeHistory(item.id).first())

        repository.permanentlyDeleteItem(item.id, secondDeletion).value()
        assertTrue(repository.observeHistory(item.id).first().isEmpty())
    }

    @Test
    fun reorderRejectsStaleOrDuplicateIdsAndSurvivesDatabaseReopen() = runTest {
        val first = repository.createItem("First").value()
        val second = repository.createItem("Second").value()
        val deleted = repository.createItem("Deleted").value()
        repository.softDeleteItem(deleted.id).value()
        assertEquals(Failure.InvalidOrder, repository.reorderItems(listOf(first.id, deleted.id)))
        assertEquals(Failure.InvalidOrder, repository.reorderItems(listOf(second.id, second.id)))
        assertEquals(listOf(first.id, second.id), activeIds())

        repository.reorderItems(listOf(second.id, first.id)).value()
        database.close()
        openDatabase()
        assertEquals(listOf(second.id, first.id), activeIds())
    }

    @Test
    fun concurrentAppendAndSameDayWritesPreserveOrderingAndUniqueness() = runTest {
        val items = coroutineScope {
            (1..8).map { index -> async { repository.createItem("Item $index").value() } }.awaitAll()
        }
        assertEquals((0..7).toList(), repository.observeActiveItems().first().map { it.sortOrder })
        assertEquals(8, items.map { it.id }.toSet().size)

        val itemId = items.first().id
        val results = coroutineScope {
            (1..8).map { async { repository.recordToday(itemId) } }.awaitAll()
        }
        assertEquals(1, results.count { it is Success })
        assertEquals(7, results.count { it == Failure.DuplicateHistory })
        assertEquals(1, repository.observeHistory(itemId).first().size)
    }

    @Test
    fun initialHistoryFailureRollsBackItemAndPropagatesDatabaseError() = runTest {
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_history BEFORE INSERT ON histories
            BEGIN SELECT RAISE(ABORT, 'test write failure'); END
            """.trimIndent(),
        )
        val failure = runCatching {
            repository.createItem("Item", firstPerformedAt = repository.today())
        }.exceptionOrNull()

        assertTrue(failure is SQLiteConstraintException)
        assertTrue(repository.observeActiveItems().first().isEmpty())
    }

    @Test
    fun unchangedSortSkipsWritesAndStaleExpectedOrderIsRejected() = runTest {
        val first = repository.createItem("First").value()
        val second = repository.createItem("Second").value()
        val ids = listOf(first.id, second.id)
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_unchanged_order BEFORE UPDATE OF sortOrder ON items
            BEGIN SELECT RAISE(ABORT, 'unexpected order write'); END
            """.trimIndent(),
        )

        repository.reorderItems(ids, expectedOrder = ids).value()
        assertEquals(Failure.InvalidOrder, repository.reorderItems(ids, expectedOrder = ids.reversed()))
        assertEquals(ids, activeIds())
    }

    @Test
    fun reorderRollsBackEarlierWriteWhenLaterWriteFails() = runTest {
        val first = repository.createItem("First").value()
        val second = repository.createItem("Second").value()
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_first_sort BEFORE UPDATE OF sortOrder ON items
            WHEN OLD.sortOrder = 0
            BEGIN SELECT RAISE(ABORT, 'test reorder failure'); END
            """.trimIndent(),
        )
        val failure = runCatching {
            repository.reorderItems(listOf(second.id, first.id))
        }.exceptionOrNull()

        assertTrue(failure is SQLiteConstraintException)
        assertEquals(listOf(first, second), repository.observeActiveItems().first())
    }

    private suspend fun activeIds() = repository.observeActiveItems().first().map { it.id }

    private fun <T> OperationResult<T>.value(): T = (this as Success<T>).value

    private class TestClock(@Volatile var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)

        override fun instant(): Instant = now
    }
}
