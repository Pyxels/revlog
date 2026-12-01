package de.revlog.app.ui.vehicle

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import de.revlog.app.R
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.navigation.OverviewRoute
import de.revlog.app.ui.navigation.RidesRoute
import de.revlog.app.ui.navigation.ServiceRoute
import de.revlog.app.ui.navigation.StatsRoute
import de.revlog.app.ui.navigation.TimelineRoute

/** The five bottom tabs of a vehicle, in bar order. */
enum class VehicleTab(
    val route: Any,
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    Overview(OverviewRoute, R.string.tab_overview, RevlogIcons.Overview),
    Timeline(TimelineRoute, R.string.tab_timeline, RevlogIcons.Timeline),
    Service(ServiceRoute, R.string.tab_service, RevlogIcons.Service),
    Stats(StatsRoute, R.string.tab_stats, RevlogIcons.Stats),
    Rides(RidesRoute, R.string.tab_rides, RevlogIcons.Rides),
}
