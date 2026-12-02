package de.revlog.app.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.format.formatCents
import de.revlog.app.format.formatConsumption
import de.revlog.app.format.formatDayMonth
import de.revlog.app.format.formatKm
import de.revlog.app.format.formatLitres
import de.revlog.app.format.formatMonthYear
import de.revlog.app.ui.components.FloatingAddButton
import de.revlog.app.ui.components.ListHeading
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.PanelMenu
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.components.bottomHairline
import de.revlog.app.ui.expense.label
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.ride.RideOutlines
import de.revlog.app.ui.ride.RideTile
import de.revlog.app.ui.ride.rideFacts
import de.revlog.app.ui.ride.rideTitle
import de.revlog.app.ui.serviceentry.doneByText
import de.revlog.app.ui.serviceentry.entryTitle
import de.revlog.app.ui.theme.RevlogTheme

/** Where the timeline leads. A read-only timeline (archived vehicle) offers no adding and no editing. */
class TimelineActions(
    val onOpenService: (entryId: Long) -> Unit,
    val onOpenFuel: (entryId: Long) -> Unit,
    val onOpenExpense: (entryId: Long) -> Unit,
    val onOpenRide: (rideId: Long) -> Unit,
    val onEditReading: ((readingId: Long) -> Unit)?,
    val onAddService: (() -> Unit)?,
    val onAddFuel: (() -> Unit)?,
    val onAddExpense: (() -> Unit)?,
    val onAddReading: (() -> Unit)?,
    val onAddRide: (() -> Unit)?,
)

/** The Timeline tab: all entries of the vehicle, newest first, by month, filterable by kind. */
@Composable
fun TimelineScreen(
    viewModel: TimelineViewModel,
    actions: TimelineActions,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TimelineContent(
        state = state,
        onSelectFilter = viewModel::select,
        actions = actions,
        rideOutlines = viewModel.rideOutlines,
        modifier = modifier,
    )
}

/**
 * The filter chips over the list of months, with "add entry" unless read-only. [header] leads the list, whatever
 * the filter.
 */
@Composable
fun TimelineContent(
    state: TimelineState,
    onSelectFilter: (TimelineFilter) -> Unit,
    actions: TimelineActions,
    rideOutlines: RideOutlines,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxSize()) {
        FilterChips(selected = state.filter, onSelect = onSelectFilter)
        Box(Modifier.weight(1f)) {
            val months = state.months ?: return@Box
            if (months.isEmpty()) {
                Column(Modifier.fillMaxSize()) {
                    if (header != null) Box(Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)) { header() }
                    Placeholder(
                        title = stringResource(R.string.timeline_empty_title),
                        body =
                            stringResource(
                                if (actions.onAddService ==
                                    null
                                ) {
                                    R.string.timeline_empty_read_only
                                } else {
                                    R.string.timeline_empty_body
                                },
                            ),
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                TimelineList(
                    months = months,
                    actions = actions,
                    rideOutlines = rideOutlines,
                    bottomPadding = if (actions.onAddService != null) 80.dp else 16.dp,
                    header = header,
                )
            }
            if (actions.onAddService != null) {
                AddEntryButton(
                    filter = state.filter,
                    actions = actions,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterChips(
    selected: TimelineFilter,
    onSelect: (TimelineFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Chips take their own width and scroll sideways when they do not fit, so no label clips at any font scale
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TimelineFilter.entries.forEach { filter ->
            val isSelected = filter == selected
            val shape = RevlogTheme.shapes.button
            Row(
                modifier =
                    Modifier
                        .widthIn(min = 64.dp)
                        .height(48.dp)
                        .clip(shape)
                        .background(if (isSelected) RevlogTheme.colors.accent else RevlogTheme.colors.panel)
                        .border(
                            RevlogTheme.shapes.hairline,
                            if (isSelected) RevlogTheme.colors.accent else RevlogTheme.colors.line,
                            shape,
                        ).selectable(selected = isSelected, role = Role.Tab) { onSelect(filter) }
                        .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val color = if (isSelected) RevlogTheme.colors.onAccent else RevlogTheme.colors.text
                if (isSelected) {
                    Icon(RevlogIcons.Check, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = stringResource(filter.label).uppercase(),
                    style = RevlogTheme.typography.label,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private val TimelineFilter.label: Int
    get() =
        when (this) {
            TimelineFilter.All -> R.string.timeline_filter_all
            TimelineFilter.Fuel -> R.string.entry_kind_fuel
            TimelineFilter.Service -> R.string.entry_kind_service
            TimelineFilter.Expense -> R.string.entry_kind_expense
            TimelineFilter.Ride -> R.string.entry_kind_ride
        }

@Composable
private fun TimelineList(
    months: List<TimelineMonth>,
    actions: TimelineActions,
    rideOutlines: RideOutlines,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
    ) {
        if (header != null) item(key = "header") { Box(Modifier.padding(top = 8.dp)) { header() } }
        months.forEach { month ->
            item(key = month.month.toString()) {
                val total = stringResource(R.string.money_eur, formatCents(month.totalCents))
                ListHeading(
                    title = formatMonthYear(month.month),
                    trailing = total,
                    trailingDescription = stringResource(R.string.timeline_total, total),
                )
            }
            items(month.items, key = { it.key }) { item ->
                when (item) {
                    is TimelineItem.Service -> {
                        val details = item.details
                        EntryRow(
                            icon = RevlogIcons.Service,
                            title = entryTitle(details),
                            amount =
                                details.entry.costCents?.let {
                                    stringResource(
                                        R.string.money_eur,
                                        formatCents(it),
                                    )
                                },
                            kind = stringResource(R.string.entry_kind_service),
                            facts =
                                stringResource(
                                    R.string.joined_pair,
                                    stringResource(R.string.km_value, formatKm(details.km)),
                                    doneByText(details.entry),
                                ),
                            date = formatDayMonth(item.date),
                            onClick = { actions.onOpenService(details.entry.id) },
                        )
                    }

                    is TimelineItem.Fuel -> {
                        val details = item.details
                        val litres = stringResource(R.string.litres_value, formatLitres(details.entry.millilitres))
                        EntryRow(
                            icon = RevlogIcons.Fuel,
                            title = stringResource(R.string.fuel_fill_up),
                            amount = stringResource(R.string.money_eur, formatCents(details.entry.totalPriceCents)),
                            kind = stringResource(R.string.entry_kind_fuel),
                            facts =
                                when {
                                    item.consumption != null -> {
                                        stringResource(
                                            R.string.joined_pair,
                                            litres,
                                            stringResource(
                                                R.string.consumption_value,
                                                formatConsumption(item.consumption),
                                            ),
                                        )
                                    }

                                    !details.entry.fullTank -> {
                                        stringResource(
                                            R.string.joined_pair,
                                            litres,
                                            stringResource(R.string.fuel_tank_partial).lowercase(),
                                        )
                                    }

                                    else -> {
                                        litres
                                    }
                                },
                            date = formatDayMonth(item.date),
                            onClick = { actions.onOpenFuel(details.entry.id) },
                        )
                    }

                    is TimelineItem.Expense -> {
                        val expense = item.expense
                        EntryRow(
                            icon = RevlogIcons.Expense,
                            title = stringResource(expense.category.label),
                            amount = stringResource(R.string.money_eur, formatCents(expense.amountCents)),
                            kind = stringResource(R.string.entry_kind_expense),
                            facts =
                                expense.notes
                                    ?.lineSequence()
                                    ?.first()
                                    .orEmpty(),
                            date = formatDayMonth(item.date),
                            onClick = { actions.onOpenExpense(expense.id) },
                        )
                    }

                    is TimelineItem.Ride -> {
                        val ride = item.ride
                        EntryRow(
                            icon = RevlogIcons.Rides,
                            title = rideTitle(ride),
                            amount = null,
                            kind = stringResource(R.string.entry_kind_ride),
                            facts = rideFacts(ride),
                            date = formatDayMonth(item.date),
                            onClick = { actions.onOpenRide(ride.id) },
                            tile = { RideTile(ride, rideOutlines) },
                        )
                    }

                    is TimelineItem.Reading -> {
                        val onEdit = actions.onEditReading
                        EntryRow(
                            icon = RevlogIcons.Overview,
                            title = stringResource(R.string.timeline_reading),
                            amount = null,
                            kind = stringResource(R.string.odometer_title),
                            facts = stringResource(R.string.km_value, formatKm(item.reading.km)),
                            date = formatDayMonth(item.date),
                            onClick = onEdit?.let { { it(item.reading.id) } },
                        )
                    }
                }
            }
        }
    }
}

private val TimelineItem.key: String
    get() =
        when (this) {
            is TimelineItem.Service -> "service-${details.entry.id}"
            is TimelineItem.Fuel -> "fuel-${details.entry.id}"
            is TimelineItem.Expense -> "expense-${expense.id}"
            is TimelineItem.Reading -> "reading-${reading.id}"
            is TimelineItem.Ride -> "ride-${ride.id}"
        }

/** A 72 dp list row: kind icon (or a [tile] drawn in its place), title and amount, then kind label, facts and date. */
@Composable
fun EntryRow(
    icon: ImageVector,
    title: String,
    amount: String?,
    kind: String,
    facts: String,
    date: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    tile: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .bottomHairline()
                .semantics(mergeDescendants = true) {}
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .background(RevlogTheme.colors.panel, RevlogTheme.shapes.tile)
                    .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, RevlogTheme.shapes.tile),
            contentAlignment = Alignment.Center,
        ) {
            if (tile != null) {
                tile()
            } else {
                Icon(icon, contentDescription = null, tint = RevlogTheme.colors.text, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = RevlogTheme.typography.body,
                    color = RevlogTheme.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (amount != null) {
                    Text(amount, style = RevlogTheme.typography.numberSmall, color = RevlogTheme.colors.text)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(kind.uppercase(), style = RevlogTheme.typography.label, color = RevlogTheme.colors.muted)
                Text(
                    text = facts,
                    style = RevlogTheme.typography.numberSmall,
                    color = RevlogTheme.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(date, style = RevlogTheme.typography.numberSmall, color = RevlogTheme.colors.muted)
            }
        }
    }
}

/** "Add entry": the matching form directly while a kind filter is on, otherwise a picker of the kinds. */
@Composable
private fun AddEntryButton(
    filter: TimelineFilter,
    actions: TimelineActions,
    modifier: Modifier = Modifier,
) {
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val onAddService = actions.onAddService ?: return
    val onAddFuel = actions.onAddFuel ?: return
    val onAddExpense = actions.onAddExpense ?: return
    val onAddReading = actions.onAddReading ?: return
    val onAddRide = actions.onAddRide ?: return
    Box(modifier) {
        FloatingAddButton(
            text = stringResource(R.string.timeline_add_entry),
            onClick = {
                when (filter) {
                    TimelineFilter.Fuel -> onAddFuel()
                    TimelineFilter.Service -> onAddService()
                    TimelineFilter.Expense -> onAddExpense()
                    TimelineFilter.Ride -> onAddRide()
                    TimelineFilter.All -> pickerOpen = true
                }
            },
        )
        PanelMenu(
            expanded = pickerOpen,
            onDismiss = { pickerOpen = false },
            actions =
                listOf(
                    MenuAction(RevlogIcons.Fuel, stringResource(R.string.entry_kind_fuel), onAddFuel),
                    MenuAction(RevlogIcons.Service, stringResource(R.string.entry_kind_service), onAddService),
                    MenuAction(RevlogIcons.Expense, stringResource(R.string.entry_kind_expense), onAddExpense),
                    MenuAction(RevlogIcons.Rides, stringResource(R.string.ride_manual), onAddRide),
                    MenuAction(RevlogIcons.Overview, stringResource(R.string.timeline_reading), onAddReading),
                ),
        )
    }
}
