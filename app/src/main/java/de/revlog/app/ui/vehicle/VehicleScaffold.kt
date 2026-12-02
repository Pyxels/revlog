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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.Vehicle
import de.revlog.app.ui.appViewModel
import de.revlog.app.ui.navigation.OverviewRoute
import de.revlog.app.ui.navigation.RidesRoute
import de.revlog.app.ui.navigation.ServiceRoute
import de.revlog.app.ui.navigation.StatsRoute
import de.revlog.app.ui.navigation.TimelineRoute
import de.revlog.app.ui.overview.OverviewScreen
import de.revlog.app.ui.overview.ParkingSection
import de.revlog.app.ui.overview.ParkingViewModel
import de.revlog.app.ui.ride.RidesActions
import de.revlog.app.ui.ride.RidesScreen
import de.revlog.app.ui.ride.RidesViewModel
import de.revlog.app.ui.service.ServiceScreen
import de.revlog.app.ui.service.ServiceTasksViewModel
import de.revlog.app.ui.stats.StatsScreen
import de.revlog.app.ui.stats.StatsViewModel
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.timeline.TimelineActions
import de.revlog.app.ui.timeline.TimelineScreen
import de.revlog.app.ui.timeline.TimelineViewModel
import de.revlog.app.ui.whatsnew.WhatsNewViewModel

/** Where the vehicle's header and tabs lead; ids are of the shown vehicle's entries and tasks. */
class VehicleActions(
    val onOpenGarage: () -> Unit,
    val onEdit: () -> Unit,
    val onArchive: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onUpdateReading: () -> Unit,
    val onEditReading: (readingId: Long) -> Unit,
    val onAddService: () -> Unit,
    val onOpenService: (entryId: Long) -> Unit,
    val onAddFuel: () -> Unit,
    val onOpenFuel: (entryId: Long) -> Unit,
    val onAddExpense: () -> Unit,
    val onOpenExpense: (entryId: Long) -> Unit,
    val onAddTask: () -> Unit,
    val onEditTask: (taskId: Long) -> Unit,
    val onStartRide: () -> Unit,
    val onAddRide: () -> Unit,
    val onOpenRide: (rideId: Long) -> Unit,
    val onOpenArchivedRide: (rideId: Long) -> Unit,
    val onOpenLive: () -> Unit,
    val onOpenFinish: () -> Unit,
)

/**
 * A vehicle: header, the selected tab and the bottom tab bar. The tab destinations outlive a vehicle switch, so
 * their ViewModels are keyed by the vehicle id. [openService] selects the Service tab (a tapped reminder), then
 * calls [onServiceShow].
 */
@Composable
fun VehicleScaffold(
    vehicle: Vehicle,
    currentReading: OdometerReading?,
    actions: VehicleActions,
    modifier: Modifier = Modifier,
    openService: Boolean = false,
    onServiceShow: () -> Unit = {},
    onTabShow: (VehicleTab) -> Unit = {},
) {
    val tabController = rememberNavController()
    val currentOnServiceShow by rememberUpdatedState(onServiceShow)
    LaunchedEffect(openService) {
        if (openService) {
            tabController.selectTab(VehicleTab.Service)
            currentOnServiceShow()
        }
    }
    val backStackEntry by tabController.currentBackStackEntryAsState()
    val selectedTab =
        VehicleTab.entries.firstOrNull { tab ->
            backStackEntry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
        } ?: VehicleTab.Overview
    val currentOnTabShown by rememberUpdatedState(onTabShow)
    LaunchedEffect(selectedTab) { currentOnTabShown(selectedTab) }
    val key = "vehicle-${vehicle.id}"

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
            onOpenGarage = actions.onOpenGarage,
            onEdit = actions.onEdit,
            onArchive = actions.onArchive,
            onOpenSettings = actions.onOpenSettings,
        )
        Box(modifier = Modifier.weight(1f)) {
            NavHost(navController = tabController, startDestination = OverviewRoute) {
                composable<OverviewRoute> {
                    OverviewScreen(
                        vehicle = vehicle,
                        currentReading = currentReading,
                        tasksViewModel = appViewModel(key) { ServiceTasksViewModel(it, vehicle.id) },
                        statsViewModel = appViewModel(key) { StatsViewModel(it, vehicle.id) },
                        whatsNewViewModel = appViewModel { WhatsNewViewModel(it) },
                        parking = {
                            ParkingSection(
                                vehicleName = vehicle.name,
                                viewModel = appViewModel(key) { ParkingViewModel(it, vehicle.id) },
                            )
                        },
                        onUpdateReading = actions.onUpdateReading,
                        onAddFuel = actions.onAddFuel,
                        onAddService = actions.onAddService,
                        onAddExpense = actions.onAddExpense,
                        onStartRide = actions.onStartRide,
                        onOpenLive = actions.onOpenLive,
                        onOpenFinish = actions.onOpenFinish,
                        onOpenTasks = { tabController.selectTab(VehicleTab.Service) },
                    )
                }
                composable<TimelineRoute> {
                    TimelineScreen(
                        viewModel = appViewModel(key) { TimelineViewModel(it, vehicle.id) },
                        actions =
                            TimelineActions(
                                onOpenService = actions.onOpenService,
                                onOpenFuel = actions.onOpenFuel,
                                onOpenExpense = actions.onOpenExpense,
                                onOpenRide = actions.onOpenRide,
                                onEditReading = actions.onEditReading,
                                onAddService = actions.onAddService,
                                onAddFuel = actions.onAddFuel,
                                onAddExpense = actions.onAddExpense,
                                onAddReading = actions.onUpdateReading,
                                onAddRide = actions.onAddRide,
                            ),
                    )
                }
                composable<ServiceRoute> {
                    ServiceScreen(
                        viewModel = appViewModel(key) { ServiceTasksViewModel(it, vehicle.id) },
                        onAddTask = actions.onAddTask,
                        onEditTask = actions.onEditTask,
                    )
                }
                composable<StatsRoute> {
                    StatsScreen(viewModel = appViewModel(key) { StatsViewModel(it, vehicle.id) })
                }
                composable<RidesRoute> {
                    RidesScreen(
                        viewModel = appViewModel(key) { RidesViewModel(it, vehicle.id) },
                        actions =
                            RidesActions(
                                onRecord = actions.onStartRide,
                                onAddManual = actions.onAddRide,
                                onOpenRide = actions.onOpenRide,
                                onOpenArchivedRide = actions.onOpenArchivedRide,
                                onOpenLive = actions.onOpenLive,
                                onOpenFinish = actions.onOpenFinish,
                            ),
                    )
                }
            }
        }
        VehicleTabBar(selected = selectedTab, onSelect = tabController::selectTab)
    }
}

private fun NavHostController.selectTab(tab: VehicleTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
