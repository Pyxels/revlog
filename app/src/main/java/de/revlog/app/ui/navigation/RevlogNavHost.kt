package de.revlog.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import de.revlog.app.ui.garage.GarageScreen
import de.revlog.app.ui.settings.SettingsScreen
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.VehicleScaffold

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
            VehicleScaffold(onOpenGarage = dropUnlessResumed { navController.navigate(GarageRoute) })
        }
        composable<GarageRoute> {
            GarageScreen(
                onClose = dropUnlessResumed { navController.popBackStack() },
                onOpenSettings = dropUnlessResumed { navController.navigate(SettingsRoute) },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = dropUnlessResumed { navController.popBackStack() })
        }
    }
}
