package de.revlog.app.ui.ride

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.format.formatDayMonth
import de.revlog.app.format.formatMonthYear
import de.revlog.app.format.formatRideKmWhole
import de.revlog.app.ride.NewRoad
import de.revlog.app.ui.components.FloatingAddButton
import de.revlog.app.ui.components.LabelChip
import de.revlog.app.ui.components.ListHeading
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.PanelMenu
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.timeline.EntryRow

/** Where the Rides tab leads; a ride of an archived vehicle (on the map of all vehicles) opens read-only. */
class RidesActions(
    val onRecord: () -> Unit,
    val onAddManual: () -> Unit,
    val onOpenRide: (rideId: Long) -> Unit,
    val onOpenArchivedRide: (rideId: Long) -> Unit,
    val onOpenLive: () -> Unit,
    val onOpenFinish: () -> Unit,
)

/**
 * The Rides tab: a List and Map switch on top. The list has the banner of a ride being recorded, the battery notice,
 * and the vehicle's rides by month with their distance, newest first; "Add ride" offers recording one or entering one
 * by hand. The map has the banner, the "All vehicles" switch beside the view switch and the map of the recorded
 * tracks (see [RideMapContent]).
 */
@Composable
fun RidesScreen(
    viewModel: RidesViewModel,
    actions: RidesActions,
    modifier: Modifier = Modifier,
) {
    val view by viewModel.view.collectAsStateWithLifecycle()
    val newRoad by viewModel.newRoad.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            when (view) {
                RidesView.List -> {
                    val months by viewModel.months.collectAsStateWithLifecycle()
                    ViewSwitch(view, viewModel::showView, Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp))
                    months?.let { RideList(it, viewModel.outlines, newRoad, actions, Modifier.weight(1f)) }
                }

                RidesView.Map -> {
                    val map by viewModel.map.collectAsStateWithLifecycle()
                    val filter by viewModel.filter.collectAsStateWithLifecycle()
                    ViewSwitch(
                        view,
                        viewModel::showView,
                        Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                        allVehicles = filter.allVehicles,
                        onToggleAllVehicles = viewModel::toggleAllVehicles,
                    )
                    RecordingBanner(
                        onOpenLive = actions.onOpenLive,
                        onOpenFinish = actions.onOpenFinish,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                    )
                    RideMapContent(
                        state = map,
                        filter = filter,
                        newRoad = newRoad,
                        camera = viewModel.camera,
                        onStepPeriod = viewModel::stepPeriod,
                        onOpenRide = { row ->
                            if (row.archived) {
                                actions.onOpenArchivedRide(
                                    row.ride.id,
                                )
                            } else {
                                actions.onOpenRide(row.ride.id)
                            }
                        },
                        modifier = Modifier.weight(1f).padding(top = 8.dp),
                    )
                }
            }
        }
        if (view == RidesView.List) {
            AddRideButton(actions, Modifier.align(Alignment.BottomEnd).padding(16.dp))
        }
    }
}

/** List or Map; on the map also the "All vehicles" switch, at the far end. */
@Composable
private fun ViewSwitch(
    view: RidesView,
    onSelect: (RidesView) -> Unit,
    modifier: Modifier = Modifier,
    allVehicles: Boolean = false,
    onToggleAllVehicles: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LabelChip(
                text = stringResource(R.string.rides_view_list),
                selected = view == RidesView.List,
                onClick = { onSelect(RidesView.List) },
            )
            LabelChip(
                text = stringResource(R.string.rides_view_map),
                selected = view == RidesView.Map,
                onClick = { onSelect(RidesView.Map) },
            )
        }
        if (onToggleAllVehicles != null) {
            Spacer(Modifier.weight(1f))
            LabelChip(
                text = stringResource(R.string.rides_map_all_vehicles),
                selected = allVehicles,
                onClick = onToggleAllVehicles,
                toggle = true,
            )
        }
    }
}

/** The vehicle's rides by month, below the banner and the battery notice. */
@Composable
private fun RideList(
    list: List<RideMonth>,
    outlines: RideOutlines,
    newRoad: Map<Long, NewRoad>?,
    actions: RidesActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 80.dp),
    ) {
        item(key = "notices") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RecordingBanner(onOpenLive = actions.onOpenLive, onOpenFinish = actions.onOpenFinish)
                BatteryNotice()
            }
        }
        if (list.isEmpty()) {
            item(key = "empty") {
                Placeholder(
                    title = stringResource(R.string.rides_empty_title),
                    body = stringResource(R.string.rides_empty_body),
                    modifier = Modifier.padding(top = 48.dp),
                )
            }
        }
        list.forEach { month ->
            item(key = month.month.toString()) {
                val total = stringResource(R.string.km_value, formatRideKmWhole(month.distanceMetres.toDouble()))
                ListHeading(
                    title = formatMonthYear(month.month),
                    trailing = total,
                    trailingDescription = stringResource(R.string.timeline_total, total),
                )
            }
            items(month.rides, key = { "ride-${it.id}" }) { ride ->
                EntryRow(
                    icon = RevlogIcons.Rides,
                    title = rideTitle(ride),
                    amount = null,
                    kind = stringResource(R.string.entry_kind_ride),
                    facts = rideFacts(ride),
                    titleNote = newRoadNote(newRoad?.get(ride.id)?.newMetres),
                    date = formatDayMonth(ride.date),
                    onClick = { actions.onOpenRide(ride.id) },
                    tile = { RideTile(ride, outlines) },
                )
            }
        }
    }
}

@Composable
private fun AddRideButton(
    actions: RidesActions,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        FloatingAddButton(text = stringResource(R.string.ride_add), onClick = { open = true })
        PanelMenu(
            expanded = open,
            onDismiss = { open = false },
            actions =
                listOf(
                    MenuAction(RevlogIcons.Rides, stringResource(R.string.ride_record), actions.onRecord),
                    MenuAction(RevlogIcons.Edit, stringResource(R.string.ride_enter_manual), actions.onAddManual),
                ),
        )
    }
}
