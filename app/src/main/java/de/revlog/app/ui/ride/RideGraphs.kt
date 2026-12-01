package de.revlog.app.ui.ride

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.chart.nearestIndex
import de.revlog.app.format.formatRideKm
import de.revlog.app.format.formatSpeed
import de.revlog.app.format.formatWhole
import de.revlog.app.ride.GraphSeries
import de.revlog.app.ride.RideProfile
import de.revlog.app.ui.components.DrawnPoints
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.ScrubPosition
import de.revlog.app.ui.components.drawScrub
import de.revlog.app.ui.components.scrubStyle
import de.revlog.app.ui.components.scrubbable
import de.revlog.app.ui.theme.RevlogTheme
import kotlin.math.roundToLong

/**
 * Elevation and speed of a ride against distance, each in its own panel and only when the ride has the data, their
 * distance axes aligned. Both share [scrub] with the track drawing: scrubbing any of them marks the same point
 * everywhere.
 */
@Composable
fun RideGraphs(
    profile: RideProfile,
    scrub: ScrubPosition,
) {
    val km = formatRideKm(profile.totalMetres)
    val elevationText = { metres: Double -> formatWhole(metres.roundToLong()) }
    val speedText = { mps: Double -> formatSpeed(mps, 0) }
    // Both graphs leave room for the widest value label, so their distance axes line up
    val gutter =
        listOfNotNull(
            profile.elevation?.range?.let { listOf(elevationText(it.low), elevationText(it.high)) },
            profile.speed?.range?.let { listOf(speedText(it.low), speedText(it.high)) },
        ).flatten()
    profile.elevation?.let { series ->
        val unit = stringResource(R.string.unit_m)
        val format = elevationText
        RideGraph(
            title = stringResource(R.string.ride_graph_elevation),
            unit = unit,
            description =
                stringResource(
                    R.string.ride_graph_elevation_description,
                    km,
                    format(series.lowest),
                    format(series.highest),
                ),
            profile = profile,
            series = series,
            format = format,
            valueText = R.string.m_value,
            gutter = gutter,
            scrub = scrub,
        )
    }
    profile.speed?.let { series ->
        val format = speedText
        RideGraph(
            title = stringResource(R.string.ride_graph_speed),
            unit = stringResource(R.string.unit_kmh),
            description = stringResource(R.string.ride_graph_speed_description, km, format(series.highest)),
            profile = profile,
            series = series,
            format = format,
            valueText = R.string.kmh_value,
            gutter = gutter,
            scrub = scrub,
        )
    }
}

/**
 * One graph: the value range's ends written at the left in a gutter as wide as the widest label of [gutter], the
 * distance's ends at the bottom, the line in the accent colour with a gap at every pause and where the value is
 * unknown. Screen coordinates and the line are computed once per size; a scrub only redraws the guide, the marked
 * point and the tooltip (distance and value).
 */
@Composable
private fun RideGraph(
    title: String,
    unit: String,
    description: String,
    profile: RideProfile,
    series: GraphSeries,
    format: (Double) -> String,
    valueText: Int,
    gutter: List<String>,
    scrub: ScrubPosition,
) {
    val colors = RevlogTheme.colors
    val typography = RevlogTheme.typography
    val measurer = rememberTextMeasurer()
    val resources = LocalResources.current
    val scrubStyle = scrubStyle()
    val axisStyle = typography.numberSmall.copy(color = colors.muted)
    val none = stringResource(R.string.figure_none)
    val zero = stringResource(R.string.km_value, formatRideKm(0.0))
    val total = stringResource(R.string.km_value, formatRideKm(profile.totalMetres))
    val drawn = remember { DrawnPoints() }
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = title.uppercase(),
                    style = typography.section,
                    color = colors.muted,
                    modifier = Modifier.semantics { heading() },
                )
                Text(unit.uppercase(), style = typography.section, color = colors.muted)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clearAndSetSemantics {
                        contentDescription = description
                        role = Role.Image
                    },
            ) {
                // The static graph in its own layer, so a scrub frame does not redraw it
                Spacer(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer()
                        .drawWithCache {
                            val high = measurer.measure(format(series.range.high), axisStyle)
                            val low = measurer.measure(format(series.range.low), axisStyle)
                            val start = measurer.measure(zero, axisStyle)
                            val end = measurer.measure(total, axisStyle)
                            val left = gutter.maxOf { measurer.measure(it, axisStyle).size.width } + 8.dp.toPx()
                            val right = size.width - 1.dp.toPx()
                            val top = high.size.height / 2f
                            val bottom = size.height - start.size.height - 6.dp.toPx()
                            val values = series.values
                            val xs =
                                DoubleArray(profile.size) {
                                    left + (right - left) * profile.distance[it] / profile.totalMetres
                                }
                            val ys =
                                FloatArray(profile.size) {
                                    (bottom - (bottom - top) * series.range.fraction(values[it])).toFloat()
                                }
                            drawn.xs = xs
                            drawn.ys = ys
                            drawn.top = top
                            drawn.bottom = bottom
                            // The line, broken at pauses and unknown values; a lone known value becomes a dot
                            val path = Path()
                            val dots = mutableListOf<Offset>()
                            for (i in values.indices) {
                                if (!values[i].isFinite()) continue
                                val joined = profile.connects(i) && values[i - 1].isFinite()
                                val alone =
                                    !joined &&
                                        (i + 1 >= values.size || !profile.connects(i + 1) || !values[i + 1].isFinite())
                                when {
                                    joined -> path.lineTo(xs[i].toFloat(), ys[i])
                                    alone -> dots += Offset(xs[i].toFloat(), ys[i])
                                    else -> path.moveTo(xs[i].toFloat(), ys[i])
                                }
                            }
                            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            val hairline = 1.dp.toPx()
                            onDrawBehind {
                                drawLine(colors.line, Offset(left, top), Offset(right, top), hairline)
                                drawLine(colors.line, Offset(left, bottom), Offset(right, bottom), hairline)
                                drawText(high, topLeft = Offset(left - 8.dp.toPx() - high.size.width, 0f))
                                drawText(
                                    low,
                                    topLeft =
                                        Offset(
                                            left - 8.dp.toPx() - low.size.width,
                                            bottom - low.size.height / 2f,
                                        ),
                                )
                                drawText(start, topLeft = Offset(left, size.height - start.size.height))
                                drawText(
                                    end,
                                    topLeft = Offset(size.width - end.size.width, size.height - end.size.height),
                                )
                                drawPath(path, colors.accent, style = stroke)
                                dots.forEach { drawCircle(colors.accent, radius = 1.5.dp.toPx(), center = it) }
                            }
                        },
                )
                // The scrub overlay: guide, marked point and tooltip (distance and value); the only part that reads
                // the scrub position
                Spacer(
                    Modifier
                        .matchParentSize()
                        .scrubbable(scrub) { at -> nearestIndex(drawn.xs, at.x.toDouble()).takeIf { it >= 0 } }
                        .drawBehind {
                            val i = scrub.index?.takeIf { it in series.values.indices } ?: return@drawBehind
                            val value = series.values[i]
                            val tooltip =
                                scrubStyle.tooltip(
                                    resources.getString(R.string.km_value, formatRideKm(profile.distance[i])),
                                    listOf(
                                        if (value.isFinite()) resources.getString(valueText, format(value)) else none,
                                    ),
                                )
                            drawScrub(scrubStyle, measurer, drawn, i, colors.panel, tooltip)
                        },
                )
            }
        }
    }
}
