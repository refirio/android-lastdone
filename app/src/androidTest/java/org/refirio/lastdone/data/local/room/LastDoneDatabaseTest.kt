package org.refirio.lastdone.data.local.room

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LastDoneDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseFile = File(context.cacheDir, "lastdone-test-${UUID.randomUUID()}.db")
    private val createdAt = Instant.parse("2024-02-29T23:59:59.123Z")
    private val leapDay = LocalDate.of(2024, 2, 29)
    private lateinit var database: LastDoneDatabase

    private val items get() = database.itemDao()
    private val histories get() = database.historyDao()

    @Before
    fun openDatabase() {
        database = Room.databaseBuilder(context, LastDoneDatabase::class.java, databaseFile.absolutePath).build()
    }

    @After
    fun closeDatabase() {
        database.close()
        context.deleteDatabase(databaseFile.absolutePath)
    }

    @Test
    fun itemCrudKeepsManualOrderAndSeparatesDeletedItems() = runTest {
        val first = item("first", sortOrder = 0)
        val second = item("second", sortOrder = 1)
        items.insert(second)
        items.insert(first)

        assertEquals(first, items.findById(first.id))
        assertEquals(listOf(first, second), items.observeActive().first())
        assertTrue(items.observeDeleted().first().isEmpty())

        val edited = first.copy(name = "Edited", icon = "猫", memo = " left\nright ")
        assertEquals(1, items.update(edited))
        assertEquals(edited, items.findById(first.id))

        val deleted = edited.copy(deletedAt = createdAt.plusMillis(1))
        assertEquals(1, items.update(deleted))
        assertEquals(listOf(second), items.observeActive().first())
        assertEquals(listOf(deleted), items.observeDeleted().first())
        assertEquals(deleted, items.findById(first.id))

        assertEquals(1, items.deleteById(first.id))
        assertEquals(0, items.deleteById(first.id))
        assertNull(items.findById(first.id))
        assertTrue(items.observeDeleted().first().isEmpty())
    }

    @Test
    fun historyCrudReturnsNewestDayFirst() = runTest {
        val item = item("item")
        items.insert(item)
        val older = history("older", item.id, leapDay.minusDays(2))
        val newer = history("newer", item.id)
        histories.insert(older)
        histories.insert(newer)

        assertEquals(newer, histories.findById(newer.id))
        assertEquals(listOf(newer, older), histories.observeByItemId(item.id).first())

        val edited = newer.copy(performedAt = leapDay.minusDays(3))
        assertEquals(1, histories.update(edited))
        assertEquals(edited, histories.findById(newer.id))
        assertEquals(listOf(older, edited), histories.observeByItemId(item.id).first())

        assertEquals(1, histories.deleteById(older.id))
        assertEquals(0, histories.deleteById(older.id))
        assertNull(histories.findById(older.id))
        assertEquals(listOf(edited), histories.observeByItemId(item.id).first())
        assertEquals(item, items.findById(item.id))
    }

    @Test
    fun duplicateDayIsRejectedOnInsertAndUpdateWithinTheSameItem() = runTest {
        val first = item("first")
        val second = item("second")
        items.insert(first)
        items.insert(second)
        val original = history("original", first.id)
        val otherDay = history("other-day", first.id, leapDay.minusDays(1))
        val otherItem = history("other-item", second.id)
        histories.insert(original)
        histories.insert(otherDay)
        histories.insert(otherItem)

        val insertFailure = runCatching { histories.insert(history("duplicate", first.id)) }
        assertTrue(insertFailure.exceptionOrNull() is SQLiteConstraintException)
        val updateFailure = runCatching { histories.update(otherDay.copy(performedAt = leapDay)) }
        assertTrue(updateFailure.exceptionOrNull() is SQLiteConstraintException)

        assertNull(histories.findById("duplicate"))
        assertEquals(listOf(original, otherDay), histories.observeByItemId(first.id).first())
        assertEquals(otherItem, histories.findById(otherItem.id))
    }

    @Test
    fun deletingItemCascadesOnlyItsOwnHistories() = runTest {
        val first = item("first")
        val second = item("second")
        items.insert(first)
        items.insert(second)
        val firstHistory = history("first-history", first.id)
        val secondHistory = history("second-history", first.id, leapDay.minusDays(1))
        val unrelated = history("unrelated", second.id)
        histories.insert(firstHistory)
        histories.insert(secondHistory)
        histories.insert(unrelated)

        assertEquals(1, items.update(first.copy(deletedAt = createdAt)))
        assertEquals(listOf(firstHistory, secondHistory), histories.observeByItemId(first.id).first())
        assertEquals(1, items.deleteById(first.id))

        assertNull(histories.findById(firstHistory.id))
        assertNull(histories.findById(secondHistory.id))
        assertEquals(listOf(unrelated), histories.observeByItemId(second.id).first())
        assertEquals(second, items.findById(second.id))
        val orphanFailure = runCatching { histories.insert(history("orphan", first.id)) }
        assertTrue(orphanFailure.exceptionOrNull() is SQLiteConstraintException)
    }

    @Test
    fun datesAndInstantsUseSpecifiedSqliteTypesAndSurviveReopening() = runTest {
        val beforeEpoch = Instant.parse("1969-12-31T23:59:59.999Z")
        val item = item("item").copy(createdAt = beforeEpoch, deletedAt = createdAt)
        val active = item("active")
        val history = history("history", item.id)
        items.insert(item)
        items.insert(active)
        histories.insert(history)

        database.close()
        openDatabase()

        assertEquals(item, items.findById(item.id))
        assertEquals(active, items.findById(active.id))
        assertEquals(history, histories.findById(history.id))

        val sqlite = database.openHelper.readableDatabase
        sqlite.query(
            """
            SELECT typeof(h.performedAt), h.performedAt, typeof(h.createdAt), h.createdAt,
                   typeof(i.createdAt), i.createdAt, typeof(i.deletedAt), i.deletedAt
            FROM histories h JOIN items i ON i.id = h.itemId
            """.trimIndent(),
        ).use { row ->
            assertTrue(row.moveToFirst())
            assertEquals("text", row.getString(0))
            assertEquals("2024-02-29", row.getString(1))
            assertEquals("integer", row.getString(2))
            assertEquals(createdAt.toEpochMilli(), row.getLong(3))
            assertEquals("integer", row.getString(4))
            assertEquals(-1L, row.getLong(5))
            assertEquals("integer", row.getString(6))
            assertEquals(createdAt.toEpochMilli(), row.getLong(7))
        }
    }

    private fun item(id: String, sortOrder: Int = 0) = ItemEntity(
        id = id,
        name = "Item",
        icon = null,
        memo = null,
        sortOrder = sortOrder,
        createdAt = createdAt,
    )

    private fun history(id: String, itemId: String, date: LocalDate = leapDay) = HistoryEntity(
        id = id,
        itemId = itemId,
        performedAt = date,
        createdAt = createdAt,
    )
}
