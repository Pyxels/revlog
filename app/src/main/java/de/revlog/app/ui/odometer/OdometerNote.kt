package de.revlog.app.ui.odometer

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.revlog.app.R
import de.revlog.app.data.OdometerReading
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatKm
import de.revlog.app.odometer.ReadingCheck
import de.revlog.app.ui.components.FieldNote

/**
 * The line under an odometer field: the missing-value error, the neighbour warning once saving was tried, or the
 * last reading (the starting odometer without one) as a live hint.
 */
@Composable
fun odometerNote(
    missingValue: Boolean,
    warning: ReadingCheck?,
    lastReading: OdometerReading?,
    startKm: Int,
): FieldNote {
    if (missingValue) return FieldNote.Error(stringResource(R.string.odometer_missing))
    when (warning) {
        is ReadingCheck.BelowPrevious -> {
            return FieldNote.Warning(
                stringResource(
                    R.string.odometer_warning_below_previous,
                    formatKm(warning.previous.km),
                    formatDate(warning.previous.date),
                ),
            )
        }

        is ReadingCheck.AboveNext -> {
            return FieldNote.Warning(
                stringResource(
                    R.string.odometer_warning_above_next,
                    formatKm(warning.next.km),
                    formatDate(warning.next.date),
                ),
            )
        }

        is ReadingCheck.BelowStart -> {
            return FieldNote.Warning(stringResource(R.string.odometer_warning_below_start, formatKm(warning.startKm)))
        }

        ReadingCheck.Fits, null -> {}
    }
    return FieldNote.Hint(
        if (lastReading != null) {
            stringResource(R.string.odometer_last_reading, formatKm(lastReading.km), formatDate(lastReading.date))
        } else {
            stringResource(R.string.odometer_start_reading, formatKm(startKm))
        },
    )
}
