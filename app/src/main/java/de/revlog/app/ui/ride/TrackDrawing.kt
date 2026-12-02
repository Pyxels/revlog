package de.revlog.app.ui.ride

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.format.formatWhole
import de.revlog.app.ride.Track
import de.revlog.app.ride.TrackStretch
import de.revlog.app.ride.projectTrack
import de.revlog.app.ride.scaleBar
import de.revlog.app.ride.stretchOf
import de.revlog.app.ride.trackHit
import de.revlog.app.ui.components.ScrubPosition
import de.revlog.app.ui.components.drawScrubPoint
import de.revlog.app.ui.components.scrubStyle
import de.revlog.app.ui.components.scrubbable
import de.revlog.app.ui.theme.RevlogTheme
import kotlin.math.roundToLong

/** Space around the track inside the drawing, for the markers and their labels. */
private val TrackPadding = 28.dp

/** Distance between the grid lines of the ride detail drawing. */
private val GridStep = 44.dp

/** How far from the finger a stretch of the track still counts as under it while scrubbing. */
private val ScrubTolerance = 24.dp

/** Points this close to the nearest one under the finger count as equally near; the one along the ride wins. */
private val ScrubTie = 3.dp

/** Alpha of the track where it ran on roads ridden before, while its [TrackDrawing] knows the new stretches. */
private const val KNOWN_ROAD_ALPHA = 0.4f

/**
 * The track on a blank canvas, north up, aspect-correct (see [projectTrack]). The live version marks the start
 * with a ring and the current position with a ring and dot; the detail version adds a grid, a north arrow, a scale
 * bar and labelled start and end markers. [description] is what a screen reader says. With a [scrub] the drawing
 * is scrubbable (see [scrubbable] and [trackHit]: the finger snaps to a point, staying on the stretch it is on) and
 * marks the scrubbed point; indices count the points of the non-empty segments in order. The projection is
 * computed once per size and track, not per frame. With [newStretches] (along the non-empty segments, see
 * [TrackStretch]) the track is dimmed on known roads and drawn in full on the new ones.
 */
@Composable
fun TrackDrawing(
    track: Track,
    live: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    scrub: ScrubPosition? = null,
    newStretches: List<TrackStretch>? = null,
) {
    val colors = RevlogTheme.colors
    val labelStyle = RevlogTheme.typography.label
    val measurer = rememberTextMeasurer()
    val startLabel = stringResource(R.string.ride_track_start).uppercase()
    val endLabel = stringResource(R.string.ride_track_end).uppercase()
    val north = stringResource(R.string.ride_track_north)
    val kmUnit = stringResource(R.string.unit_km).uppercase()
    val mUnit = stringResource(R.string.unit_m).uppercase()
    val scrubStyle = scrubStyle()
    val segments = remember(track) { track.filter { it.isNotEmpty() } }
    val drawn = remember { DrawnTrack() }
    Box(
        modifier.clearAndSetSemantics {
            contentDescription = description
            role = Role.Image
        },
    ) {
        // The static drawing in its own layer, so a scrub frame does not redraw it
        Spacer(
            Modifier.matchParentSize().graphicsLayer().drawWithCache {
                val padding = TrackPadding.toPx()
                val projected = projectTrack(segments, size.width, size.height, padding)
                drawn.xy = projected?.segments?.flatten() ?: FloatArray(0)
                drawn.tolerance = ScrubTolerance.toPx()
                drawn.tie = ScrubTie.toPx()
                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val paths = projected?.segments?.map { xy -> if (xy.size >= 4) linePath(xy) else null }
                val newPaths =
                    newStretches?.mapNotNull { stretch ->
                        projected
                            ?.segments
                            ?.getOrNull(
                                stretch.segment,
                            )?.let { linePath(stretchOf(it, stretch.from, stretch.to)) }
                    }
                // Dimmed where the road was known, once the new stretches are known
                val lineAlpha = if (newPaths != null) KNOWN_ROAD_ALPHA else 1f
                onDrawBehind {
                    if (!live) drawGrid(GridStep.toPx(), colors.line)
                    if (projected == null || paths == null) return@onDrawBehind
                    projected.segments.forEachIndexed { i, xy ->
                        val path = paths[i]
                        if (path != null) {
                            drawPath(path, colors.accent, alpha = lineAlpha, style = stroke)
                        } else {
                            drawCircle(
                                colors.accent,
                                radius = 1.5.dp.toPx(),
                                center = Offset(xy[0], xy[1]),
                                alpha = lineAlpha,
                            )
                        }
                    }
                    newPaths?.forEach { drawPath(it, colors.accent, style = stroke) }
                    val first = projected.segments.first()
                    val last = projected.segments.last()
                    val start = Offset(first[0], first[1])
                    val end = Offset(last[last.size - 2], last[last.size - 1])
                    if (live) {
                        drawCircle(colors.panel, radius = 5.dp.toPx(), center = start)
                        drawCircle(colors.muted, radius = 5.dp.toPx(), center = start, style = Stroke(2.dp.toPx()))
                        drawCircle(colors.accent, radius = 12.dp.toPx(), center = end, style = Stroke(2.dp.toPx()))
                        drawCircle(colors.accent, radius = 6.dp.toPx(), center = end)
                    } else {
                        drawNorthArrow(north, measurer, labelStyle.copy(color = colors.muted), colors.muted)
                        drawScaleBar(
                            projected.metresPerUnit,
                            measurer,
                            labelStyle.copy(color = colors.muted),
                            colors.muted,
                            kmUnit,
                            mUnit,
                        )
                        drawCircle(colors.ground, radius = 6.dp.toPx(), center = start)
                        drawCircle(colors.accent, radius = 6.dp.toPx(), center = start, style = Stroke(2.5.dp.toPx()))
                        val half = 5.dp.toPx()
                        drawRect(colors.accent, topLeft = end - Offset(half, half), size = Size(2 * half, 2 * half))
                        drawRect(
                            colors.ground,
                            topLeft = end - Offset(half, half),
                            size = Size(2 * half, 2 * half),
                            style = Stroke(1.5.dp.toPx()),
                        )
                        val text = labelStyle.copy(color = colors.text)
                        drawMarkerLabel(measurer.measure(startLabel, text), start, above = false)
                        drawMarkerLabel(measurer.measure(endLabel, text), end, above = true)
                    }
                }
            },
        )
        // The scrub overlay, the only part that reads the scrub position: the scrubbed point's marker
        if (scrub != null) {
            Spacer(
                Modifier
                    .matchParentSize()
                    .scrubbable(scrub) { at ->
                        trackHit(drawn.xy, at.x, at.y, drawn.tolerance, scrub.index, drawn.tie).takeIf { it >= 0 }
                    }.drawBehind {
                        val xy = drawn.xy
                        val i = scrub.index?.takeIf { 2 * it + 1 < xy.size } ?: return@drawBehind
                        drawScrubPoint(scrubStyle, Offset(xy[2 * i], xy[2 * i + 1]), colors.ground, 7.dp.toPx())
                    },
            )
        }
    }
}

/** A path through the x and y pairs [xy]. */
private fun linePath(xy: FloatArray): Path =
    Path().apply {
        if (xy.size < 2) return@apply
        moveTo(xy[0], xy[1])
        for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
    }

/** All segments' x and y pairs in one array. */
private fun List<FloatArray>.flatten(): FloatArray {
    val all = FloatArray(sumOf { it.size })
    var at = 0
    forEach {
        it.copyInto(all, at)
        at += it.size
    }
    return all
}

/**
 * The track as last projected and the scrub tolerance and tie distance in pixels; plain fields, read by the scrub
 * gesture and overlay.
 */
private class DrawnTrack {
    var xy = FloatArray(0)
    var tolerance = 0f
    var tie = 0f
}

private fun DrawScope.drawGrid(
    step: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    val width = 1.dp.toPx()
    var x = step
    while (x < size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), width)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), width)
        y += step
    }
}

/** An arrow pointing up with an "N" below it, top left. */
internal fun DrawScope.drawNorthArrow(
    label: String,
    measurer: TextMeasurer,
    style: TextStyle,
    color: androidx.compose.ui.graphics.Color,
) {
    val x = 20.dp.toPx()
    val top = 14.dp.toPx()
    val bottom = 34.dp.toPx()
    val wing = 5.dp.toPx()
    val stroke = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(color, Offset(x, bottom), Offset(x, top), stroke.width, StrokeCap.Round)
    val head =
        Path().apply {
            moveTo(x - wing, top + 6.dp.toPx())
            lineTo(x, top)
            lineTo(x + wing, top + 6.dp.toPx())
        }
    drawPath(head, color, style = stroke)
    val text = measurer.measure(label, style)
    drawText(text, topLeft = Offset(x - text.size.width / 2f, bottom + 2.dp.toPx()))
}

/** A round-length scale bar bottom right for [metresPerUnit], its length written to its left ("10 KM", "500 M"). */
internal fun DrawScope.drawScaleBar(
    metresPerUnit: Double,
    measurer: TextMeasurer,
    style: TextStyle,
    color: androidx.compose.ui.graphics.Color,
    kmUnit: String,
    mUnit: String,
) {
    val bar = scaleBar(metresPerUnit, size.width / 5) ?: return
    val right = size.width - 20.dp.toPx()
    val baseline = size.height - 12.dp.toPx()
    val tick = 6.dp.toPx()
    val left = right - bar.length
    val stroke = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path =
        Path().apply {
            moveTo(left, baseline - tick)
            lineTo(left, baseline)
            lineTo(right, baseline)
            lineTo(right, baseline - tick)
        }
    drawPath(path, color, style = stroke)
    val label =
        if (bar.metres >= 1000) {
            "${formatWhole((bar.metres / 1000).roundToLong())} $kmUnit"
        } else {
            "${formatWhole(bar.metres.roundToLong())} $mUnit"
        }
    val text = measurer.measure(label, style)
    drawText(text, topLeft = Offset(left - 8.dp.toPx() - text.size.width, baseline - text.size.height + 2.dp.toPx()))
}

/** A marker's label beside it: left of it where it fits, else right; [above] or below it otherwise. */
private fun DrawScope.drawMarkerLabel(
    text: TextLayoutResult,
    at: Offset,
    above: Boolean,
) {
    val gap = 10.dp.toPx()
    val width = text.size.width.toFloat()
    val height = text.size.height.toFloat()
    val x =
        when {
            at.x - gap - width >= 0 -> at.x - gap - width
            else -> (at.x + gap).coerceAtMost(size.width - width)
        }
    val y =
        when {
            above && at.y - gap - height >= 0 -> at.y - gap - height
            !above && at.y + gap + height <= size.height -> at.y + gap
            else -> at.y - height / 2
        }.coerceIn(0f, (size.height - height).coerceAtLeast(0f))
    drawText(text, topLeft = Offset(x, y))
}
