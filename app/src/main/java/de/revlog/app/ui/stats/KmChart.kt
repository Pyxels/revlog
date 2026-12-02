package de.revlog.app.ui.stats

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import de.revlog.app.R
import de.revlog.app.chart.nearestIndex
import de.revlog.app.chart.valueRange
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatKm
import de.revlog.app.format.formatMonthShort
import de.revlog.app.stats.KmLine
import de.revlog.app.stats.alignToYear
import de.revlog.app.ui.components.DrawnPoints
import de.revlog.app.ui.components.ScrubPosition
import de.revlog.app.ui.components.drawScrub
import de.revlog.app.ui.components.scrubStyle
import de.revlog.app.ui.components.scrubbable
import de.revlog.app.ui.theme.RevlogTheme
import java.time.LocalDate
import kotlin.math.roundToInt

/** The narrowest km range the chart shows, so a few km do not fill its height. */
private const val MIN_KM_SPAN = 100.0

/**
 * Km over time: [line] in the accent colour with a dot per reading. With a [year] it is that year from 1 January
 * (the axis runs to 31 December) and [lastYear] is drawn muted behind it at the same days; each line is labelled at
 * its end with its year and km. Without a [year] it is the odometer over the line's whole span, labelled with its
 * newest value. A line starts where the vehicle does, so it may begin right of the axis start. When the axis reaches
 * before [start] (the purchase or tracking start), a thin vertical line labelled [startLabel] marks it. Scrubbing
 * marks a day with a tooltip: date, then the km of each line on that day.
 */
@Composable
internal fun KmChart(
    line: KmLine,
    lastYear: KmLine?,
    year: Int?,
    start: LocalDate,
    startLabel: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val colors = RevlogTheme.colors
    val typography = RevlogTheme.typography
    val measurer = rememberTextMeasurer()
    val resources = LocalResources.current
    val scrubStyle = scrubStyle()
    val axisStyle = typography.label.copy(color = colors.muted)
    val captionStyle = axisStyle.toSpanStyle()
    val valueStyle = typography.numberSmall.toSpanStyle().copy(color = colors.text)
    val mutedValueStyle = valueStyle.copy(color = colors.muted)
    val previous = lastYear.takeIf { year != null }
    // The days the x axis spans: a whole year, or the line's own span
    val axisStart = if (year != null) LocalDate.of(year, 1, 1) else line.start
    val axisDays = if (year != null) axisStart.lengthOfYear() else line.values.size
    // Last year by date on this year's days, so its 31 December lands on this year's
    val previousLine = remember(previous, year) { previous?.let { alignToYear(it, year!!) } }
    val lineOffset = (line.start.toEpochDay() - axisStart.toEpochDay()).toInt()
    val previousOffset = previousLine?.let { (it.start.toEpochDay() - axisStart.toEpochDay()).toInt() } ?: 0
    // The days a scrub can mark: as far as either line goes
    val scrubDays =
        minOf(
            axisDays,
            maxOf(lineOffset + line.values.size, previousLine?.let { previousOffset + it.values.size } ?: 0),
        )
    // The first day either line has a value
    val firstScrubDay = minOf(lineOffset, previousLine?.let { previousOffset } ?: lineOffset)
    // The start marked only where the axis reaches before it
    val startDay = (start.toEpochDay() - axisStart.toEpochDay()).toInt().takeIf { it in 1 until axisDays }
    val startText = startDay?.let { AnnotatedString(startLabel, captionStyle) }
    val lineLabel = endLabel(year?.toString(), kmText(line.values.last()), captionStyle, valueStyle)
    val previousLabel =
        previousLine?.values?.last()?.let {
            endLabel((year!! - 1).toString(), kmText(it), captionStyle, mutedValueStyle)
        }
    val axisLeft: String
    val axisRight: String
    if (year != null || line.start.year == line.end.year) {
        axisLeft = formatMonthShort(axisStart).uppercase()
        axisRight = formatMonthShort(axisStart.plusDays(axisDays - 1L)).uppercase()
    } else {
        axisLeft = line.start.year.toString()
        axisRight = line.end.year.toString()
    }
    val range =
        remember(line, previousLine) {
            if (year != null) {
                valueRange(line.values + (previousLine?.values ?: DoubleArray(0)), MIN_KM_SPAN, fromZero = true)
            } else {
                valueRange(line.values, MIN_KM_SPAN)
            }
        } ?: return
    val scrub = remember(line, previous) { ScrubPosition() }
    // Where the last frame drew the days, for the scrub to snap to
    val drawn = remember { DrawnPoints() }
    Box(
        modifier
            .fillMaxWidth()
            .height(148.dp)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            },
    ) {
        // The static chart in its own layer, so a scrub frame does not redraw it
        Spacer(
            Modifier.matchParentSize().graphicsLayer().drawWithCache {
                val dot = (if (year != null) 3.5.dp else 2.5.dp).toPx()
                val plotLeft = dot + 2.dp.toPx()
                val plotRight = size.width - dot - 2.dp.toPx()
                val plotTop = 24.dp.toPx()
                // Room below for a label under a line's end and the axis row
                val plotBottom = size.height - 42.dp.toPx()
                val axisTop = size.height - 16.dp.toPx()

                fun x(day: Int): Float =
                    if (axisDays > 1) plotLeft + (plotRight - plotLeft) * day / (axisDays - 1) else size.width / 2

                fun y(km: Double): Float = plotBottom - (plotBottom - plotTop) * range.fraction(km).toFloat()

                fun path(
                    values: DoubleArray,
                    offset: Int,
                ): Path =
                    Path().apply {
                        val days = minOf(values.size, axisDays - offset)
                        moveTo(x(offset), y(values[0]))
                        for (i in 1 until days) lineTo(x(offset + i), y(values[i]))
                    }

                fun dayOf(date: LocalDate): Int = (date.toEpochDay() - axisStart.toEpochDay()).toInt()

                drawn.xs = DoubleArray(scrubDays) { x(it).toDouble() }
                drawn.ys =
                    FloatArray(scrubDays) { day -> line.values.getOrNull(day - lineOffset)?.let { y(it) } ?: Float.NaN }
                drawn.top = 0f
                drawn.bottom = axisTop
                val linePath = path(line.values, lineOffset)
                val previousPath = previousLine?.let { path(it.values, previousOffset) }
                val dots = line.dots.map { Offset(x(dayOf(it.date)), y(it.km)) }
                val lineEnd = Offset(x(lineOffset + line.values.lastIndex), y(line.values.last()))
                val previousEnd =
                    previousLine?.let { Offset(x(previousOffset + it.values.lastIndex), y(it.values.last())) }
                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val thin = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val lineLayout = measurer.measure(lineLabel)
                val previousLayout = previousLabel?.let { measurer.measure(it) }
                val gap = dot + 4.dp.toPx()
                val pad = 2.dp.toPx()

                // Whether a line, its values from day [offset] on, passes through [rect]
                fun crosses(
                    rect: Rect,
                    values: DoubleArray?,
                    offset: Int,
                ): Boolean {
                    if (values == null) return false
                    val days = minOf(values.size, axisDays - offset)
                    for (i in 0 until days) {
                        val x0 = x(offset + i)
                        val x1 = if (i + 1 < days) x(offset + i + 1) else x0
                        if (x1 < rect.left || x0 > rect.right) continue
                        val y0 = y(values[i])
                        val y1 = if (i + 1 < days) y(values[i + 1]) else y0
                        if (maxOf(y0, y1) >= rect.top && minOf(y0, y1) <= rect.bottom) return true
                    }
                    return false
                }

                // The start marker and its label at the top, left of the marker (no line of this year runs there)
                // unless that runs off the chart
                val startX = startDay?.let { x(it) }
                val startLayout = startText?.let { measurer.measure(it) }
                val startSpot =
                    if (startX != null && startLayout != null) {
                        val w = startLayout.size.width
                        Offset(if (startX - gap - w >= 0f) startX - gap / 2 - w else startX + gap / 2, 0f)
                    } else {
                        null
                    }
                val startRect = startSpot?.let { Rect(it, startLayout!!.size.toSize()) }

                // Where a line's end label goes: the first spot around [at] clear of both lines and [taken], else the
                // first clear of [taken] alone, as text over a line still reads but text over text does not
                fun place(
                    layout: TextLayoutResult,
                    at: Offset,
                    taken: List<Rect>,
                ): Offset {
                    val w = layout.size.width.toFloat()
                    val h = layout.size.height.toFloat()
                    val candidates =
                        listOf(
                            Offset(at.x - w, at.y - gap - h),
                            Offset(at.x - w / 2, at.y - gap - h),
                            Offset(at.x + gap / 2, at.y - gap - h),
                            Offset(at.x + gap, at.y - h / 2),
                            Offset(at.x + gap / 2, at.y + gap),
                            Offset(at.x - w / 2, at.y + gap),
                            Offset(at.x - w, at.y + gap),
                        ).map {
                            Offset(it.x.within(0f, size.width - w), it.y.within(0f, axisTop - h))
                        }
                    val clearOfLabels =
                        candidates.filter { spot -> taken.none { it.overlaps(Rect(spot, Size(w, h)).inflate(pad)) } }
                    return clearOfLabels.firstOrNull { spot ->
                        val rect = Rect(spot, Size(w, h)).inflate(pad)
                        !crosses(rect, line.values, lineOffset) && !crosses(rect, previousLine?.values, previousOffset)
                    } ?: clearOfLabels.firstOrNull() ?: candidates.first()
                }

                val lineSpot = place(lineLayout, lineEnd, listOfNotNull(startRect))
                val previousSpot =
                    if (previousLayout != null && previousEnd != null) {
                        place(
                            previousLayout,
                            previousEnd,
                            listOfNotNull(startRect, Rect(lineSpot, lineLayout.size.toSize())),
                        )
                    } else {
                        null
                    }
                onDrawBehind {
                    drawLine(colors.line, Offset(0f, plotBottom), Offset(size.width, plotBottom), 1.dp.toPx())
                    if (startX != null && startLayout != null && startSpot != null) {
                        drawLine(colors.line, Offset(startX, 0f), Offset(startX, plotBottom), 1.dp.toPx())
                        drawText(startLayout, topLeft = startSpot)
                    }
                    if (previousPath != null) drawPath(previousPath, colors.muted, style = thin)
                    if (line.values.size > 1) drawPath(linePath, colors.accent, style = stroke)
                    dots.forEach {
                        drawCircle(colors.panel, radius = dot + 1.dp.toPx(), center = it)
                        drawCircle(colors.accent, radius = dot - 1.dp.toPx(), center = it)
                    }
                    drawText(lineLayout, topLeft = lineSpot)
                    if (previousLayout != null && previousSpot != null) drawText(previousLayout, topLeft = previousSpot)
                    // The axis ends
                    val leftLayout = measurer.measure(axisLeft, axisStyle)
                    drawText(leftLayout, topLeft = Offset(0f, axisTop))
                    if (axisRight != axisLeft) {
                        val rightLayout = measurer.measure(axisRight, axisStyle)
                        drawText(rightLayout, topLeft = Offset(size.width - rightLayout.size.width, axisTop))
                    }
                }
            },
        )
        // The scrub overlay, the only part that reads the scrub position: guide, marked day and tooltip
        Spacer(
            Modifier
                .matchParentSize()
                .scrubbable(scrub) { at ->
                    // Before the lines start there is nothing to mark: snap to their first day
                    nearestIndex(drawn.xs, at.x.toDouble()).takeIf { it >= 0 }?.coerceAtLeast(firstScrubDay)
                }.drawBehind {
                    val i = scrub.index?.takeIf { it in 0 until scrubDays } ?: return@drawBehind
                    val date = axisStart.plusDays(i.toLong())
                    val values =
                        if (year != null) {
                            listOfNotNull(
                                line.valueAt(date)?.let {
                                    resources.getString(R.string.stats_km_year_value, year, formatKm(it.roundToInt()))
                                },
                                previousLine?.valueAt(date)?.let {
                                    resources.getString(
                                        R.string.stats_km_year_value,
                                        year - 1,
                                        formatKm(it.roundToInt()),
                                    )
                                },
                            )
                        } else {
                            listOfNotNull(
                                line.valueAt(date)?.let {
                                    resources.getString(R.string.km_value, formatKm(it.roundToInt()))
                                },
                            )
                        }
                    drawScrub(
                        scrubStyle,
                        measurer,
                        drawn,
                        i,
                        colors.panel,
                        scrubStyle.tooltip(formatDate(date), values),
                    )
                },
        )
    }
}

@Composable
private fun kmText(km: Double): String = stringResource(R.string.km_value, formatKm(km.roundToInt()))

/** A line's end label: its [caption] (the year, if any) small and muted, then its [km] text. */
private fun endLabel(
    caption: String?,
    km: String,
    captionStyle: SpanStyle,
    valueStyle: SpanStyle,
): AnnotatedString =
    buildAnnotatedString {
        if (caption != null) {
            withStyle(captionStyle) { append(caption) }
            append(" ")
        }
        withStyle(valueStyle) { append(km) }
    }
