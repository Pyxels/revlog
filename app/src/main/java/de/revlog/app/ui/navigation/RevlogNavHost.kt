package de.revlog.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import de.revlog.app.ui.appViewModel
import de.revlog.app.ui.archive.ArchiveVehicleScreen
import de.revlog.app.ui.archive.ArchiveVehicleViewModel
import de.revlog.app.ui.archive.ArchivedVehiclesScreen
import de.revlog.app.ui.archive.ArchivedVehiclesViewModel
import de.revlog.app.ui.garage.GarageScreen
import de.revlog.app.ui.garage.GarageViewModel
import de.revlog.app.ui.odometer.OdometerFormScreen
import de.revlog.app.ui.odometer.OdometerFormViewModel
import de.revlog.app.ui.settings.SettingsScreen
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.VehicleScaffold
import de.revlog.app.ui.vehicle.VehicleState
import de.revlog.app.ui.vehicle.VehicleViewModel
import de.revlog.app.ui.vehicleform.VehicleFormScreen
import de.revlog.app.ui.vehicleform.VehicleFormViewModel

/**
 * Top-level destinations. The vehicle tabs live in a nested host inside [VehicleScaffold].
 * Callbacks only act while their destination is resumed, so a double tap navigates once.
 */
@Composable
fun RevlogNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = VehicleRoute,
        modifier = modifier.background(RevlogTheme.colors.ground),
    ) {
        composable<VehicleRoute> {
            VehicleDestination(navController)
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
        composable<SettingsRoute> {
            SettingsScreen(onBack = dropUnlessResumed { navController.popBackStack() })
        }
        composable<ArchivedVehiclesRoute> {
            ArchivedVehiclesScreen(
                viewModel = appViewModel { ArchivedVehiclesViewModel(it) },
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<AddVehicleRoute> {
            VehicleFormScreen(
                viewModel = appViewModel { VehicleFormViewModel(it, vehicleId = null) },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.backToVehicle() },
            )
        }
        composable<EditVehicleRoute> { entry ->
            val route = entry.toRoute<EditVehicleRoute>()
            VehicleFormScreen(
                viewModel = appViewModel { VehicleFormViewModel(it, route.vehicleId) },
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
                viewModel = appViewModel { OdometerFormViewModel(it, route.vehicleId) },
                onClose = dropUnlessResumed { navController.popBackStack() },
                onDone = { navController.popBackStack() },
            )
        }
    }
}

/** The current vehicle's tabs, or the garage as first-run screen while the garage is empty. */
@Composable
private fun VehicleDestination(navController: NavController) {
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
            VehicleScaffold(
                vehicle = current.vehicle,
                currentReading = current.currentReading,
                onOpenGarage = dropUnlessResumed { navController.navigate(GarageRoute) },
                onEdit = dropUnlessResumed { navController.navigate(EditVehicleRoute(id)) },
                onArchive = dropUnlessResumed { navController.navigate(ArchiveVehicleRoute(id)) },
                onUpdateReading = dropUnlessResumed { navController.navigate(OdometerRoute(id)) },
            )
        }
    }
}

/** Back to the vehicle tabs, dropping everything opened on top of them. */
private fun NavController.backToVehicle() {
    popBackStack<VehicleRoute>(inclusive = false)
}
