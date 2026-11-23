package org.refirio.lastdone.data.local.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    @Insert
    suspend fun insert(item: ItemEntity)

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun findById(id: String): ItemEntity?

    @Query("SELECT * FROM items WHERE id = :id AND deletedAt IS NULL")
    fun observeActiveById(id: String): Flow<ItemEntity?>

    @Query("SELECT * FROM items WHERE deletedAt IS NULL ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<ItemEntity>>

    // Compare years numerically because ISO dates can include signed, extended years.
    @Query(
        """
        SELECT i.id, i.name, i.icon, (
            SELECT h.performedAt FROM histories h
            WHERE h.itemId = i.id
            ORDER BY CAST(substr(h.performedAt, 1, length(h.performedAt) - 6) AS INTEGER) DESC,
                     substr(h.performedAt, -5) DESC
            LIMIT 1
        ) AS latestPerformedAt
        FROM items i
        WHERE i.deletedAt IS NULL
        ORDER BY i.sortOrder, i.id
        """,
    )
    fun observeActiveWithLatest(): Flow<List<ActiveItemWithLatest>>

    @Query("SELECT * FROM items WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id")
    fun observeDeleted(): Flow<List<ItemEntity>>

    @Query("SELECT id FROM items WHERE deletedAt IS NULL ORDER BY sortOrder, id")
    suspend fun activeIds(): List<String>

    @Query("SELECT MAX(sortOrder) FROM items WHERE deletedAt IS NULL")
    suspend fun maxActiveSortOrder(): Int?

    @Query("UPDATE items SET sortOrder = :sortOrder WHERE id = :id AND deletedAt IS NULL")
    suspend fun updateActiveSortOrder(id: String, sortOrder: Int)

    @Query("DELETE FROM items WHERE deletedAt <= :cutoff")
    suspend fun deleteExpired(cutoff: Instant): Int

    @Update
    suspend fun update(item: ItemEntity): Int

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteById(id: String): Int
}

data class ActiveItemWithLatest(
    val id: String,
    val name: String,
    val icon: String?,
    val latestPerformedAt: LocalDate?,
)
