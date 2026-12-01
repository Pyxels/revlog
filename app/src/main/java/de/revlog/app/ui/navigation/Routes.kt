package de.revlog.app.ui.navigation

import kotlinx.serialization.Serializable

/** The vehicle with its five tabs; the app opens here. */
@Serializable
data object VehicleRoute

/** The vehicle switcher. */
@Serializable
data object GarageRoute

@Serializable
data object SettingsRoute

@Serializable
data object OverviewRoute

@Serializable
data object TimelineRoute

@Serializable
data object ServiceRoute

@Serializable
data object StatsRoute

@Serializable
data object RidesRoute

@Serializable
data object ArchivedVehiclesRoute

@Serializable
data object AddVehicleRoute

@Serializable
data class EditVehicleRoute(
    val vehicleId: Long,
)

@Serializable
data class ArchiveVehicleRoute(
    val vehicleId: Long,
)

/** The quick odometer update. */
@Serializable
data class OdometerRoute(
    val vehicleId: Long,
)
