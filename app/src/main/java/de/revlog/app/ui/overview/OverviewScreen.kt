package de.revlog.app.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.Vehicle
import de.revlog.app.format.formatConsumption
import de.revlog.app.format.formatCostPerKm
import de.revlog.app.format.formatKm
import de.revlog.app.odometer.ReadingAge
import de.revlog.app.odometer.readingAge
import de.revlog.app.service.TaskItem
import de.revlog.app.ui.components.Figure
import de.revlog.app.ui.components.FiguresPanel
import de.revlog.app.ui.components.OutlineButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.ride.RecordingBanner
import de.revlog.app.ui.service.ServiceTasksViewModel
import de.revlog.app.ui.service.TaskRow
import de.revlog.app.ui.stats.StatsViewModel
import de.revlog.app.ui.stats.VehicleFigures
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.whatsnew.WhatsNewCard
import de.revlog.app.ui.whatsnew.WhatsNewViewModel
import java.time.LocalDate

/**
 * The dashboard: the banner of a ride being recorded, odometer, quick actions (ride starts recording), where the
 * vehicle is parked ([parking], see [ParkingSection]), the service tasks and the key figures.
 */
@Composable
fun OverviewScreen(
    vehicle: Vehicle,
    currentReading: OdometerReading?,
    tasksViewModel: ServiceTasksViewModel,
    statsViewModel: StatsViewModel,
    whatsNewViewModel: WhatsNewViewModel,
    parking: @Composable () -> Unit,
    onUpdateReading: () -> Unit,
    onAddFuel: () -> Unit,
    onAddService: () -> Unit,
    onAddExpense: () -> Unit,
    onStartRide: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenFinish: () -> Unit,
    onOpenTasks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tasks by tasksViewModel.tasks.collectAsStateWithLifecycle()
    val figures by statsViewModel.figures.collectAsStateWithLifecycle()
    val whatsNew by whatsNewViewModel.unseen.collectAsStateWithLifecycle()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        RecordingBanner(onOpenLive = onOpenLive, onOpenFinish = onOpenFinish)
        if (whatsNew.isNotEmpty()) WhatsNewCard(whatsNew, onOk = whatsNewViewModel::ok)
        OdometerPanel(
            km = currentReading?.km ?: vehicle.startOdometerKm,
            readOn = currentReading?.date,
            onUpdateReading = onUpdateReading,
        )
        QuickActions(
            onAddFuel = onAddFuel,
            onAddService = onAddService,
            onAddExpense = onAddExpense,
            onStartRide = onStartRide,
        )
        parking()
        val list = tasks
        if (!list.isNullOrEmpty()) ServiceSection(list, onOpenTasks)
        figures?.let { KeyFigures(it) }
    }
}

private const val OVERVIEW_TASKS = 4

/** The quick action tiles: fuel, service, expense, and ride in the accent colour, which starts recording. */
@Composable
private fun QuickActions(
    onAddFuel: () -> Unit,
    onAddService: () -> Unit,
    onAddExpense: () -> Unit,
    onStartRide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickAction(RevlogIcons.Fuel, stringResource(R.string.entry_kind_fuel), onAddFuel, Modifier.weight(1f))
        QuickAction(RevlogIcons.Service, stringResource(R.string.entry_kind_service), onAddService, Modifier.weight(1f))
        QuickAction(RevlogIcons.Expense, stringResource(R.string.entry_kind_expense), onAddExpense, Modifier.weight(1f))
        QuickAction(
            RevlogIcons.Rides,
            stringResource(R.string.entry_kind_ride),
            onStartRide,
            Modifier.weight(1f),
            accent = true,
        )
    }
}

/**
 * Average consumption, all costs per km over the whole distance logged and the distance of this year. A figure
 * without enough data shows a dash.
 */
@Composable
private fun KeyFigures(
    figures: VehicleFigures,
    modifier: Modifier = Modifier,
) {
    val year = LocalDate.now().year
    FiguresPanel(
        figures =
            listOf(
                Figure(
                    figures.fuel.averageConsumption?.let { formatConsumption(it) },
                    stringResource(R.string.overview_average_consumption),
                ),
                Figure(
                    figures.costs.overall.costPerKmCents
                        ?.let { formatCostPerKm(it) },
                    stringResource(R.string.overview_cost_per_km),
                ),
                Figure(
                    figures.costs
                        .year(year)
                        .distanceKm
                        .takeIf { it >= 0 }
                        ?.let { formatKm(it) },
                    stringResource(R.string.overview_km_in_year, year),
                ),
            ),
        verticalPadding = 14.dp,
        gap = 4.dp,
        modifier = modifier,
    )
}

/** A quick action tile; the [accent] one (ride) is filled. */
@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val shape = RevlogTheme.shapes.tile
    val content = if (accent) RevlogTheme.colors.onAccent else RevlogTheme.colors.text
    Column(
        modifier =
            modifier
                .height(68.dp)
                .clip(shape)
                .background(if (accent) RevlogTheme.colors.accent else RevlogTheme.colors.panel)
                .border(
                    RevlogTheme.shapes.hairline,
                    if (accent) RevlogTheme.colors.accent else RevlogTheme.colors.line,
                    shape,
                ).clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
        Text(label.uppercase(), style = RevlogTheme.typography.label, color = content)
    }
}

/** The most urgent tasks, with a link to all of them on the Service tab. */
@Composable
private fun ServiceSection(
    tasks: List<TaskItem>,
    onOpenTasks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tab_service).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.muted,
                modifier = Modifier.semantics { heading() },
            )
            Box(
                modifier =
                    Modifier
                        .height(48.dp)
                        .clip(RevlogTheme.shapes.button)
                        .clickable(role = Role.Button, onClick = onOpenTasks)
                        .padding(start = 8.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = pluralStringResource(R.plurals.overview_all_tasks, tasks.size, tasks.size).uppercase(),
                    style = RevlogTheme.typography.section,
                    color = RevlogTheme.colors.accent,
                )
            }
        }
        tasks.take(OVERVIEW_TASKS).forEach { TaskRow(it) }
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
