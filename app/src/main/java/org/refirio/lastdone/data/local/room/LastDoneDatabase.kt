package org.refirio.lastdone.data.local.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [ItemEntity::class, HistoryEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(DateTimeConverters::class)
abstract class LastDoneDatabase : RoomDatabase() {
    abstract fun itemDao(): ItemDao

    abstract fun historyDao(): HistoryDao
}
