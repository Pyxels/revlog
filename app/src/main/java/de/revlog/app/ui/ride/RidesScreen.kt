package de.revlog.app.ui.ride

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import de.revlog.app.ui.components.FloatingAddButton
import de.revlog.app.ui.components.ListHeading
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.PanelMenu
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.timeline.EntryRow

/** Where the Rides tab leads. */
class RidesActions(
    val onRecord: () -> Unit,
    val onAddManual: () -> Unit,
    val onOpenRide: (rideId: Long) -> Unit,
    val onOpenLive: () -> Unit,
    val onOpenFinish: () -> Unit,
)

/**
 * The Rides tab: the banner of a ride being recorded, the battery notice, and the vehicle's rides by month with
 * their distance, newest first. "Add ride" offers recording one or entering one by hand.
 */
@Composable
fun RidesScreen(
    viewModel: RidesViewModel,
    actions: RidesActions,
    modifier: Modifier = Modifier,
) {
    val months by viewModel.months.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        val list = months ?: return@Box
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
                        date = formatDayMonth(ride.date),
                        onClick = { actions.onOpenRide(ride.id) },
                        tile = { RideTile(ride, viewModel.outlines) },
                    )
                }
            }
        }
        AddRideButton(actions, Modifier.align(Alignment.BottomEnd).padding(16.dp))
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
