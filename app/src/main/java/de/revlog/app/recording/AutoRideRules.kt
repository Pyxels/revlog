package de.revlog.app.recording

import de.revlog.app.data.RideTrigger
import java.time.Duration
import java.time.Instant

/** How long an automatic ride waits for its device after a disconnect before it is saved. */
val AUTO_SAVE_DELAY: Duration = Duration.ofMinutes(2)

/** What a connect of a paired device does. */
sealed interface ConnectAction {
    /** Not for automatic rides (switched off, device off, no vehicle in the garage), or its ride already records. */
    data object Ignore : ConnectAction

    /** Something on the checklist is missing: nothing starts, a notification leads to the checklist. */
    data object ChecklistMissing : ConnectAction

    /** Another recording runs or waits to be saved: nothing starts, a notification leads to it. */
    data object Busy : ConnectAction

    /** The device's own paused recording (after a disconnect or the app being closed) continues. */
    data object Resume : ConnectAction

    data class Start(
        val vehicleId: Long,
    ) : ConnectAction
}

/**
 * What connecting the device [address] does: with automatic rides [enabled] and the device switched on ([trigger]),
 * a recording starts for its vehicle ([resolveVehicle]) unless the [checklistComplete] fails or a recording ([ride])
 * exists; the device's own paused recording resumes.
 */
fun connectAction(
    address: String,
    enabled: Boolean,
    trigger: RideTrigger?,
    checklistComplete: Boolean,
    ride: LiveRide?,
    activeVehicleIds: List<Long>,
    lastVehicleId: Long?,
): ConnectAction {
    if (!enabled || trigger == null) return ConnectAction.Ignore
    if (!checklistComplete) return ConnectAction.ChecklistMissing
    if (ride != null) {
        return when {
            ride.device != address || ride.status == RideStatus.Stopped -> ConnectAction.Busy
            ride.status == RideStatus.Paused -> ConnectAction.Resume
            else -> ConnectAction.Ignore
        }
    }
    val vehicleId = resolveVehicle(trigger.vehicleId, activeVehicleIds, lastVehicleId) ?: return ConnectAction.Ignore
    return ConnectAction.Start(vehicleId)
}

/**
 * The vehicle an automatic ride records for: the device's own [vehicleId] while it is in the garage
 * ([activeVehicleIds], in garage order), else the last used vehicle, else the first in the garage; null with an
 * empty garage.
 */
fun resolveVehicle(
    vehicleId: Long?,
    activeVehicleIds: List<Long>,
    lastVehicleId: Long?,
): Long? =
    vehicleId?.takeIf { it in activeVehicleIds }
        ?: lastVehicleId?.takeIf { it in activeVehicleIds }
        ?: activeVehicleIds.firstOrNull()

/** What a disconnect of a paired device does. */
enum class DisconnectAction {
    /** Not the device of the recording, or none records. */
    Ignore,

    /** Stop listening and wait [AUTO_SAVE_DELAY] for the device to come back. */
    Wait,

    /** The recording was cut off by the app being closed, so nothing listens: save it at once. */
    Save,
}

/** What disconnecting the device [address] does to the recording [ride]. */
fun disconnectAction(
    address: String,
    ride: LiveRide?,
): DisconnectAction =
    when {
        ride == null || ride.device != address || ride.status == RideStatus.Stopped -> DisconnectAction.Ignore

        // Already waiting (also when cut off during the wait): the wait runs out by itself
        ride.disconnectedAt != null -> DisconnectAction.Ignore

        ride.interrupted -> DisconnectAction.Save

        else -> DisconnectAction.Wait
    }

/**
 * When the wait of [ride] for its device began, if that wait is over at [now] (also when the app was closed during
 * it): the ride is due to be saved, and a connect no longer resumes it. Null otherwise.
 */
fun expiredWait(
    ride: LiveRide?,
    now: Instant,
): Instant? {
    val at = ride?.disconnectedAt ?: return null
    if (ride.status == RideStatus.Stopped || ride.saving) return null
    return at.takeIf { Duration.between(it, now) >= AUTO_SAVE_DELAY }
}
