package de.revlog.app.ui.vehicle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import de.revlog.app.R
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.Vehicle
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.navigation.OverviewRoute
import de.revlog.app.ui.navigation.RidesRoute
import de.revlog.app.ui.navigation.ServiceRoute
import de.revlog.app.ui.navigation.StatsRoute
import de.revlog.app.ui.navigation.TimelineRoute
import de.revlog.app.ui.overview.OverviewScreen
import de.revlog.app.ui.theme.RevlogTheme

/** A vehicle: header, the selected tab and the bottom tab bar. */
@Composable
fun VehicleScaffold(
    vehicle: Vehicle,
    currentReading: OdometerReading?,
    onOpenGarage: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onUpdateReading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabController = rememberNavController()
    val backStackEntry by tabController.currentBackStackEntryAsState()
    val selectedTab =
        VehicleTab.entries.firstOrNull { tab ->
            backStackEntry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
        } ?: VehicleTab.Overview

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                // The tab bar takes the bottom inset itself so its hairline and indicator stay on top
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                ),
    ) {
        VehicleHeader(
            name = vehicle.name,
            subtitle = vehicleSubtitle(vehicle),
            onOpenGarage = onOpenGarage,
            onEdit = onEdit,
            onArchive = onArchive,
        )
        Box(modifier = Modifier.weight(1f)) {
            NavHost(navController = tabController, startDestination = OverviewRoute) {
                composable<OverviewRoute> { OverviewScreen(vehicle, currentReading, onUpdateReading) }
                composable<TimelineRoute> { Placeholder(stringResource(R.string.tab_timeline)) }
                composable<ServiceRoute> { Placeholder(stringResource(R.string.tab_service)) }
                composable<StatsRoute> { Placeholder(stringResource(R.string.tab_stats)) }
                composable<RidesRoute> { Placeholder(stringResource(R.string.tab_rides)) }
            }
        }
        VehicleTabBar(
            selected = selectedTab,
            onSelect = { tab ->
                tabController.navigate(tab.route) {
                    popUpTo(tabController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
        )
    }
}
