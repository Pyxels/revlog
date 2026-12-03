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

/** The quick odometer update, or editing a manual reading ([readingId]). */
@Serializable
data class OdometerRoute(
    val vehicleId: Long,
    val readingId: Long? = null,
)

/** Adding a service task, or editing one ([taskId]). */
@Serializable
data class TaskFormRoute(
    val vehicleId: Long,
    val taskId: Long? = null,
)

/** Logging a service, or editing an entry ([entryId]). */
@Serializable
data class ServiceEntryFormRoute(
    val vehicleId: Long,
    val entryId: Long? = null,
)

/** A service entry; [readOnly] for an archived vehicle. */
@Serializable
data class ServiceEntryDetailRoute(
    val entryId: Long,
    val readOnly: Boolean = false,
)

/** Logging a fill-up, or editing one ([entryId]). */
@Serializable
data class FuelFormRoute(
    val vehicleId: Long,
    val entryId: Long? = null,
)

/** A fill-up; [readOnly] for an archived vehicle. */
@Serializable
data class FuelDetailRoute(
    val entryId: Long,
    val readOnly: Boolean = false,
)

/**
 * Logging an expense, editing one ([entryId]), or logging a copy of one ([copyOfId]) dated today.
 */
@Serializable
data class ExpenseFormRoute(
    val vehicleId: Long,
    val entryId: Long? = null,
    val copyOfId: Long? = null,
)

/** An expense; [readOnly] for an archived vehicle. */
@Serializable
data class ExpenseDetailRoute(
    val entryId: Long,
    val readOnly: Boolean = false,
)

/** A photo attachment, full screen; [file] is its name in the attachment directory. */
@Serializable
data class PhotoViewerRoute(
    val file: String,
)

/** The read-only timeline of an archived vehicle. */
@Serializable
data class ArchivedHistoryRoute(
    val vehicleId: Long,
)

/** The ride being recorded, full screen. */
@Serializable
data object RideLiveRoute

/** Saving the stopped recording: title, note, odometer. */
@Serializable
data object RideFinishRoute

/** Adding a manual ride ([rideId] null), or editing a ride. */
@Serializable
data class RideFormRoute(
    val vehicleId: Long,
    val rideId: Long? = null,
    val manual: Boolean = true,
)

/** A ride; [readOnly] for an archived vehicle. */
@Serializable
data class RideDetailRoute(
    val rideId: Long,
    val readOnly: Boolean = false,
)

/** Settings, Feedback, Reports: the list of feedback reports. */
@Serializable
data object FeedbackReportsRoute

/** One feedback report, by its id (the name of its folder). */
@Serializable
data class FeedbackReportRoute(
    val id: String,
)

/** Settings, About: the app's version and every version's notes. */
@Serializable
data object AboutRoute

/** Settings, Automatic rides: the switch, the checklist and the paired devices. */
@Serializable
data object AutoRidesRoute

/** Where a tapped notification of an automatic ride leads. */
sealed interface AppLink {
    /** A ride, [readOnly] for an archived vehicle; with [editVehicleId] its edit opens on top ("Add odometer"). */
    data class Ride(
        val rideId: Long,
        val readOnly: Boolean,
        val editVehicleId: Long? = null,
    ) : AppLink

    /** Settings, Automatic rides, where the checklist is. */
    data object AutoRides : AppLink
}
