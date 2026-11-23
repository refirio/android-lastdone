package org.refirio.lastdone.data.local.room

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String?,
    val memo: String?,
    val sortOrder: Int,
    val createdAt: Instant,
    val deletedAt: Instant? = null,
)
