package org.refirio.lastdone.ui.components

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.refirio.lastdone.R

internal fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.toPickerDate(): LocalDate = Instant.ofEpochMilli(this).atOffset(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
internal class PastAndPresentDates(private val today: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        !utcTimeMillis.toPickerDate().isAfter(today)

    override fun isSelectableYear(year: Int): Boolean = year <= today.year
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateSelectionDialog(
    initialDate: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    key(today) {
        val allowedDates = remember(today) { PastAndPresentDates(today) }
        val defaultYears = DatePickerDefaults.YearRange
        val yearRange = minOf(defaultYears.first, initialDate.year)..maxOf(defaultYears.last, today.year, initialDate.year)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.toPickerMillis(),
            yearRange = yearRange,
            selectableDates = allowedDates,
        )
        val candidate = state.selectedDateMillis?.toPickerDate()
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = { candidate?.let(onConfirm) },
                    enabled = candidate != null && !candidate.isAfter(today),
                ) { Text(stringResource(R.string.confirm_date)) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DatePicker(state = state)
        }
    }
}
