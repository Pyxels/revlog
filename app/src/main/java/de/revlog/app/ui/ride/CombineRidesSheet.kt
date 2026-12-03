package de.revlog.app.ui.ride

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.data.CombineChoice
import de.revlog.app.data.CombinePick
import de.revlog.app.data.CombineResult
import de.revlog.app.data.Ride
import de.revlog.app.data.RideDetails
import de.revlog.app.data.combinedRide
import de.revlog.app.data.joinedNotes
import de.revlog.app.format.formatDayMonth
import de.revlog.app.format.formatKm
import de.revlog.app.format.formatRideKm
import de.revlog.app.format.formatSpeed
import de.revlog.app.format.formatTimeOfDay
import de.revlog.app.format.formatWhole
import de.revlog.app.ui.components.ChoiceField
import de.revlog.app.ui.components.FactPanel
import de.revlog.app.ui.components.FactRow
import de.revlog.app.ui.components.Figure
import de.revlog.app.ui.components.FiguresPanel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.WrappingChoiceField
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/**
 * The sheet that combines the ride [first] with the [second], the next one: both rides in brief, the combined
 * figures, then the title, the note (either or both; only offered when both have one) and the odometer (only offered
 * when both have one) as [choice] picks, and Combine or Cancel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CombineRidesSheet(
    first: RideDetails,
    second: RideDetails,
    choice: CombineChoice,
    failure: CombineResult?,
    onChoice: (CombineChoice) -> Unit,
    onCombine: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
        shape = RevlogTheme.shapes.panel,
        containerColor = RevlogTheme.colors.panel,
        contentColor = RevlogTheme.colors.text,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = RevlogTheme.colors.line) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.ride_combine).uppercase(),
                style = RevlogTheme.typography.formTitle,
                color = RevlogTheme.colors.text,
            )
            FactPanel {
                FactRow(
                    label = stringResource(R.string.ride_combine_first),
                    value = rideBrief(first.ride),
                    numeric = true,
                )
                FactRow(
                    label = stringResource(R.string.ride_combine_next),
                    value = rideBrief(second.ride),
                    numeric = true,
                )
            }
            CombinedFigures(combinedRide(first.ride, second.ride, emptyList(), emptyList(), choice).ride)
            val titles = listOf(CombinePick.First to first.ride, CombinePick.Second to second.ride)
            if (first.ride.title != second.ride.title) {
                WrappingChoiceField(
                    label = stringResource(R.string.ride_title),
                    options = titles.map { it.first },
                    selected = choice.title,
                    optionLabel = { pick -> rideTitle(titles.first { it.first == pick }.second) },
                    onSelect = { onChoice(choice.copy(title = it)) },
                )
            }
            NoteChoice(first.ride, second.ride, choice, onChoice)
            val firstReading = first.reading
            val secondReading = second.reading
            if (firstReading != null && secondReading != null) {
                ChoiceField(
                    label = stringResource(R.string.ride_odometer_at_finish),
                    options = listOf(CombinePick.First, CombinePick.Second),
                    selected = choice.reading,
                    optionLabel = {
                        val km = if (it == CombinePick.First) firstReading.km else secondReading.km
                        stringResource(R.string.km_value, formatKm(km))
                    },
                    onSelect = { onChoice(choice.copy(reading = it)) },
                )
            }
            Text(
                stringResource(R.string.ride_combine_text),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.muted,
            )
            if (failure != null && failure != CombineResult.Done) {
                Text(
                    stringResource(
                        if (failure ==
                            CombineResult.TooLong
                        ) {
                            R.string.ride_combine_too_long
                        } else {
                            R.string.ride_combine_failed
                        },
                    ),
                    style = RevlogTheme.typography.bodySmall,
                    color = RevlogTheme.colors.overdue,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            PrimaryButton(
                text = stringResource(R.string.ride_combine_confirm),
                icon = RevlogIcons.Combine,
                onClick = onCombine,
            )
            PanelButton(
                text = stringResource(R.string.cancel),
                icon = null,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** "21 Nov, 08:12 · 42.3 km": the start and distance of a ride. */
@Composable
private fun rideBrief(ride: Ride): String {
    val day = formatDayMonth(ride.date)
    val start = ride.startedAt
    val time = if (start == null) day else stringResource(R.string.ride_combine_day_time, day, formatTimeOfDay(start))
    return stringResource(
        R.string.joined_pair,
        time,
        stringResource(R.string.km_value, formatRideKm(ride.distanceMetres.toDouble())),
    )
}

/** The figures of the combined ride: two by two: distance and moving time, duration and average speed, max speed and gain. */
@Composable
private fun CombinedFigures(ride: Ride) {
    val kmh = stringResource(R.string.unit_kmh)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.ride_combine_result).uppercase(),
            style = RevlogTheme.typography.section,
            color = RevlogTheme.colors.muted,
        )
        FiguresPanel(
            listOf(
                Figure(
                    stringResource(R.string.km_value, formatRideKm(ride.distanceMetres.toDouble())),
                    stringResource(R.string.ride_distance),
                ),
                Figure(ride.movingSeconds?.let { durationText(it) }, stringResource(R.string.ride_moving_time)),
            ),
        )
        FiguresPanel(
            listOf(
                Figure(ride.durationSeconds?.let { durationText(it) }, stringResource(R.string.ride_total_duration)),
                Figure(
                    ride.averageSpeedMps?.let { "${formatSpeed(it, 1)} $kmh" },
                    stringResource(R.string.ride_avg_moving),
                ),
            ),
        )
        FiguresPanel(
            listOf(
                Figure(ride.maxSpeedMps?.let { "${formatSpeed(it, 0)} $kmh" }, stringResource(R.string.ride_max_speed)),
                Figure(
                    ride.elevationGainMetres?.let { "${formatWhole(it.toLong())} ${stringResource(R.string.unit_m)}" },
                    stringResource(R.string.ride_elevation_gain),
                ),
            ),
        )
    }
}

/**
 * The note picker, only when both rides have a note: the first's, the next's or both (left out when joined they
 * would be longer than a note takes), with the picked note below.
 */
@Composable
private fun NoteChoice(
    first: Ride,
    second: Ride,
    choice: CombineChoice,
    onChoice: (CombineChoice) -> Unit,
) {
    val firstNote = first.notes?.takeIf { it.isNotBlank() } ?: return
    val secondNote = second.notes?.takeIf { it.isNotBlank() } ?: return
    val joined = joinedNotes(firstNote, secondNote)
    val options = noteChoices(firstNote, secondNote)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceField(
            label = stringResource(R.string.form_notes),
            options = options,
            selected = choice.note,
            optionLabel = {
                stringResource(
                    when (it) {
                        CombinePick.First -> R.string.ride_combine_pick_first
                        CombinePick.Second -> R.string.ride_combine_pick_next
                        CombinePick.Both -> R.string.ride_combine_pick_both
                    },
                )
            },
            onSelect = { onChoice(choice.copy(note = it)) },
        )
        Text(
            when (choice.note) {
                CombinePick.First -> firstNote
                CombinePick.Second -> secondNote
                CombinePick.Both -> joined.orEmpty()
            },
            style = RevlogTheme.typography.bodySmall,
            color = RevlogTheme.colors.muted,
            maxLines = 6,
        )
    }
}
