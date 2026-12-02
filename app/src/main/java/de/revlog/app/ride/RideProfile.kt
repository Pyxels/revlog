package de.revlog.app.ride

import de.revlog.app.chart.ValueRange
import de.revlog.app.chart.valueRange
import java.time.Duration

/**
 * One value per track point, NaN where it is unknown, the range a graph of it shows and the lowest and highest
 * known value.
 */
class GraphSeries(
    val values: DoubleArray,
    val range: ValueRange,
    val lowest: Double,
    val highest: Double,
)

/**
 * A ride's graphs against distance. Every array has one entry per point of the track's non-empty segments in
 * order, so an index names the same point on the track drawing and in both graphs.
 */
class RideProfile(
    /** Metres from the start, never decreasing. */
    val distance: DoubleArray,
    /** Index of the first point of each segment; a graph line breaks before each of them (a pause). */
    val segmentStarts: IntArray,
    /** m/s; null when the ride has fewer than two known speeds. */
    val speed: GraphSeries?,
    /** Metres as stored (smoothed on save); null when the ride has fewer than two known elevations. */
    val elevation: GraphSeries?,
) {
    val size: Int get() = distance.size
    val totalMetres: Double get() = distance.last()

    /** Whether a line runs from point [index] - 1 to [index]: both in the same segment. */
    fun connects(index: Int): Boolean = index > 0 && segmentStarts.binarySearch(index) < 0
}

/** The narrowest speed range a graph shows, m/s (10 km/h); speed graphs start at 0. */
const val SPEED_GRAPH_MIN_SPAN = 10 / 3.6

/** The narrowest elevation range a graph shows, metres, so a flat ride does not look hilly. */
const val ELEVATION_GRAPH_MIN_SPAN = 20.0

/**
 * The graphs of [track]. Distance adds up the steps within each segment plus the straight line across each pause,
 * so the axis matches the drawn track. Speed is the receiver's where stored, else derived from the step that ends
 * at the point (a segment's first point takes its first step); a step without elapsed time leaves it unknown.
 * Elevation is shown as stored: a recorded ride stores the smoothed elevations its gain was counted from (see
 * [storedTrack]), so the profile matches the gain. Null when the track has no point or no distance.
 */
fun rideProfile(track: Track): RideProfile? {
    val segments = track.filter { it.isNotEmpty() }
    val count = segments.sumOf { it.size }
    if (count == 0) return null
    val distance = DoubleArray(count)
    val speed = DoubleArray(count) { Double.NaN }
    val elevation = DoubleArray(count) { Double.NaN }
    val starts = IntArray(segments.size)
    var index = 0
    var total = 0.0
    var previous: GpsPoint? = null
    segments.forEachIndexed { s, segment ->
        starts[s] = index
        segment.forEachIndexed { i, point ->
            previous?.let { total += haversineMetres(it, point) }
            distance[index] = total
            speed[index] =
                point.speed ?: when {
                    i > 0 -> stepSpeed(segment[i - 1], point)
                    segment.size > 1 -> stepSpeed(point, segment[1])
                    else -> Double.NaN
                }
            elevation[index] = point.elevation ?: Double.NaN
            previous = point
            index++
        }
    }
    if (total <= 0) return null
    return RideProfile(
        distance = distance,
        segmentStarts = starts,
        speed = graphSeries(speed, valueRange(speed, SPEED_GRAPH_MIN_SPAN, fromZero = true)),
        elevation = graphSeries(elevation, valueRange(elevation, ELEVATION_GRAPH_MIN_SPAN)),
    )
}

private fun graphSeries(
    values: DoubleArray,
    range: ValueRange?,
): GraphSeries? {
    val known = values.filter { it.isFinite() }
    if (range == null || known.size < 2) return null
    return GraphSeries(values, range, known.min(), known.max())
}

/** m/s from [a] to [b]; NaN when no time passed between them. */
private fun stepSpeed(
    a: GpsPoint,
    b: GpsPoint,
): Double {
    val millis = Duration.between(a.time, b.time).toMillis()
    return if (millis > 0) haversineMetres(a, b) * 1000 / millis else Double.NaN
}
