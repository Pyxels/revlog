package de.revlog.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.chart.nearestIndex
import de.revlog.app.costs.CategoryCost
import de.revlog.app.costs.CostCategory
import de.revlog.app.costs.CostSummary
import de.revlog.app.data.VehicleType
import de.revlog.app.format.formatCents
import de.revlog.app.format.formatConsumption
import de.revlog.app.format.formatCostPerKm
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatDayMonth
import de.revlog.app.format.formatKm
import de.revlog.app.format.formatMonthShort
import de.revlog.app.format.formatPricePerLitre
import de.revlog.app.fuel.Segment
import de.revlog.app.stats.KmHistory
import de.revlog.app.stats.compareYears
import de.revlog.app.stats.consumptionChart
import de.revlog.app.ui.components.DrawnPoints
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PeriodSwitcher
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.components.ScrubPosition
import de.revlog.app.ui.components.drawScrub
import de.revlog.app.ui.components.scrubStyle
import de.revlog.app.ui.components.scrubbable
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The Stats tab: one year at a time with its totals, consumption per fill-up, costs by category and km over the
 * year, then the total cost of ownership over all years. After the newest year comes all time: the odometer over
 * time and the total cost of ownership.
 */
@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    modifier: Modifier = Modifier,
) {
    val loaded by viewModel.figures.collectAsStateWithLifecycle()
    val selected by viewModel.year.collectAsStateWithLifecycle()
    val allTime by viewModel.allTime.collectAsStateWithLifecycle()
    val kmHistory by viewModel.kmHistory.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    val figures = loaded ?: return
    val years = figures.years(today)
    val year = (selected ?: today.year).coerceIn(years)
    if (allTime) {
        Column(modifier.fillMaxSize().padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
            PeriodControl(null, years, viewModel::selectYear, viewModel::selectAllTime)
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                kmHistory?.let { KmSection(it, null) }
                OwnershipPanel(figures)
            }
        }
        return
    }
    val summary = figures.costs.year(year)
    val segments = figures.segmentsOf(year)
    val average = figures.averageConsumptionOf(year)
    val yearEmpty = summary.totalCents == 0L && summary.distanceKm == 0 && segments.isEmpty()
    val overall = figures.costs.overall
    val hasOwnership = overall.totalCents != 0L || figures.vehicle.purchasePriceCents != null
    Column(modifier.fillMaxSize().padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
        PeriodControl(year, years, viewModel::selectYear, viewModel::selectAllTime)
        if (yearEmpty && !hasOwnership) {
            Placeholder(
                title = stringResource(R.string.stats_empty_title, year),
                body = stringResource(R.string.stats_empty_body),
                modifier = Modifier.weight(1f),
            )
            return@Column
        }
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (yearEmpty) {
                Placeholder(
                    title = stringResource(R.string.stats_empty_title, year),
                    body = stringResource(R.string.stats_empty_body),
                    modifier = Modifier.height(160.dp),
                )
            } else {
                YearPanels(figures, year, summary, segments, average)
            }
            // An empty year already says so; its km section shows only when it has a line
            val history = kmHistory
            val hasLine = remember(history, year) { history?.year(year) != null }
            if (history != null && (!yearEmpty || hasLine)) KmSection(history, year)
            OwnershipPanel(figures)
        }
    }
}

/** The totals, the consumption chart and the costs by category of [year]. */
@Composable
private fun YearPanels(
    figures: VehicleFigures,
    year: Int,
    summary: CostSummary,
    segments: List<Segment>,
    average: Double?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TotalsPanel(
            summary = summary,
            average = average,
            last = figures.lastConsumptionOf(year),
            pricePerLitreCents = figures.pricePerLitreOf(year),
            type = figures.vehicle.type,
        )
        Section(
            title = stringResource(R.string.stats_consumption_title),
            trailing = stringResource(R.string.unit_consumption),
        ) {
            if (segments.isEmpty()) {
                SectionNote(stringResource(R.string.stats_consumption_none))
            } else {
                ConsumptionChart(segments, average, year)
            }
            TrackingStartNote(figures, year)
        }
        Section(
            title = stringResource(R.string.stats_categories_title),
            trailing = stringResource(R.string.stats_categories_share),
        ) {
            if (summary.categories.isEmpty()) {
                SectionNote(stringResource(R.string.stats_categories_none))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.categories.forEach { CategoryRow(it) }
                }
            }
        }
    }
}

/**
 * Total cost of ownership over all years: purchase price, all costs and, for a sold (archived) vehicle, the sale
 * price, then the total, the cost per km and the distance since the start. Without a purchase price the total is all
 * costs and a note says how to add it. Shown on the Stats tab and on an archived vehicle's history.
 */
@Composable
fun OwnershipPanel(
    figures: VehicleFigures,
    modifier: Modifier = Modifier,
) {
    val overview = figures.costs
    val vehicle = figures.vehicle
    val ownership = vehicle.ownership()
    val purchase = ownership.purchasePriceCents
    val sale = ownership.salePriceCents?.takeIf { purchase != null }
    Section(
        title = stringResource(R.string.stats_ownership_title),
        trailing = stringResource(R.string.stats_ownership_period),
        modifier = modifier,
    ) {
        Column {
            if (purchase != null) {
                OwnershipRow(stringResource(R.string.stats_ownership_purchase), money(purchase))
            }
            OwnershipRow(stringResource(R.string.stats_ownership_costs), money(overview.overall.totalCents))
            if (sale != null) {
                OwnershipRow(
                    stringResource(R.string.stats_ownership_sale),
                    stringResource(R.string.money_eur_negative, formatCents(sale)),
                )
            }
            OwnershipRow(
                stringResource(R.string.stats_ownership_total),
                money(overview.totalCostOfOwnershipCents),
                strong = true,
            )
            OwnershipRow(
                stringResource(R.string.stats_ownership_cost_per_km),
                overview.overall.costPerKmCents?.let { money(formatCostPerKm(it)) },
            )
            if (figures.dataBeforeStart) {
                OwnershipRow(
                    stringResource(R.string.stats_ownership_tracking),
                    stringResource(
                        R.string.stats_ownership_tracking_value,
                        formatDate(vehicle.trackingStartDate),
                        formatKm(vehicle.trackingStartKm),
                    ),
                )
            }
            OwnershipRow(
                distanceLabel(vehicle.type),
                overview.overall.distanceKm
                    .takeIf { it >= 0 }
                    ?.let { stringResource(R.string.km_value, formatKm(it)) },
                last = true,
            )
        }
        if (purchase == null) {
            SectionNote(
                stringResource(
                    if (vehicle.archivedAt == null) {
                        R.string.stats_ownership_note
                    } else {
                        R.string.stats_ownership_note_archived
                    },
                ),
            )
        }
    }
}

@Composable
private fun money(cents: Long): String = money(formatCents(cents))

@Composable
private fun money(amount: String): String = stringResource(R.string.money_eur, amount)

@Composable
private fun distanceLabel(type: VehicleType): String =
    stringResource(
        if (type == VehicleType.Motorcycle) R.string.stats_distance_ridden else R.string.stats_distance_driven,
    )

/** A label and its value in one line; [strong] for the total. A missing value shows a dash. */
@Composable
private fun OwnershipRow(
    label: String,
    value: String?,
    strong: Boolean = false,
    last: Boolean = false,
) {
    val line = RevlogTheme.colors.line
    val hairline = RevlogTheme.shapes.hairline
    val description =
        "$label: ${value ?: stringResource(R.string.figure_none_description)}"
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .then(
                    if (last) {
                        Modifier
                    } else {
                        Modifier.drawBehind {
                            drawRect(line, Offset(0f, size.height - hairline.toPx()), Size(size.width, hairline.toPx()))
                        }
                    },
                ).clearAndSetSemantics { contentDescription = description }
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = RevlogTheme.typography.body,
            color = if (strong) RevlogTheme.colors.text else RevlogTheme.colors.muted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value ?: stringResource(R.string.figure_none),
            style = if (strong) RevlogTheme.typography.numberMedium else RevlogTheme.typography.numberSmall,
            color = if (value != null) RevlogTheme.colors.text else RevlogTheme.colors.muted,
        )
    }
}

/**
 * The shown [year] (null for all time) between previous and next; all time follows the newest year. A button without
 * a period to go to is dimmed and disabled.
 */
@Composable
private fun PeriodControl(
    year: Int?,
    years: IntRange,
    onSelect: (Int) -> Unit,
    onAllTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val none = stringResource(R.string.stats_no_year)
    if (year == null) {
        PeriodSwitcher(
            text = stringResource(R.string.stats_all_time).uppercase(),
            textStyle = RevlogTheme.typography.buttonLarge,
            previousDescription = stringResource(R.string.stats_previous_year, years.last.toString()),
            nextDescription = stringResource(R.string.stats_next_year, none),
            onPrevious = { onSelect(years.last) },
            onNext = null,
            modifier = modifier,
        )
        return
    }
    val previous = (year - 1).takeIf { it in years }
    val next = (year + 1).takeIf { it in years }
    PeriodSwitcher(
        text = year.toString(),
        previousDescription = stringResource(R.string.stats_previous_year, previous?.toString() ?: none),
        nextDescription =
            if (next != null) {
                stringResource(R.string.stats_next_year, next.toString())
            } else {
                stringResource(R.string.stats_show_all_time)
            },
        onPrevious = previous?.let { { onSelect(it) } },
        onNext = next?.let { { onSelect(it) } } ?: onAllTime,
        modifier = modifier,
    )
}

/**
 * Km over [year] against last year, with how far ahead or behind this year is at its newest reading; with a null
 * [year] the odometer over all time. A note says that the line between the readings is an estimate.
 */
@Composable
private fun KmSection(
    history: KmHistory,
    year: Int?,
) {
    val line = remember(history, year) { if (year != null) history.year(year) else history.allTime() }
    val lastYear = remember(history, year) { year?.let { history.year(it - 1) } }
    Section(
        title = stringResource(if (year != null) R.string.stats_km_title_year else R.string.stats_km_title_all),
        trailing = stringResource(R.string.unit_km),
    ) {
        if (line == null) {
            SectionNote(
                stringResource(if (year != null) R.string.stats_km_none_year else R.string.stats_km_none_all),
            )
            return@Section
        }
        val comparison = remember(line, lastYear) { compareYears(line, lastYear) }
        val headline =
            comparison?.let {
                val km = formatKm(abs(it.differenceKm).roundToInt())
                val signed =
                    stringResource(
                        if (it.differenceKm.roundToInt() >= 0) R.string.stats_km_more else R.string.stats_km_fewer,
                        km,
                    )
                stringResource(R.string.stats_km_vs_last_year, signed, formatDayMonth(it.date))
            }
        val description =
            if (year != null) {
                val newest = line.dots.last()
                stringResource(
                    R.string.stats_km_description_year,
                    year,
                    formatKm(newest.km.roundToInt()),
                    formatDayMonth(newest.date),
                ) + (headline?.let { " $it." } ?: "")
            } else {
                stringResource(
                    R.string.stats_km_description_all,
                    formatDate(line.start),
                    formatDate(line.end),
                    formatKm(line.values.first().roundToInt()),
                    formatKm(line.values.last().roundToInt()),
                )
            }
        if (headline != null) {
            Text(headline, style = RevlogTheme.typography.numberSmall, color = RevlogTheme.colors.text)
        }
        KmChart(
            line,
            lastYear,
            year,
            history.startDate,
            stringResource(
                if (history.startIsPurchase) R.string.stats_km_start_purchase else R.string.stats_km_start_tracking,
            ),
            description,
        )
        SectionNote(stringResource(R.string.stats_km_estimate))
    }
}

/** Total cost and average consumption large; cost per km, distance, last consumption and price per litre below. */
@Composable
private fun TotalsPanel(
    summary: CostSummary,
    average: Double?,
    last: Double?,
    pricePerLitreCents: Double?,
    type: VehicleType,
) {
    val eur = stringResource(R.string.unit_eur)
    Panel {
        TotalsRow {
            TotalCell(
                value = formatCents(summary.totalCents),
                unit = eur,
                label = stringResource(R.string.stats_total_cost),
                large = true,
                first = true,
            )
            TotalCell(
                value = average?.let { formatConsumption(it) },
                unit = stringResource(R.string.unit_consumption),
                label = stringResource(R.string.stats_average_consumption),
                large = true,
                first = false,
            )
        }
        Box(Modifier.fillMaxWidth().height(RevlogTheme.shapes.hairline).background(RevlogTheme.colors.line))
        TotalsRow {
            TotalCell(
                value = summary.costPerKmCents?.let { formatCostPerKm(it) },
                unit = eur,
                label = stringResource(R.string.stats_cost_per_km),
                large = false,
                first = true,
            )
            TotalCell(
                value = summary.distanceKm.takeIf { it >= 0 }?.let { formatKm(it) },
                unit = stringResource(R.string.unit_km),
                label = distanceLabel(type),
                large = false,
                first = false,
            )
        }
        Box(Modifier.fillMaxWidth().height(RevlogTheme.shapes.hairline).background(RevlogTheme.colors.line))
        TotalsRow {
            TotalCell(
                value = last?.let { formatConsumption(it) },
                unit = stringResource(R.string.unit_consumption),
                label = stringResource(R.string.stats_last_consumption),
                large = false,
                first = true,
            )
            TotalCell(
                value = pricePerLitreCents?.let { formatPricePerLitre(it) },
                unit = eur,
                label = stringResource(R.string.stats_price_per_litre),
                large = false,
                first = false,
            )
        }
    }
}

@Composable
private fun TotalsRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), content = content)
}

@Composable
private fun RowScope.TotalCell(
    value: String?,
    unit: String,
    label: String,
    large: Boolean,
    first: Boolean,
) {
    val line = RevlogTheme.colors.line
    val hairline = RevlogTheme.shapes.hairline
    val none = stringResource(R.string.figure_none)
    val description =
        if (value != null) "$label: $value $unit" else "$label: ${stringResource(R.string.figure_none_description)}"
    Column(
        modifier =
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(
                    if (first) {
                        Modifier
                    } else {
                        Modifier.drawBehind { drawRect(line, size = Size(hairline.toPx(), size.height)) }
                    },
                ).clearAndSetSemantics { contentDescription = description }
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                text = value ?: none,
                style = if (large) RevlogTheme.typography.numberLarge else RevlogTheme.typography.numberMedium,
                color = if (value != null) RevlogTheme.colors.text else RevlogTheme.colors.muted,
                maxLines = 1,
            )
            if (value != null) {
                Text(
                    text = unit.uppercase(),
                    style = RevlogTheme.typography.label,
                    color = RevlogTheme.colors.muted,
                    modifier = Modifier.padding(bottom = if (large) 5.dp else 3.dp),
                )
            }
        }
        Text(label.uppercase(), style = RevlogTheme.typography.label, color = RevlogTheme.colors.muted)
    }
}

/** A panel with a heading and a caption on the right. */
@Composable
private fun Section(
    title: String,
    trailing: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Panel(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = title.uppercase(),
                    style = RevlogTheme.typography.section,
                    color = RevlogTheme.colors.muted,
                    modifier = Modifier.semantics { heading() },
                )
                Text(trailing.uppercase(), style = RevlogTheme.typography.section, color = RevlogTheme.colors.muted)
            }
            content()
        }
    }
}

/**
 * Where the per-km and consumption figures start, for a year up to the one the tracking start falls in, and only
 * when something was logged before it (otherwise nothing is left out).
 */
@Composable
private fun TrackingStartNote(
    figures: VehicleFigures,
    year: Int,
) {
    val start = figures.vehicle.trackingStartDate
    if (!figures.dataBeforeStart || year > start.year) return
    val text =
        if (year == start.year) {
            stringResource(R.string.stats_tracking_from, formatDate(start))
        } else {
            stringResource(R.string.stats_tracking_later, formatDate(start))
        }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 2.dp, height = 14.dp).background(RevlogTheme.colors.muted))
        SectionNote(text)
    }
}

@Composable
private fun SectionNote(text: String) {
    Text(text, style = RevlogTheme.typography.bodySmall, color = RevlogTheme.colors.muted)
}

/**
 * Consumption per fill-up: a line with a dot per fill-up, spaced evenly, on a shortened value range; the average
 * as a labelled reference line, the lowest and highest point labelled directly, the first and last month below.
 * Scrubbing marks the nearest fill-up with a guide line and a tooltip (date, consumption, km of the stretch).
 */
@Composable
private fun ConsumptionChart(
    segments: List<Segment>,
    average: Double?,
    year: Int,
) {
    val values = segments.map { it.consumption }
    val chart = consumptionChart(values, average) ?: return
    val colors = RevlogTheme.colors
    val typography = RevlogTheme.typography
    val measurer = rememberTextMeasurer()
    val monthStyle = typography.label.copy(color = colors.muted)
    val captionStyle = monthStyle.toSpanStyle()
    val valueStyle = typography.numberSmall.toSpanStyle().copy(color = colors.text)

    fun labelled(
        caption: String,
        value: String,
    ): AnnotatedString =
        buildAnnotatedString {
            withStyle(captionStyle) { append(caption.uppercase()) }
            append(" ")
            withStyle(valueStyle) { append(value) }
        }

    val avgText = average?.let { labelled(stringResource(R.string.stats_chart_average), formatConsumption(it)) }
    val minText =
        chart.minIndex?.let {
            labelled(
                stringResource(R.string.stats_chart_min),
                formatConsumption(values[it]),
            )
        }
    val maxText =
        chart.maxIndex?.let {
            labelled(
                stringResource(R.string.stats_chart_max),
                formatConsumption(values[it]),
            )
        }
    val scrubStyle = scrubStyle()
    val tooltips =
        segments.map {
            scrubStyle.tooltip(
                formatDate(it.closing.date),
                listOf(
                    stringResource(R.string.consumption_value, formatConsumption(it.consumption)),
                    stringResource(R.string.km_value, formatKm(it.distanceKm)),
                ),
            )
        }
    val scrub = remember(segments) { ScrubPosition() }
    // Where the last frame drew the points, for the scrub to snap to
    val drawn = remember { DrawnPoints() }
    val firstMonth = formatMonthShort(segments.first().closing.date).uppercase()
    val lastMonth = formatMonthShort(segments.last().closing.date).uppercase()
    val description =
        pluralStringResource(
            R.plurals.stats_chart_description,
            values.size,
            values.size,
            year,
            average?.let { formatConsumption(it) } ?: stringResource(R.string.figure_none),
            formatConsumption(values.min()),
            formatConsumption(values.max()),
            formatConsumption(values.last()),
        )
    Box(
        Modifier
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
                val gap = 8.dp.toPx()
                val dot = 5.dp.toPx()
                val avgLayout = avgText?.let { measurer.measure(it) }
                val plotLeft = dot + 2.dp.toPx()
                val plotRight = size.width - (avgLayout?.let { it.size.width + gap } ?: 0f) - dot - 2.dp.toPx()
                val plotTop = 24.dp.toPx()
                // Room below for the lowest point's label and the month row
                val plotBottom = size.height - 42.dp.toPx()
                val monthTop = size.height - 16.dp.toPx()

                fun x(fraction: Float) = plotLeft + (plotRight - plotLeft) * fraction

                fun y(fraction: Float) = plotBottom - (plotBottom - plotTop) * fraction

                val points = chart.xs.indices.map { Offset(x(chart.xs[it]), y(chart.ys[it])) }
                drawn.xs = DoubleArray(points.size) { points[it].x.toDouble() }
                drawn.ys = FloatArray(points.size) { points[it].y }
                drawn.top = 0f
                drawn.bottom = monthTop
                val path =
                    Path().apply {
                        moveTo(points[0].x, points[0].y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    // Average reference line with its label at the right end
                    val averageY = chart.averageY
                    if (avgLayout != null && averageY != null) {
                        val lineY = y(averageY)
                        drawLine(
                            colors.line,
                            Offset(0f, lineY),
                            Offset(plotRight + dot, lineY),
                            strokeWidth = 2.dp.toPx(),
                        )
                        val top = (lineY - avgLayout.size.height / 2f).within(0f, size.height - avgLayout.size.height)
                        drawText(avgLayout, topLeft = Offset(size.width - avgLayout.size.width, top))
                    }
                    // The line and a dot per fill-up
                    if (points.size > 1) drawPath(path, colors.accent, style = stroke)
                    points.forEach {
                        drawCircle(colors.panel, radius = dot + 1.dp.toPx(), center = it)
                        drawCircle(colors.accent, radius = dot - 1.dp.toPx(), center = it)
                    }
                    // Lowest and highest point labelled directly: above the highest, below the lowest
                    maxText?.let { text ->
                        val layout = measurer.measure(text)
                        val point = points[chart.maxIndex!!]
                        val left = (point.x - layout.size.width / 2f).within(0f, size.width - layout.size.width)
                        val top = (point.y - dot - 4.dp.toPx() - layout.size.height).coerceAtLeast(0f)
                        drawText(layout, topLeft = Offset(left, top))
                    }
                    minText?.let { text ->
                        val layout = measurer.measure(text)
                        val point = points[chart.minIndex!!]
                        val left = (point.x - layout.size.width / 2f).within(0f, size.width - layout.size.width)
                        val top = (point.y + dot + 4.dp.toPx()).coerceAtMost(monthTop - layout.size.height)
                        drawText(layout, topLeft = Offset(left, top))
                    }
                    // First and last month under their points
                    val firstLayout = measurer.measure(firstMonth, monthStyle)
                    drawText(firstLayout, topLeft = Offset(0f, monthTop))
                    if (points.size > 1 && lastMonth != firstMonth) {
                        val lastLayout = measurer.measure(lastMonth, monthStyle)
                        val left =
                            (points.last().x - lastLayout.size.width / 2f).within(
                                firstLayout.size.width + gap,
                                size.width - lastLayout.size.width,
                            )
                        drawText(lastLayout, topLeft = Offset(left, monthTop))
                    }
                }
            },
        )
        // The scrub overlay, the only part that reads the scrub position: guide, marked dot and tooltip
        Spacer(
            Modifier
                .matchParentSize()
                .scrubbable(scrub) { at -> nearestIndex(drawn.xs, at.x.toDouble()).takeIf { it >= 0 } }
                .drawBehind {
                    val i = scrub.index?.takeIf { it in tooltips.indices } ?: return@drawBehind
                    drawScrub(scrubStyle, measurer, drawn, i, colors.panel, tooltips[i])
                },
        )
    }
}

/** Like [coerceIn], but [min] wins when the range is empty (a label wider than the space it has). */
internal fun Float.within(
    min: Float,
    max: Float,
): Float = coerceAtMost(max).coerceAtLeast(min)

/** A category: name and amount, and a bar of its share of the year's total. */
@Composable
private fun CategoryRow(cost: CategoryCost) {
    val name = stringResource(cost.category.label)
    val amount = stringResource(R.string.money_eur, formatCents(cost.cents))
    val percent = (cost.share * 100).roundToInt()
    val description = stringResource(R.string.stats_category_description, name, amount, percent)
    val track = RevlogTheme.colors.line
    val fill = RevlogTheme.colors.accent
    Column(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = RevlogTheme.typography.body, color = RevlogTheme.colors.text)
            Text(amount, style = RevlogTheme.typography.numberSmall, color = RevlogTheme.colors.text)
        }
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = radius)
            val width = size.width * cost.share.toFloat().coerceIn(0f, 1f)
            if (width > 0f) drawRoundRect(fill, size = Size(width, size.height), cornerRadius = radius)
        }
    }
}

private val CostCategory.label: Int
    get() =
        when (this) {
            CostCategory.Fuel -> R.string.category_fuel
            CostCategory.Service -> R.string.category_service
            CostCategory.Insurance -> R.string.category_insurance
            CostCategory.Tax -> R.string.category_tax
            CostCategory.Parts -> R.string.category_parts
            CostCategory.Gear -> R.string.category_gear
            CostCategory.Parking -> R.string.category_parking
            CostCategory.Other -> R.string.category_other
        }
