package de.revlog.app.ui.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.ui.components.ScreenHeader
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.stats.OwnershipPanel
import de.revlog.app.ui.stats.StatsViewModel
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.timeline.TimelineActions
import de.revlog.app.ui.timeline.TimelineContent
import de.revlog.app.ui.timeline.TimelineViewModel

/**
 * The timeline of an archived vehicle, read-only: entries open as they are, nothing is added or edited. Its total
 * cost of ownership, the sale price included, leads the list.
 */
@Composable
fun ArchivedHistoryScreen(
    timelineViewModel: TimelineViewModel,
    vehicleViewModel: ArchivedHistoryViewModel,
    statsViewModel: StatsViewModel,
    onBack: () -> Unit,
    onOpenService: (entryId: Long) -> Unit,
    onOpenFuel: (entryId: Long) -> Unit,
    onOpenExpense: (entryId: Long) -> Unit,
    onOpenRide: (rideId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val vehicle by vehicleViewModel.vehicle.collectAsStateWithLifecycle()
    val timeline by timelineViewModel.state.collectAsStateWithLifecycle()
    val figures by statsViewModel.figures.collectAsStateWithLifecycle()
    val newRoad by timelineViewModel.newRoad.collectAsStateWithLifecycle()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        ScreenHeader(
            title = vehicle?.name.orEmpty(),
            navigationIcon = RevlogIcons.Back,
            navigationLabel = stringResource(R.string.navigate_back),
            onNavigate = onBack,
        )
        TimelineContent(
            state = timeline,
            onSelectFilter = timelineViewModel::select,
            actions =
                TimelineActions(
                    onOpenService = onOpenService,
                    onOpenFuel = onOpenFuel,
                    onOpenExpense = onOpenExpense,
                    onOpenRide = onOpenRide,
                    onEditReading = null,
                    onAddService = null,
                    onAddFuel = null,
                    onAddExpense = null,
                    onAddReading = null,
                    onAddRide = null,
                ),
            rideOutlines = timelineViewModel.rideOutlines,
            newRoad = newRoad,
            header = figures?.let { { OwnershipPanel(it) } },
        )
    }
}
