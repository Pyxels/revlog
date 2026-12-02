package de.revlog.app.ui.ride

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.data.MapRideRow
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatRideKmWhole
import de.revlog.app.format.formatWhole
import de.revlog.app.ride.NewRoad
import de.revlog.app.ride.RideMap
import de.revlog.app.ride.mapLevel
import de.revlog.app.ride.nextHitRide
import de.revlog.app.ride.ridesHit
import de.revlog.app.ride.stretchOf
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PeriodSwitcher
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** Space kept around all tracks when the map opens fitted to them. */
private val FitPadding = 24.dp

/** The closest zoom: this many metres per dp, about 600 m across a phone. */
private const val CLOSEST_METRES_PER_DP = 1.5f

/** Width of every track line; the selected ride is drawn wider, with a ground-coloured casing. */
private val LineWidth = 1.5.dp
private val SelectedWidth = 2.5.dp
private val CasingWidth = 5.5.dp

/** Alpha of a track line; lines add up, so about four rides on a road reach the full accent and more glow brighter. */
private const val LINE_ALPHA = 0.25f

/** How much of the other tracks' glow stays while a ride is selected, so the selected one stands out. */
private const val DIMMED_GLOW = 0.3f

/** Alpha of the selected ride on roads ridden before, once its new road is known: below its new road, above the rest. */
private const val SELECTED_KNOWN_ALPHA = 0.55f

/** How far from a tap a line still counts as tapped. */
private val HitTolerance = 20.dp

/** A duration from this many hours on shows whole hours only, so the summary stays one line. */
private const val WHOLE_HOURS_FROM = 10

/**
 * The map view of the Rides tab: the period switcher (all time, then back through the years with rides), the
 * filter's figures and the map of its recorded tracks. Blank while loading. [newRoad] (by ride id, null while it is
 * counted) adds the filter's new road and shows the selected ride's new road brighter.
 */
@Composable
fun RideMapContent(
    state: RideMapState?,
    filter: MapFilter,
    newRoad: Map<Long, NewRoad>?,
    camera: MapCamera,
    onStepPeriod: (forward: Boolean) -> Unit,
    onOpenRide: (MapRideRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state == null) return@Column
        PeriodControl(filter, state.years, onStepPeriod)
        if (state.summary.rides > 0) {
            val newMetres = newRoad?.let { all -> state.rides.keys.sumOf { all[it]?.newMetres ?: 0.0 } }
            SummaryStrip(state.summary, newMetres)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 16.dp)) {
            val map = state.map
            val paths = state.paths
            if (map == null || paths == null) {
                Placeholder(
                    title = stringResource(R.string.rides_map_empty_title),
                    body = stringResource(R.string.rides_map_empty_body),
                )
            } else {
                RideMapCanvas(map, paths, state.rides, newRoad, camera, onOpenRide, Modifier.fillMaxSize())
            }
        }
    }
}

/**
 * The requested period of [filter] between previous and next: all time comes after the [years] with rides (oldest
 * first), so previous steps back from all time to the newest year.
 */
@Composable
private fun PeriodControl(
    filter: MapFilter,
    years: List<Int>,
    onStep: (forward: Boolean) -> Unit,
) {
    val periods = mapPeriods(years)
    val index = periodIndex(periods, filter.year)
    val allTime = stringResource(R.string.rides_map_all_time)
    val none = stringResource(R.string.rides_map_no_period)

    fun name(i: Int): String = if (i !in periods.indices) none else periods[i]?.toString() ?: allTime
    val year = filter.year
    PeriodSwitcher(
        text = year?.toString() ?: allTime.uppercase(),
        textStyle = if (year != null) RevlogTheme.typography.numberMedium else RevlogTheme.typography.buttonLarge,
        previousDescription = stringResource(R.string.rides_map_previous, name(index - 1)),
        nextDescription = stringResource(R.string.rides_map_next, name(index + 1)),
        onPrevious = if (index > 0) ({ onStep(false) }) else null,
        onNext = if (index < periods.lastIndex) ({ onStep(true) }) else null,
    )
}

/**
 * Rides, distance, moving time and elevation gain of the filter in one panel, below them its [newMetres] of new road
 * (a dash while counted) and the roads ridden, and the rides without a track.
 */
@Composable
private fun SummaryStrip(
    summary: MapSummary,
    newMetres: Double?,
) {
    val none = stringResource(R.string.figure_none)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Panel {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, end = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryCell(stringResource(R.string.rides_map_rides), formatWhole(summary.rides.toLong()))
                SummaryCell(
                    stringResource(R.string.rides_map_distance),
                    stringResource(R.string.km_value, formatRideKmWhole(summary.distanceMetres.toDouble())),
                )
                SummaryCell(
                    stringResource(R.string.rides_map_moving),
                    summary.movingSeconds?.let { totalDurationText(it) } ?: none,
                )
                SummaryCell(
                    stringResource(R.string.rides_map_climbed),
                    summary.elevationGainMetres?.let { stringResource(R.string.m_value, formatWhole(it)) } ?: none,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, end = 14.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                SummaryCell(
                    stringResource(R.string.rides_map_new_road),
                    newMetres?.let { stringResource(R.string.km_value, formatRideKmWhole(it)) } ?: none,
                )
                SummaryCell(
                    stringResource(R.string.rides_map_roads_ridden),
                    stringResource(R.string.km_value, formatRideKmWhole(summary.roadsRiddenMetres)),
                )
            }
        }
        if (summary.withoutTrack > 0) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.rides_map_without_track,
                        summary.withoutTrack,
                        summary.withoutTrack,
                    ),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun SummaryCell(
    label: String,
    value: String,
) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label.uppercase(), style = RevlogTheme.typography.label, color = RevlogTheme.colors.muted, maxLines = 1)
        Text(value, style = RevlogTheme.typography.numberSmall, color = RevlogTheme.colors.text, maxLines = 1)
    }
}

/** A total duration: whole hours from [WHOLE_HOURS_FROM] hours on, else as [durationText]. */
@Composable
private fun totalDurationText(seconds: Long): String {
    val hours = seconds / 3600
    return if (hours >= WHOLE_HOURS_FROM) stringResource(R.string.duration_h, hours.toInt()) else durationText(seconds)
}

/**
 * The tracks of [map] on a blank canvas, north up, fitted on open: each a thin accent line at low alpha, added up so
 * roads ridden often glow brighter. Pinch zooms, a drag pans (both bounded); a tap selects the newest ride whose line passes
 * within [HitTolerance], and a tap there again the next one, drawn at full strength on top of the dimmed others with a chip that opens it; a tap elsewhere clears it.
 * Once its [newRoad] is known, the selected ride is drawn in full only on its new road and a little dimmed elsewhere.
 */
@Composable
private fun RideMapCanvas(
    map: RideMap,
    paths: MapPaths,
    rides: Map<Long, MapRideRow>,
    newRoad: Map<Long, NewRoad>?,
    camera: MapCamera,
    onOpenRide: (MapRideRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RevlogTheme.colors
    val labelStyle = RevlogTheme.typography.label.copy(color = colors.muted)
    val measurer = rememberTextMeasurer()
    val north = stringResource(R.string.ride_track_north)
    val kmUnit = stringResource(R.string.unit_km).uppercase()
    val mUnit = stringResource(R.string.unit_m).uppercase()
    val description = pluralStringResource(R.plurals.rides_map_description, map.rides.size, map.rides.size)
    val density = LocalDensity.current
    val padding = with(density) { FitPadding.toPx() }
    val closest = with(density) { 1 / (CLOSEST_METRES_PER_DP * 1.dp.toPx()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    // Also after a reset, which can leave the same map shown (a filter changed and changed back before it loaded)
    val unfitted by remember(camera) { derivedStateOf { camera.scale == 0f } }
    LaunchedEffect(map, canvasSize, padding, closest, unfitted) {
        camera.layout(map.bounds, canvasSize.width, canvasSize.height, padding, closest)
    }
    val selected = camera.selectedRideId?.let { id -> map.rides.indexOfFirst { it.rideId == id } } ?: -1
    // A selected ride that left the map (deleted, or no longer in the filter) is no longer selected
    LaunchedEffect(map, selected) {
        if (selected < 0) camera.selectedRideId = null
    }
    // The selected ride's new stretches in map metres, along its stored track; null until its new road is known
    val selectedRide = map.rides.getOrNull(selected)
    val selectedNew = selectedRide?.let { newRoad?.get(it.rideId) }
    val newPaths =
        remember(selectedRide, selectedNew) {
            if (selectedRide == null || selectedNew == null) return@remember null
            val segments = selectedRide.levels.first()
            selectedNew.stretches.mapNotNull { stretch ->
                segments.getOrNull(stretch.segment)?.let { xy ->
                    val part = stretchOf(xy, stretch.from, stretch.to)
                    Path().apply {
                        moveTo(part[0], part[1])
                        for (i in 2 until part.size step 2) lineTo(part[i], part[i + 1])
                    }
                }
            }
        }
    val shape = RevlogTheme.shapes.panel
    Box(modifier.clip(shape).border(RevlogTheme.shapes.hairline, colors.line, shape)) {
        Spacer(
            Modifier
                .matchParentSize()
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Image
                }.onSizeChanged { canvasSize = it }
                .pointerInput(camera) {
                    detectTransformGestures { centroid, pan, zoom, _ -> camera.transform(centroid, pan, zoom) }
                }.pointerInput(map, camera) {
                    detectTapGestures { at ->
                        if (camera.scale <= 0f) return@detectTapGestures
                        val point = camera.toMap(at)
                        val hit =
                            ridesHit(map.rides, point.x, point.y, HitTolerance.toPx() / camera.scale)
                                .map { map.rides[it].rideId }
                        camera.selectedRideId = nextHitRide(hit, camera.selectedRideId)
                        camera.hitRideIds = hit
                    }
                }
                // Its own layer, so the added-up lines blend with the ground drawn inside it, not with the screen
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawBehind {
                    drawRect(colors.ground)
                    val scale = camera.scale
                    if (scale <= 0f) return@drawBehind
                    val ridePaths = paths.levels[mapLevel(1.0 / scale).coerceIn(paths.levels.indices)]
                    // Rides entirely outside the view (with room for the widest line) are not drawn
                    val margin = CasingWidth.toPx() / scale
                    val left = camera.centreX - size.width / 2 / scale - margin
                    val right = camera.centreX + size.width / 2 / scale + margin
                    val top = camera.centreY - size.height / 2 / scale - margin
                    val bottom = camera.centreY + size.height / 2 / scale + margin

                    fun visible(i: Int): Boolean {
                        val box = map.rides[i].bounds
                        return box.right >= left && box.left <= right && box.bottom >= top && box.top <= bottom
                    }
                    withTransform({
                        translate(size.width / 2, size.height / 2)
                        scale(scale, scale, pivot = Offset.Zero)
                        translate(-camera.centreX, -camera.centreY)
                    }) {
                        val line = Stroke(LineWidth.toPx() / scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        ridePaths.forEachIndexed { i, path ->
                            if (visible(i)) {
                                drawPath(
                                    path,
                                    colors.accent,
                                    alpha = LINE_ALPHA,
                                    style = line,
                                    blendMode = BlendMode.Plus,
                                )
                            }
                        }
                        if (selected in ridePaths.indices) {
                            // A ground-coloured veil dims the other tracks, the busiest roads included
                            drawRect(
                                colors.ground,
                                topLeft = Offset(left, top),
                                size = Size(right - left, bottom - top),
                                alpha = 1 - DIMMED_GLOW,
                            )
                        }
                        if (selected in ridePaths.indices && visible(selected)) {
                            val path = ridePaths[selected]
                            val casing =
                                Stroke(CasingWidth.toPx() / scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            val strong =
                                Stroke(SelectedWidth.toPx() / scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            drawPath(path, colors.ground, style = casing)
                            if (newPaths != null) {
                                drawPath(path, colors.accent, alpha = SELECTED_KNOWN_ALPHA, style = strong)
                                newPaths.forEach { drawPath(it, colors.accent, style = strong) }
                            } else {
                                drawPath(path, colors.accent, style = strong)
                            }
                        }
                    }
                    drawNorthArrow(north, measurer, labelStyle, colors.muted)
                    drawScaleBar(1.0 / scale, measurer, labelStyle, colors.muted, kmUnit, mUnit)
                },
        )
        val row = map.rides.getOrNull(selected)?.let { rides[it.rideId] }
        if (row != null) {
            // Of several rides on the tapped road: which one this is, so a tap there again steps to the next
            val hits = camera.hitRideIds.filter { id -> map.rides.any { it.rideId == id } }
            val position = hits.indexOf(row.ride.id).takeIf { hits.size > 1 && it >= 0 }
            SelectedRideChip(
                row = row,
                position = position?.let { it + 1 to hits.size },
                onOpen = { onOpenRide(row) },
                modifier = Modifier.align(Alignment.TopStart).padding(start = 44.dp, top = 8.dp, end = 8.dp),
            )
        }
    }
}

/** The selected ride: title, date and distance in a panel-styled chip that opens it. */
@Composable
private fun SelectedRideChip(
    row: MapRideRow,
    position: Pair<Int, Int>?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ride = row.ride
    val shape = RevlogTheme.shapes.button
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(RevlogTheme.colors.panel)
                .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(start = 14.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                rideTitle(ride),
                style = RevlogTheme.typography.body,
                color = RevlogTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(
                    R.string.joined_pair,
                    formatDate(ride.date),
                    stringResource(R.string.km_value, formatRideKmWhole(ride.distanceMetres.toDouble())),
                ),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.muted,
                maxLines = 1,
            )
        }
        if (position != null) {
            Text(
                stringResource(R.string.rides_map_hit_position, position.first, position.second),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.muted,
                maxLines = 1,
            )
        }
        Icon(
            RevlogIcons.ChevronRight,
            contentDescription = null,
            tint = RevlogTheme.colors.muted,
            modifier = Modifier.size(20.dp),
        )
    }
}
