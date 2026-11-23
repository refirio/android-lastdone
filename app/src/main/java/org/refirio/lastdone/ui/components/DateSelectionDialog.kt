package org.refirio.lastdone.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CalendarLocale
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerFormatter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.refirio.lastdone.R

internal fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.toPickerDate(): LocalDate = Instant.ofEpochMilli(this).atOffset(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
internal class PastAndPresentDates(private val today: () -> LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        utcTimeMillis.toPickerDate().let { date -> date.year >= 1 && !date.isAfter(today()) }

    override fun isSelectableYear(year: Int): Boolean = year in 1..today().year
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateSelectionDialog(
    initialDate: LocalDate,
    today: LocalDate,
    currentDate: () -> LocalDate,
    onDismiss: () -> Unit,
    @StringRes titleRes: Int? = null,
    @StringRes confirmRes: Int = R.string.confirm_date,
    onConfirm: (LocalDate) -> Unit,
) {
    val latestToday = rememberUpdatedState(today)
    // The calendar keys cell availability on SelectableDates identity. The text
    // input validator can retain an older instance, so both read the latest date.
    val allowedDates = remember(today) { PastAndPresentDates { latestToday.value } }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.toPickerMillis(),
        yearRange = minOf(1, initialDate.year)..maxOf(9999, initialDate.year, today.year),
        selectableDates = allowedDates,
    )
    val standardFormatter = DatePickerDefaults.dateFormatter()
    val formatter = remember(standardFormatter) { GregorianPickerFormatter(standardFormatter) }
    val candidate = state.selectedDateMillis?.toPickerDate()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = state.selectedDateMillis?.toPickerDate()
                    if (selected != null && selected.year >= 1 && !selected.isAfter(currentDate())) {
                        onConfirm(selected)
                    }
                },
                enabled = candidate != null && candidate.year >= 1 && !candidate.isAfter(today),
            ) { Text(stringResource(confirmRes)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) {
        DatePicker(
            state = state,
            dateFormatter = formatter,
            title = {
                val padding = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                if (titleRes == null) {
                    DatePickerDefaults.DatePickerTitle(state.displayMode, modifier = padding)
                } else {
                    Text(stringResource(titleRes), modifier = padding)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private class GregorianPickerFormatter(private val standard: DatePickerFormatter) : DatePickerFormatter {
    // Android ICU's default calendar can use the Julian calendar before the
    // Gregorian cutover. Keep labels aligned with Material's LocalDate grid.
    override fun formatMonthYear(monthMillis: Long?, locale: CalendarLocale): String? =
        historical(monthMillis)?.format(DateTimeFormatter.ofPattern("LLLL uuuu", locale))
            ?: standard.formatMonthYear(monthMillis, locale)

    override fun formatDate(dateMillis: Long?, locale: CalendarLocale, forContentDescription: Boolean): String? =
        historical(dateMillis)?.format(
            DateTimeFormatter.ofLocalizedDate(if (forContentDescription) FormatStyle.FULL else FormatStyle.MEDIUM)
                .withLocale(locale),
        ) ?: standard.formatDate(dateMillis, locale, forContentDescription)

    private fun historical(millis: Long?): LocalDate? =
        millis?.toPickerDate()?.takeIf { it < GREGORIAN_CUTOVER }
}

private val GREGORIAN_CUTOVER = LocalDate.of(1582, 10, 15)
