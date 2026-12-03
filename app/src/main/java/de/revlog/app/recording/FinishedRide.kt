package de.revlog.app.recording

import de.revlog.app.data.ParkedSpot
import de.revlog.app.data.Ride
import de.revlog.app.ride.GpsPoint
import de.revlog.app.ride.Track
import de.revlog.app.ride.lastAccurateFix
import de.revlog.app.ride.rideStats
import de.revlog.app.ride.storedTrack
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** An automatic ride shorter than this is discarded instead of saved. */
const val MIN_AUTOMATIC_RIDE_METRES = 300.0

/** Whether an automatic ride of [distanceMetres] is saved after its device left; shorter ones are discarded. */
fun keepsAutomaticRide(distanceMetres: Double): Boolean = distanceMetres >= MIN_AUTOMATIC_RIDE_METRES

/** A stopped recording as the ride it saves: the ride without id, its stored (simplified) track and its last fix. */
class FinishedRide(
    val ride: Ride,
    val track: Track,
    /** The last accurate fix, the parked spot a save may store; null without one. */
    val endFix: GpsPoint?,
)

/**
 * The ride a recording of [vehicleId] saves, from its [raw] fixes: stats from the full data, the track simplified.
 * [fallbackStart] dates a recording without a fix.
 */
fun finishedRide(
    vehicleId: Long,
    raw: Track,
    afterAutoPause: Set<Int>,
    fallbackStart: Instant,
    automatic: Boolean,
    title: String?,
    notes: String?,
    zone: ZoneId = ZoneId.systemDefault(),
): FinishedRide {
    val computed = rideStats(raw, afterAutoPause)
    val points = raw.flatten()
    val start = points.minOfOrNull { it.time } ?: fallbackStart
    val end = points.maxOfOrNull { it.time } ?: start
    val duration = Duration.between(start, end).seconds.coerceAtLeast(0)
    val ride =
        Ride(
            vehicleId = vehicleId,
            date = start.atZone(zone).toLocalDate(),
            manual = false,
            automatic = automatic,
            distanceMetres = computed.distanceMetres.roundToLong(),
            startedAt = start,
            endedAt = end,
            durationSeconds = duration,
            movingSeconds = computed.movingTime.seconds.coerceIn(0, duration),
            averageSpeedMps = computed.averageSpeedMps?.takeIf { it.isFinite() },
            maxSpeedMps = computed.maxSpeedMps?.takeIf { it.isFinite() && it >= 0 },
            elevationGainMetres = computed.elevationGainMetres.takeIf { it.isFinite() }?.roundToInt(),
            title = title,
            notes = notes,
        )
    return FinishedRide(ride, storedTrack(raw), lastAccurateFix(raw))
}

/** [fix] as the parked spot of [vehicleId]; the ride's save fills in its id. */
fun parkedSpotOf(
    vehicleId: Long,
    fix: GpsPoint,
): ParkedSpot =
    ParkedSpot(vehicleId = vehicleId, lat = fix.lat, lon = fix.lon, accuracyMetres = fix.accuracy, parkedAt = fix.time)
