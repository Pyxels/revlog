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
