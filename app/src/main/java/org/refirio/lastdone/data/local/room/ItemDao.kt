package org.refirio.lastdone.data.local.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    @Insert
    suspend fun insert(item: ItemEntity)

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun findById(id: String): ItemEntity?

    @Query("SELECT * FROM items WHERE deletedAt IS NULL ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<ItemEntity>>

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
