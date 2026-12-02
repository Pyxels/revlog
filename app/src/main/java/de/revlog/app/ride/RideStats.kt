package de.revlog.app.ride

import java.time.Duration
import java.time.Instant
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A recorded GPS fix. [speed] in m/s, [accuracy] (horizontal) and [verticalAccuracy] in metres as reported by the
 * receiver.
 */
data class GpsPoint(
    val time: Instant,
    val lat: Double,
    val lon: Double,
    val elevation: Double? = null,
    val speed: Double? = null,
    val accuracy: Double? = null,
    val verticalAccuracy: Double? = null,
)

/**
 * A recorded ride is a list of segments, each an uninterrupted stretch of points in time order. Recording starts a
 * new segment after every pause (manual or auto); points while paused are not recorded. The stats measure across the
 * gap before a segment only when it began after an auto-pause (see [rideStats]).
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

/** Smoothed elevation changes smaller than this against the last turning point are noise. */
const val ELEVATION_THRESHOLD_METRES = 8.0

/** Fixes with a worse vertical accuracy are left out of the smoothed elevation. */
const val MAX_VERTICAL_ACCURACY_METRES = 25.0

/** The median that takes out elevation spikes runs over the fixes within this much time on either side. */
val ELEVATION_MEDIAN_HALF_WINDOW: Duration = Duration.ofSeconds(5)

/** The mean that evens out elevation jitter runs over the medians within this much time on either side. */
val ELEVATION_MEAN_HALF_WINDOW: Duration = Duration.ofSeconds(15)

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
 * neither adds time nor GPS jitter distance. A segment whose index in [track] is in [afterAutoPause] began after an
 * auto-pause: the straight line from the last point before it to its first point adds distance (crawling in a jam),
 * but no moving time. Max speed is the highest median over a sliding window of [SPEED_WINDOW] speed values, so a
 * single or double spike does not count. Elevation gain uses a hysteresis of [ELEVATION_THRESHOLD_METRES] on the
 * [smoothElevations] of each segment. Duration runs from the first to the last raw fix, inaccurate ones included,
 * since the first fix marks the moment recording started.
 */
fun rideStats(
    track: Track,
    afterAutoPause: Set<Int> = emptySet(),
): RideStats {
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
    var last: GpsPoint? = null
    track.forEachIndexed { index, raw ->
        val segment = usableSegment(raw)
        if (segment.isEmpty()) return@forEachIndexed
        val before = last
        if (before != null && index in afterAutoPause) distance += haversineMetres(before, segment.first())
        last = segment.last()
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
        gain += elevationGain(smoothElevations(segment).filterNotNull())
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
internal fun usable(track: Track): Track = track.map(::usableSegment).filter { it.isNotEmpty() }

private fun usableSegment(segment: List<GpsPoint>): List<GpsPoint> =
    segment.filter { (it.accuracy ?: 0.0) <= MAX_ACCURACY_METRES }

/** The last fix of [track] within [MAX_ACCURACY_METRES], in recording order: where the ride ended. */
fun lastAccurateFix(track: Track): GpsPoint? = usable(track).lastOrNull()?.lastOrNull()

/** [usable] with every elevation replaced by its smoothed one, see [smoothElevations]. */
fun smoothedTrack(track: Track): Track =
    usable(track).map { segment ->
        segment.zip(smoothElevations(segment)) { point, elevation -> point.copy(elevation = elevation) }
    }

/**
 * The smoothed elevation at each point of one [segment] in time order, since GPS elevation jumps by several metres
 * from fix to fix. Fixes without elevation, with one outside [ElevationRange] or a vertical accuracy worse than
 * [MAX_VERTICAL_ACCURACY_METRES] give none. First the median of the given elevations within
 * [ELEVATION_MEDIAN_HALF_WINDOW] of a point takes out spikes, then the mean of those medians within
 * [ELEVATION_MEAN_HALF_WINDOW] evens out the jitter. Null where no elevation is given that close.
 */
fun smoothElevations(segment: List<GpsPoint>): List<Double?> {
    val given =
        segment.map { point ->
            point.elevation?.takeIf {
                it in ElevationRange && (point.verticalAccuracy ?: 0.0) <= MAX_VERTICAL_ACCURACY_METRES
            }
        }
    val medians = segment.indices.map { i -> around(segment, i, ELEVATION_MEDIAN_HALF_WINDOW, given)?.median() }
    return segment.indices.map { i -> around(segment, i, ELEVATION_MEAN_HALF_WINDOW, medians)?.average() }
}

/**
 * The known [values] of the points of [segment] within [half] of point [i]'s time; null when there are none. Also
 * capped at twice the points one fix per second gives on either side, so fixes with repeated times cannot make the
 * windows grow with the whole segment.
 */
private fun around(
    segment: List<GpsPoint>,
    i: Int,
    half: Duration,
    values: List<Double?>,
): List<Double>? {
    val time = segment[i].time
    val from = time.minus(half)
    val to = time.plus(half)
    val maxSteps = 2 * half.seconds.toInt()
    var first = i
    while (first > 0 && i - first < maxSteps && segment[first - 1].time >= from) first--
    var last = i
    while (last < segment.lastIndex && last - i < maxSteps && segment[last + 1].time <= to) last++
    return (first..last).mapNotNull { values[it] }.takeIf { it.isNotEmpty() }
}

/** The median; the mean of the two middle values for an even count. */
private fun List<Double>.median(): Double {
    val sorted = sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}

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
