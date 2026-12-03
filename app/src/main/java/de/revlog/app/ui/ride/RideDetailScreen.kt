package de.revlog.app.ui.ride

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.data.Ride
import de.revlog.app.format.formatKm
import de.revlog.app.format.formatRideKm
import de.revlog.app.format.formatSpeed
import de.revlog.app.format.formatTimeOfDay
import de.revlog.app.format.formatWeekdayDate
import de.revlog.app.format.formatWhole
import de.revlog.app.ride.NewRoad
import de.revlog.app.ui.components.ConfirmDeleteDialog
import de.revlog.app.ui.components.DetailHeader
import de.revlog.app.ui.components.FactPanel
import de.revlog.app.ui.components.FactRow
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.NoteBlock
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.ScrubPosition
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import kotlin.math.roundToInt

/**
 * A ride: date and times, the track drawn on a blank canvas, distance and moving time, the other stats, the
 * odometer at the finish and the note, and GPX export. A manual ride shows date, distance and note. Edit, combine
 * with the next ride (only when it can be, see [RideDetailViewModel.next]) and delete sit behind "more", which a read-only view (archived vehicle) leaves out. [onDone] follows a delete.
 */
@Composable
fun RideDetailScreen(
    viewModel: RideDetailViewModel,
    readOnly: Boolean,
    onBack: () -> Unit,
    onEdit: (ride: Ride) -> Unit,
    onDone: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.deleted) { if (viewModel.deleted) currentOnDone() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val newRoad by viewModel.newRoad.collectAsStateWithLifecycle()
    val next by viewModel.next.collectAsStateWithLifecycle()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        val current = state ?: return@Column
        val ride = current.details.ride
        val title = rideTitle(ride)
        val gpxLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(GPX_MIME_TYPE)) { uri ->
                if (uri != null) viewModel.exportGpx(uri, title)
            }
        DetailHeader(
            title = title,
            subtitle =
                stringResource(
                    R.string.joined_pair,
                    stringResource(if (ride.automatic) R.string.ride_kind_automatic else R.string.entry_kind_ride),
                    current.vehicle.name,
                ),
            onBack = onBack,
            actions =
                if (readOnly) {
                    emptyList()
                } else {
                    listOfNotNull(
                        MenuAction(RevlogIcons.Edit, stringResource(R.string.ride_edit)) { onEdit(ride) },
                        next?.let {
                            MenuAction(
                                RevlogIcons.Combine,
                                stringResource(R.string.ride_combine),
                                viewModel::openCombine,
                            )
                        },
                        MenuAction(RevlogIcons.Trash, stringResource(R.string.entry_delete)) {
                            viewModel.confirmDelete =
                                true
                        },
                    )
                },
            onOpenSettings = onOpenSettings,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DateLine(ride)
            if (!ride.manual) {
                val scrub = remember { ScrubPosition() }
                TrackPanel(ride, viewModel.track, scrub, newRoad)
                viewModel.profile?.let { RideGraphs(it, scrub) }
            }
            BigFigures(ride)
            if (!ride.manual) StatsGrid(ride)
            FactPanel {
                val road = newRoad
                if (!ride.manual && road != null) {
                    FactRow(
                        label = stringResource(R.string.ride_new_road),
                        value = newRoadText(road.newMetres, ride.distanceMetres),
                        numeric = true,
                    )
                }
                if (!ride.manual) {
                    FactRow(
                        label = stringResource(R.string.ride_odometer_at_finish),
                        value = current.details.reading?.let { stringResource(R.string.km_value, formatKm(it.km)) },
                        numeric = true,
                    )
                }
                NoteBlock(ride.notes)
            }
            val track = viewModel.track
            if (!ride.manual && track != null && track.any { it.isNotEmpty() }) {
                PrimaryButton(
                    text = stringResource(R.string.ride_export_gpx),
                    icon = RevlogIcons.Download,
                    onClick = {
                        try {
                            gpxLauncher.launch("revlog-ride-${ride.date}.gpx")
                        } catch (_: ActivityNotFoundException) {
                            viewModel.pickerUnavailable()
                        }
                    },
                )
                if (viewModel.gpxFailed) {
                    Text(
                        stringResource(R.string.ride_gpx_failed),
                        style = RevlogTheme.typography.bodySmall,
                        color = RevlogTheme.colors.overdue,
                    )
                }
            }
        }
    }
    val choice = viewModel.combineChoice
    val first = state?.details
    val second = next
    if (choice != null && first != null && second != null && !readOnly) {
        CombineRidesSheet(
            first = first,
            second = second,
            choice = choice,
            failure = viewModel.combineFailure,
            onChoice = { viewModel.combineChoice = it },
            onCombine = viewModel::combine,
            onDismiss = viewModel::closeCombine,
        )
    }
    if (viewModel.confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.entry_delete),
            text = stringResource(R.string.ride_delete_text),
            onConfirm = viewModel::delete,
            onDismiss = { viewModel.confirmDelete = false },
        )
    }
}

private const val GPX_MIME_TYPE = "application/gpx+xml"

/** New road in km with one decimal and its share of the ride's distance, "18.2 km (34%)". */
@Composable
private fun newRoadText(
    newMetres: Double,
    distanceMetres: Long,
): String {
    val km = formatRideKm(newMetres)
    if (distanceMetres <= 0) return stringResource(R.string.km_value, km)
    val percent = (newMetres * 100 / distanceMetres).roundToInt().coerceIn(0, 100)
    return stringResource(R.string.ride_new_road_value, km, percent)
}

@Composable
private fun DateLine(ride: Ride) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(formatWeekdayDate(ride.date), style = RevlogTheme.typography.body, color = RevlogTheme.colors.text)
        val start = ride.startedAt
        val end = ride.endedAt
        if (start != null && end != null) {
            Text(
                stringResource(R.string.ride_time_range, formatTimeOfDay(start), formatTimeOfDay(end)),
                style = RevlogTheme.typography.numberSmall,
                color = RevlogTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun TrackPanel(
    ride: Ride,
    track: de.revlog.app.ride.Track?,
    scrub: ScrubPosition,
    newRoad: NewRoad?,
) {
    val shape = RevlogTheme.shapes.panel
    Box(
        Modifier
            .fillMaxWidth()
            .background(RevlogTheme.colors.panel, shape)
            .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
            .padding(16.dp),
    ) {
        val well = RevlogTheme.shapes.well
        Box(
            Modifier
                .fillMaxWidth()
                .height(208.dp)
                .background(RevlogTheme.colors.ground, well)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, well),
            contentAlignment = Alignment.Center,
        ) {
            when {
                track == null -> {
                    Unit
                }

                track.all { it.isEmpty() } -> {
                    Text(
                        stringResource(R.string.ride_track_empty),
                        style = RevlogTheme.typography.bodySmall,
                        color = RevlogTheme.colors.muted,
                    )
                }

                else -> {
                    TrackDrawing(
                        track = track,
                        live = false,
                        description =
                            if (newRoad != null) {
                                stringResource(
                                    R.string.ride_track_new_description,
                                    formatRideKm(ride.distanceMetres.toDouble()),
                                    formatRideKm(newRoad.newMetres),
                                )
                            } else {
                                stringResource(
                                    R.string.ride_track_description,
                                    formatRideKm(ride.distanceMetres.toDouble()),
                                )
                            },
                        modifier = Modifier.fillMaxSize(),
                        scrub = scrub,
                        newStretches = newRoad?.stretches,
                    )
                }
            }
        }
    }
}

/** Distance and moving time in large numbers, their units small beside them. */
@Composable
private fun BigFigures(ride: Ride) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val km = formatRideKm(ride.distanceMetres.toDouble())
        val unitKm = stringResource(R.string.unit_km)
        BigFigure(
            label = stringResource(R.string.ride_distance),
            parts = listOf(km to unitKm),
            description = stringResource(R.string.km_value, km),
            modifier = Modifier.weight(1f),
        )
        val moving = ride.movingSeconds
        if (moving != null) {
            val minutes = moving / 60
            val unitH = stringResource(R.string.unit_h)
            val unitMin = stringResource(R.string.unit_min)
            BigFigure(
                label = stringResource(R.string.ride_moving_time),
                parts =
                    if (minutes >= 60) {
                        listOf((minutes / 60).toString() to unitH, (minutes % 60).toString() to unitMin)
                    } else {
                        listOf(minutes.toString() to unitMin)
                    },
                description = durationText(moving),
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun BigFigure(
    label: String,
    parts: List<Pair<String, String>>,
    description: String,
    modifier: Modifier = Modifier,
) {
    val unitStyle =
        RevlogTheme.typography.unit
            .toSpanStyle()
            .copy(color = RevlogTheme.colors.muted)
    val text =
        buildAnnotatedString {
            parts.forEachIndexed { i, (value, unit) ->
                if (i > 0) append(" ")
                append(value)
                withStyle(unitStyle) { append(" ${unit.uppercase()}") }
            }
        }
    Column(
        modifier.clearAndSetSemantics { contentDescription = "$label: $description" },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label.uppercase(), style = RevlogTheme.typography.section, color = RevlogTheme.colors.muted)
        Text(text, style = RevlogTheme.typography.odometerDigit, color = RevlogTheme.colors.text, maxLines = 1)
    }
}

@Composable
private fun StatsGrid(ride: Ride) {
    val none = stringResource(R.string.figure_none)
    val kmh = stringResource(R.string.unit_kmh)
    val shape = RevlogTheme.shapes.panel
    Column(
        Modifier
            .fillMaxWidth()
            .background(RevlogTheme.colors.panel, shape)
            .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Stat(
                ride.durationSeconds?.let {
                    durationText(it)
                } ?: none,
                null,
                stringResource(R.string.ride_total_duration),
                Modifier.weight(1f),
            )
            StatDivider()
            Stat(
                ride.averageSpeedMps?.let {
                    formatSpeed(it, 1)
                } ?: none,
                kmh,
                stringResource(R.string.ride_avg_moving),
                Modifier.weight(1f),
            )
        }
        Spacer(Modifier.fillMaxWidth().height(RevlogTheme.shapes.hairline).background(RevlogTheme.colors.line))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Stat(
                ride.maxSpeedMps?.let {
                    formatSpeed(it, 0)
                } ?: none,
                kmh,
                stringResource(R.string.ride_max_speed),
                Modifier.weight(1f),
            )
            StatDivider()
            Stat(
                ride.elevationGainMetres?.let { formatWhole(it.toLong()) } ?: none,
                stringResource(R.string.unit_m),
                stringResource(R.string.ride_elevation_gain),
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatDivider() {
    Spacer(Modifier.width(RevlogTheme.shapes.hairline).fillMaxHeight().background(RevlogTheme.colors.line))
}

@Composable
private fun Stat(
    value: String,
    unit: String?,
    label: String,
    modifier: Modifier = Modifier,
) {
    val unitStyle =
        RevlogTheme.typography.numberSmall
            .toSpanStyle()
            .copy(color = RevlogTheme.colors.muted)
    val text =
        buildAnnotatedString {
            append(value)
            if (unit != null) withStyle(unitStyle) { append(" $unit") }
        }
    Column(
        modifier
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .clearAndSetSemantics { contentDescription = "$label: $value ${unit.orEmpty()}" },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, style = RevlogTheme.typography.numberMedium, color = RevlogTheme.colors.text, maxLines = 1)
        Text(label.uppercase(), style = RevlogTheme.typography.label, color = RevlogTheme.colors.muted)
    }
}
