package de.revlog.app.ride

import java.time.Duration
import java.time.Instant
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A recorded GPS fix. [speed] in m/s and [accuracy] (horizontal) in metres as reported by the receiver. */
data class GpsPoint(
    val time: Instant,
    val lat: Double,
    val lon: Double,
    val elevation: Double? = null,
    val speed: Double? = null,
    val accuracy: Double? = null,
)

/**
 * A recorded ride is a list of segments, each an uninterrupted stretch of points in time order. Recording starts a
 * new segment after every pause (manual or auto); points while paused are not recorded. Nothing is measured across
 * the gap between two segments.
 */
typealias Track = List<List<GpsPoint>>

data class RideStats(
    val distanceMetres: Double,
    /** From the first to the last recorded point, pauses included. */
    val duration: Duration,
    val movingTime: Duration,
    /** Distance over moving time, m/s; null without moving time. */
    val averageSpeedMps: Double?,
    /** m/s; null without any speed. */
    val maxSpeedMps: Double?,
    val elevationGainMetres: Double,
)

/** Slower than this counts as standing still. */
const val MOVING_SPEED_MPS = 1.0

/** Fixes with a worse horizontal accuracy are ignored for stats and the stored track. */
const val MAX_ACCURACY_METRES = 30.0

/** Elevation changes smaller than this against the last turning point are noise. */
const val ELEVATION_THRESHOLD_METRES = 5.0

/** Number of speed values in the median window of the max speed. */
internal const val SPEED_WINDOW = 5

internal const val EARTH_RADIUS_METRES = 6_371_000.0

/** Great circle distance between two points in metres. */
fun haversineMetres(
    a: GpsPoint,
    b: GpsPoint,
): Double {
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lon - a.lon)
    val sinLat = sin(dLat / 2)
    val sinLon = sin(dLon / 2)
    val h = sinLat * sinLat + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sinLon * sinLon
    return 2 * EARTH_RADIUS_METRES * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

/**
 * Stats of a recorded [track], computed from the full data. Fixes worse than [MAX_ACCURACY_METRES] are dropped
 * first. Within a segment, a step between two points is moving when the speed at its end (reported, else derived
 * from the step) is at least [MOVING_SPEED_MPS]; only moving steps add distance and moving time, so standing still
 * neither adds time nor GPS jitter distance. Max speed is the highest median over a sliding window of
 * [SPEED_WINDOW] speed values, so a single or double spike does not count. Elevation gain uses a hysteresis of
 * [ELEVATION_THRESHOLD_METRES] per segment. Duration runs from the first to the last raw fix, inaccurate ones
 * included, since the first fix marks the moment recording started.
 */
fun rideStats(track: Track): RideStats {
    val recorded = track.filter { it.isNotEmpty() }
    val duration =
        if (recorded.isEmpty()) {
            Duration.ZERO
        } else {
            Duration.between(recorded.first().first().time, recorded.last().last().time)
        }

    var distance = 0.0
    var movingMillis = 0L
    var maxSpeed: Double? = null
    var gain = 0.0
    for (segment in usable(track)) {
        val speeds = mutableListOf<Double>()
        segment.firstOrNull()?.speed?.let { speeds += it }
        for ((a, b) in segment.zipWithNext()) {
            val millis = Duration.between(a.time, b.time).toMillis()
            if (millis <= 0) continue
            val metres = haversineMetres(a, b)
            val speed = b.speed ?: (metres * 1000 / millis)
            speeds += speed
            if (speed >= MOVING_SPEED_MPS) {
                distance += metres
                movingMillis += millis
            }
        }
        medianMax(speeds)?.let { maxSpeed = maxOf(maxSpeed ?: it, it) }
        gain += elevationGain(segment.mapNotNull { it.elevation })
    }

    val movingTime = Duration.ofMillis(movingMillis)
    return RideStats(
        distanceMetres = distance,
        duration = duration,
        movingTime = movingTime,
        averageSpeedMps = if (movingMillis > 0) distance * 1000 / movingMillis else null,
        maxSpeedMps = maxSpeed,
        elevationGainMetres = gain,
    )
}

/** The segments with inaccurate fixes dropped, empty segments removed. */
internal fun usable(track: Track): Track =
    track
        .map { segment -> segment.filter { (it.accuracy ?: 0.0) <= MAX_ACCURACY_METRES } }
        .filter { it.isNotEmpty() }

/** Highest median over a sliding window; a series shorter than the window gives its lower median. */
private fun medianMax(speeds: List<Double>): Double? =
    if (speeds.isEmpty()) {
        null
    } else {
        speeds.windowed(minOf(SPEED_WINDOW, speeds.size)).maxOf { window -> window.sorted()[(window.size - 1) / 2] }
    }

/**
 * Total climb of an elevation series. Until the first move of at least the threshold the direction is unknown, and
 * that move counts from the lowest (or highest) point so far. After that, a change in direction only counts once it
 * exceeds the threshold against the last turning point; while climbing every new high adds to the gain, while
 * descending every new low becomes the reference.
 */
internal fun elevationGain(
    elevations: List<Double>,
    threshold: Double = ELEVATION_THRESHOLD_METRES,
): Double {
    var gain = 0.0
    val first = elevations.firstOrNull() ?: return 0.0
    // Turning point once the direction is known; lowest and highest point while it is not
    var reference = first
    var low = first
    var high = first
    // 1 climbing, -1 descending, 0 not yet known
    var direction = 0
    for (elevation in elevations) {
        when {
            direction == 0 && elevation - low >= threshold -> {
                gain += elevation - low
                reference = elevation
                direction = 1
            }

            direction == 0 && high - elevation >= threshold -> {
                reference = elevation
                direction = -1
            }

            direction == 0 -> {
                low = minOf(low, elevation)
                high = maxOf(high, elevation)
            }

            direction == 1 && elevation > reference -> {
                gain += elevation - reference
                reference = elevation
            }

            direction == -1 && elevation < reference -> {
                reference = elevation
            }

            direction == 1 && reference - elevation >= threshold -> {
                reference = elevation
                direction = -1
            }

            direction == -1 && elevation - reference >= threshold -> {
                gain += elevation - reference
                reference = elevation
                direction = 1
            }
        }
    }
    return gain
}
