package org.refirio.lastdone.data.local.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(history: HistoryEntity)

    @Query("SELECT * FROM histories WHERE id = :id")
    suspend fun findById(id: String): HistoryEntity?

    @Query("SELECT * FROM histories WHERE itemId = :itemId ORDER BY performedAt DESC")
    fun observeByItemId(itemId: String): Flow<List<HistoryEntity>>

    @Query("SELECT id FROM histories WHERE itemId = :itemId AND performedAt = :date")
    suspend fun findIdByDay(itemId: String, date: LocalDate): String?

    @Update
    suspend fun update(history: HistoryEntity): Int

    @Query("DELETE FROM histories WHERE id = :id")
    suspend fun deleteById(id: String): Int
}
