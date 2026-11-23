package org.refirio.lastdone.domain.rules

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DateRulesTest {
    @Test
    fun relativeTextCoversPastPresentFutureAndMissingHistory() {
        val today = LocalDate.of(2024, 3, 1)

        assertEquals("未記録", relativeDateText(null, today))
        assertEquals("今日", relativeDateText(today, today))
        assertEquals("昨日", relativeDateText(today.minusDays(1), today))
        assertEquals("3日前", relativeDateText(today.minusDays(3), today))
        assertEquals("明日", relativeDateText(today.plusDays(1), today))
        assertEquals("4日後", relativeDateText(today.plusDays(4), today))
    }

    @Test
    fun springAndAutumnDstDaysAreStillOneCalendarDayApart() {
        val zone = ZoneId.of("America/New_York")
        val spring = LocalDate.of(2024, 3, 10)
        val autumn = LocalDate.of(2024, 11, 3)

        for ((date, hours) in listOf(spring to 23L, autumn to 25L)) {
            val nextDay = date.plusDays(1)
            val elapsed = Duration.between(date.atStartOfDay(zone), nextDay.atStartOfDay(zone))
            assertEquals(hours, elapsed.toHours())
            assertEquals("昨日", relativeDateText(date, nextDay))
        }
    }

    @Test
    fun restorationDeadlineIs168HoursAcrossDst() {
        val zone = ZoneId.of("America/New_York")
        val deletedAt = Instant.parse("2024-03-08T17:00:00Z")
        val deadline = restoreDeadline(deletedAt)

        assertEquals(Instant.parse("2024-03-15T17:00:00Z"), deadline)
        assertEquals(12, deletedAt.atZone(zone).hour)
        assertEquals(13, deadline.atZone(zone).hour)
    }
}
