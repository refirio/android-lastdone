package org.refirio.lastdone.data.local.room

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate

@Entity(
    tableName = "histories",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["itemId", "performedAt"], unique = true)],
)
data class HistoryEntity(
    @PrimaryKey val id: String,
    val itemId: String,
    val performedAt: LocalDate,
    val createdAt: Instant,
)
