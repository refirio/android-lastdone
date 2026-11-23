package org.refirio.lastdone.data.local.room

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class DateTimeConverters {
    @TypeConverter
    fun encodeLocalDate(value: LocalDate): String = value.format(DateTimeFormatter.ISO_LOCAL_DATE)

    @TypeConverter
    fun decodeLocalDate(value: String): LocalDate = LocalDate.parse(value)

    @TypeConverter
    fun encodeInstant(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun decodeInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
}
