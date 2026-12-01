package de.revlog.app.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.Vehicle
import de.revlog.app.format.formatKm
import de.revlog.app.odometer.ReadingAge
import de.revlog.app.odometer.readingAge
import de.revlog.app.ui.components.OutlineButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import java.time.LocalDate

/**
 * The dashboard. For now only the odometer: quick actions, tasks and key figures appear once their features
 * exist.
 */
@Composable
fun OverviewScreen(
    vehicle: Vehicle,
    currentReading: OdometerReading?,
    onUpdateReading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
    ) {
        OdometerPanel(
            km = currentReading?.km ?: vehicle.startOdometerKm,
            readOn = currentReading?.date,
            onUpdateReading = onUpdateReading,
        )
    }
}

private const val MIN_DIGITS = 6

@Composable
private fun OdometerPanel(
    km: Int,
    readOn: LocalDate?,
    onUpdateReading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RevlogTheme.shapes.panel
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(RevlogTheme.colors.panel, shape)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.odometer_title).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.muted,
            )
            Text(
                text = readingAgeText(readOn).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.muted,
            )
        }
        OdometerDigits(km, Modifier.padding(top = 12.dp))
        OutlineButton(
            text = stringResource(R.string.odometer_update),
            icon = RevlogIcons.Edit,
            onClick = onUpdateReading,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

@Composable
private fun readingAgeText(readOn: LocalDate?): String {
    if (readOn == null) return stringResource(R.string.odometer_starting_value)
    return when (val age = readingAge(readOn, LocalDate.now())) {
        ReadingAge.Today -> stringResource(R.string.odometer_read_today)
        ReadingAge.Yesterday -> stringResource(R.string.odometer_read_yesterday)
        is ReadingAge.DaysAgo -> pluralStringResource(R.plurals.odometer_read_days_ago, age.days.toInt(), age.days)
    }
}

/** The odometer as digit cells, padded to six digits with dimmed leading zeros. */
@Composable
private fun OdometerDigits(
    km: Int,
    modifier: Modifier = Modifier,
) {
    val digits = km.toString()
    val padded = digits.padStart(MIN_DIGITS, '0')
    val leadingZeros = padded.length - digits.length
    val cellWidth = if (padded.length > MIN_DIGITS) 38.dp else 44.dp
    val description = stringResource(R.string.odometer_description, formatKm(km))
    Row(
        modifier =
            modifier.clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        padded.forEachIndexed { index, digit ->
            Box(
                modifier =
                    Modifier
                        .size(width = cellWidth, height = 64.dp)
                        .background(RevlogTheme.colors.ground, RevlogTheme.shapes.well)
                        .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, RevlogTheme.shapes.well),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = digit.toString(),
                    style = RevlogTheme.typography.odometerDigit,
                    color = if (index < leadingZeros) RevlogTheme.colors.dim else RevlogTheme.colors.text,
                )
            }
        }
        Text(
            text = stringResource(R.string.unit_km).uppercase(),
            style = RevlogTheme.typography.unit,
            color = RevlogTheme.colors.muted,
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}
