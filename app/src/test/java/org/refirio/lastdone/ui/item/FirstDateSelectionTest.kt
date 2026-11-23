package org.refirio.lastdone.ui.item

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.refirio.lastdone.ui.components.PastAndPresentDates
import org.refirio.lastdone.ui.components.toPickerDate
import org.refirio.lastdone.ui.components.toPickerMillis

class FirstDateSelectionTest {
    @Test
    fun materialPickerValuesRepresentUtcMidnight() {
        val day = LocalDate.of(2024, 3, 9)
        assertEquals(Instant.parse("2024-03-09T00:00:00Z").toEpochMilli(), day.toPickerMillis())
        assertEquals(day, day.toPickerMillis().toPickerDate())
        val earliest = LocalDate.of(1, 1, 1)
        assertEquals(earliest, earliest.toPickerMillis().toPickerDate())
    }

    @Test
    fun selectableDaysIncludeTodayAndRejectFutureDatesAndYears() {
        val today = LocalDate.of(2024, 12, 31)
        val dates = PastAndPresentDates { today }
        assertTrue(dates.isSelectableDate(today.minusDays(1).toPickerMillis()))
        assertTrue(dates.isSelectableDate(today.toPickerMillis()))
        assertFalse(dates.isSelectableDate(today.plusDays(1).toPickerMillis()))
        assertFalse(dates.isSelectableYear(2025))
        assertTrue(dates.isSelectableDate(LocalDate.of(1, 1, 1).toPickerMillis()))
        assertFalse(dates.isSelectableDate(LocalDate.of(0, 12, 31).toPickerMillis()))
    }
}
