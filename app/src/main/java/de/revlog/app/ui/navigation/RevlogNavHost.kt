package de.revlog.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import de.revlog.app.ui.appViewModel
import de.revlog.app.ui.appViewModelWithState
import de.revlog.app.ui.archive.ArchiveVehicleScreen
import de.revlog.app.ui.archive.ArchiveVehicleViewModel
import de.revlog.app.ui.archive.ArchivedHistoryScreen
import de.revlog.app.ui.archive.ArchivedHistoryViewModel
import de.revlog.app.ui.archive.ArchivedVehiclesScreen
import de.revlog.app.ui.archive.ArchivedVehiclesViewModel
import de.revlog.app.ui.attachment.PhotoViewerScreen
import de.revlog.app.ui.expense.ExpenseDetailScreen
import de.revlog.app.ui.expense.ExpenseDetailViewModel
import de.revlog.app.ui.expense.ExpenseFormScreen
import de.revlog.app.ui.expense.ExpenseFormViewModel
import de.revlog.app.ui.fuel.FuelDetailScreen
import de.revlog.app.ui.fuel.FuelDetailViewModel
import de.revlog.app.ui.fuel.FuelFormScreen
import de.revlog.app.ui.fuel.FuelFormViewModel
import de.revlog.app.ui.garage.GarageScreen
import de.revlog.app.ui.garage.GarageViewModel
import de.revlog.app.ui.odometer.OdometerFormScreen
import de.revlog.app.ui.odometer.OdometerFormViewModel
import de.revlog.app.ui.service.TaskFormScreen
import de.revlog.app.ui.service.TaskFormViewModel
import de.revlog.app.ui.serviceentry.ServiceEntryDetailScreen
import de.revlog.app.ui.serviceentry.ServiceEntryDetailViewModel
import de.revlog.app.ui.serviceentry.ServiceEntryFormScreen
import de.revlog.app.ui.serviceentry.ServiceEntryFormViewModel
import de.revlog.app.ui.settings.SettingsScreen
import de.revlog.app.ui.settings.SettingsViewModel
import de.revlog.app.ui.stats.StatsViewModel
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.timeline.TimelineViewModel
import de.revlog.app.ui.vehicle.NotificationPermissionPrompt
import de.revlog.app.ui.vehicle.VehicleActions
import de.revlog.app.ui.vehicle.VehicleScaffold
import de.revlog.app.ui.vehicle.VehicleState
import de.revlog.app.ui.vehicle.VehicleViewModel
import de.revlog.app.ui.vehicleform.VehicleFormScreen
import de.revlog.app.ui.vehicleform.VehicleFormViewModel

/**
 * Top-level destinations. The vehicle tabs live in a nested host inside [VehicleScaffold].
 * Callbacks only act while their destination is resumed, so a double tap navigates once.
 * [openServiceOf] (a tapped reminder, already made the current vehicle) brings back the vehicle tabs and selects
 * the Service tab of that vehicle, then calls [onServiceShow].
 */
@Composable
fun RevlogNavHost(
    openServiceOf: Long?,
    onServiceShow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    LaunchedEffect(openServiceOf) {
        if (openServiceOf != null) navController.backToVehicle()
    }
    NavHost(
        navController = navController,
        startDestination = VehicleRoute,
        modifier = modifier.background(RevlogTheme.colors.ground),
    ) {
        composable<VehicleRoute> {
            VehicleDestination(navController, openServiceOf, onServiceShow)
        }
        composable<GarageRoute> {
            GarageScreen(
                viewModel = appViewModel { GarageViewModel(it) },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onSelect = {
                    // The preference write finishes first; skip the pop if another screen was opened meanwhile
                    if (navController.currentDestination?.hasRoute<GarageRoute>() == true) navController.popBackStack()
                },
                onAddVehicle = dropUnlessResumed { navController.navigate(AddVehicleRoute) },
                onOpenSettings = dropUnlessResumed { navController.navigate(SettingsRoute) },
                onOpenArchive = dropUnlessResumed { navController.navigate(ArchivedVehiclesRoute) },
            )
        }
        composable<PhotoViewerRoute> { entry ->
            PhotoViewerScreen(
                file = entry.toRoute<PhotoViewerRoute>().file,
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(
                viewModel = appViewModel { SettingsViewModel(it) },
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<ArchivedVehiclesRoute> {
            ArchivedVehiclesScreen(
                viewModel = appViewModel { ArchivedVehiclesViewModel(it) },
                onBack = dropUnlessResumed { navController.popBackStack() },
                onOpenHistory = dropUnlessResumedWith { navController.navigate(ArchivedHistoryRoute(it)) },
            )
        }
        composable<AddVehicleRoute> {
            VehicleFormScreen(
                viewModel =
                    appViewModelWithState {
                        container,
                        state,
                        ->
                        VehicleFormViewModel(container, state, vehicleId = null)
                    },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.backToVehicle() },
            )
        }
        composable<EditVehicleRoute> { entry ->
            val route = entry.toRoute<EditVehicleRoute>()
            VehicleFormScreen(
                viewModel =
                    appViewModelWithState {
                        container,
                        state,
                        ->
                        VehicleFormViewModel(container, state, route.vehicleId)
                    },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.popBackStack() },
            )
        }
        composable<ArchiveVehicleRoute> { entry ->
            val route = entry.toRoute<ArchiveVehicleRoute>()
            ArchiveVehicleScreen(
                viewModel = appViewModel { ArchiveVehicleViewModel(it, route.vehicleId) },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.backToVehicle() },
            )
        }
        composable<OdometerRoute> { entry ->
            val route = entry.toRoute<OdometerRoute>()
            OdometerFormScreen(
                viewModel = appViewModel { OdometerFormViewModel(it, route.vehicleId, route.readingId) },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.popBackStack() },
            )
        }
        composable<TaskFormRoute> { entry ->
            val route = entry.toRoute<TaskFormRoute>()
            TaskFormScreen(
                viewModel = appViewModel { TaskFormViewModel(it, route.vehicleId, route.taskId) },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.popBackStack() },
            )
        }
        composable<ServiceEntryFormRoute> { entry ->
            val route = entry.toRoute<ServiceEntryFormRoute>()
            ServiceEntryFormScreen(
                viewModel =
                    appViewModelWithState { container, state ->
                        ServiceEntryFormViewModel(container, state, route.vehicleId, route.entryId)
                    },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.popBackStack() },
            )
        }
        composable<ServiceEntryDetailRoute> { entry ->
            val route = entry.toRoute<ServiceEntryDetailRoute>()
            val onEdit =
                dropUnlessResumedWith<Pair<Long, Long>> { (vehicleId, entryId) ->
                    navController.navigate(ServiceEntryFormRoute(vehicleId, entryId))
                }
            ServiceEntryDetailScreen(
                viewModel = appViewModel { ServiceEntryDetailViewModel(it, route.entryId) },
                readOnly = route.readOnly,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onEdit = { vehicleId, entryId -> onEdit(vehicleId to entryId) },
                onDone = { navController.popBackStack() },
                onOpenPhoto = dropUnlessResumedWith { navController.navigate(PhotoViewerRoute(it)) },
            )
        }
        composable<FuelFormRoute> { entry ->
            val route = entry.toRoute<FuelFormRoute>()
            FuelFormScreen(
                viewModel =
                    appViewModelWithState { container, state ->
                        FuelFormViewModel(container, state, route.vehicleId, route.entryId)
                    },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.popBackStack() },
            )
        }
        composable<FuelDetailRoute> { entry ->
            val route = entry.toRoute<FuelDetailRoute>()
            val onEdit =
                dropUnlessResumedWith<Pair<Long, Long>> { (vehicleId, entryId) ->
                    navController.navigate(FuelFormRoute(vehicleId, entryId))
                }
            FuelDetailScreen(
                viewModel = appViewModel { FuelDetailViewModel(it, route.entryId) },
                readOnly = route.readOnly,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onEdit = { vehicleId, entryId -> onEdit(vehicleId to entryId) },
                onDone = { navController.popBackStack() },
                onOpenPhoto = dropUnlessResumedWith { navController.navigate(PhotoViewerRoute(it)) },
            )
        }
        composable<ExpenseFormRoute> { entry ->
            val route = entry.toRoute<ExpenseFormRoute>()
            ExpenseFormScreen(
                viewModel =
                    appViewModelWithState { container, state ->
                        ExpenseFormViewModel(container, state, route.vehicleId, route.entryId, route.copyOfId)
                    },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { expenseId ->
                    if (route.copyOfId == null) {
                        navController.popBackStack()
                    } else {
                        // A saved copy replaces the original's detail, so edit and back act on what was just made
                        navController.navigate(ExpenseDetailRoute(expenseId)) {
                            popUpTo<ExpenseDetailRoute> { inclusive = true }
                        }
                    }
                },
            )
        }
        composable<ExpenseDetailRoute> { entry ->
            val route = entry.toRoute<ExpenseDetailRoute>()
            val onEdit =
                dropUnlessResumedWith<Pair<Long, Long>> { (vehicleId, entryId) ->
                    navController.navigate(ExpenseFormRoute(vehicleId, entryId))
                }
            val onDuplicate =
                dropUnlessResumedWith<Pair<Long, Long>> { (vehicleId, entryId) ->
                    navController.navigate(ExpenseFormRoute(vehicleId, copyOfId = entryId))
                }
            ExpenseDetailScreen(
                viewModel = appViewModel { ExpenseDetailViewModel(it, route.entryId) },
                readOnly = route.readOnly,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onEdit = { vehicleId, entryId -> onEdit(vehicleId to entryId) },
                onDuplicate = { vehicleId, entryId -> onDuplicate(vehicleId to entryId) },
                onDone = { navController.popBackStack() },
                onOpenPhoto = dropUnlessResumedWith { navController.navigate(PhotoViewerRoute(it)) },
            )
        }
        composable<ArchivedHistoryRoute> { entry ->
            val route = entry.toRoute<ArchivedHistoryRoute>()
            ArchivedHistoryScreen(
                timelineViewModel = appViewModel { TimelineViewModel(it, route.vehicleId) },
                vehicleViewModel = appViewModel { ArchivedHistoryViewModel(it, route.vehicleId) },
                statsViewModel = appViewModel { StatsViewModel(it, route.vehicleId) },
                onBack = dropUnlessResumed { navController.popBackStack() },
                onOpenService =
                    dropUnlessResumedWith { entryId ->
                        navController.navigate(ServiceEntryDetailRoute(entryId, readOnly = true))
                    },
                onOpenFuel =
                    dropUnlessResumedWith { entryId ->
                        navController.navigate(FuelDetailRoute(entryId, readOnly = true))
                    },
                onOpenExpense =
                    dropUnlessResumedWith { entryId ->
                        navController.navigate(ExpenseDetailRoute(entryId, readOnly = true))
                    },
            )
        }
    }
}

/** The current vehicle's tabs, or the garage as first-run screen while the garage is empty. */
@Composable
private fun VehicleDestination(
    navController: NavController,
    openServiceOf: Long?,
    onServiceShow: () -> Unit,
) {
    val viewModel = appViewModel { VehicleViewModel(it) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        VehicleState.Loading -> {
            Box(Modifier.fillMaxSize())
        }

        VehicleState.NoVehicle -> {
            GarageScreen(
                viewModel = appViewModel { GarageViewModel(it) },
                onClose = null,
                onSelect = {},
                onAddVehicle = dropUnlessResumed { navController.navigate(AddVehicleRoute) },
                onOpenSettings = dropUnlessResumed { navController.navigate(SettingsRoute) },
                onOpenArchive = dropUnlessResumed { navController.navigate(ArchivedVehiclesRoute) },
            )
        }

        is VehicleState.Ready -> {
            val id = current.vehicle.id
            NotificationPermissionPrompt()
            VehicleScaffold(
                vehicle = current.vehicle,
                currentReading = current.currentReading,
                openService = openServiceOf == id,
                onServiceShow = onServiceShow,
                actions =
                    VehicleActions(
                        onOpenGarage = dropUnlessResumed { navController.navigate(GarageRoute) },
                        onEdit = dropUnlessResumed { navController.navigate(EditVehicleRoute(id)) },
                        onArchive = dropUnlessResumed { navController.navigate(ArchiveVehicleRoute(id)) },
                        onUpdateReading = dropUnlessResumed { navController.navigate(OdometerRoute(id)) },
                        onEditReading = dropUnlessResumedWith { navController.navigate(OdometerRoute(id, it)) },
                        onAddService = dropUnlessResumed { navController.navigate(ServiceEntryFormRoute(id)) },
                        onOpenService = dropUnlessResumedWith { navController.navigate(ServiceEntryDetailRoute(it)) },
                        onAddFuel = dropUnlessResumed { navController.navigate(FuelFormRoute(id)) },
                        onOpenFuel = dropUnlessResumedWith { navController.navigate(FuelDetailRoute(it)) },
                        onAddExpense = dropUnlessResumed { navController.navigate(ExpenseFormRoute(id)) },
                        onOpenExpense = dropUnlessResumedWith { navController.navigate(ExpenseDetailRoute(it)) },
                        onAddTask = dropUnlessResumed { navController.navigate(TaskFormRoute(id)) },
                        onEditTask = dropUnlessResumedWith { navController.navigate(TaskFormRoute(id, it)) },
                    ),
            )
        }
    }
}

/** Like [dropUnlessResumed], for a callback that takes a value such as an entry id. */
@Composable
private fun <T> dropUnlessResumedWith(block: (T) -> Unit): (T) -> Unit {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return { value -> if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) block(value) }
}

/** Back to the vehicle tabs, dropping everything opened on top of them. */
private fun NavController.backToVehicle() {
    popBackStack<VehicleRoute>(inclusive = false)
}
