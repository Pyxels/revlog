package de.revlog.app.ride

import java.time.Duration
import kotlin.math.cos
import kotlin.math.hypot

/** Points closer than this to the simplified line are dropped. */
const val SIMPLIFY_TOLERANCE_METRES = 5.0

/** The stored track keeps at least one point per this much time of a segment, for speed and elevation over time. */
val TRACK_TIME_FLOOR: Duration = Duration.ofSeconds(5)

/**
 * The track to store: per segment Ramer-Douglas-Peucker on a local flat projection, so points on straights are
 * dropped and corners kept. Inaccurate fixes are dropped as for the stats. The first and last point of each segment
 * (start, stop and the pause boundaries) are always kept. With [timeFloor], also the first point of every
 * [timeFloor] stretch of the segment (counted from its first point), so the stored track still shows speed and
 * elevation over time on long straights.
 */
fun simplifyTrack(
    track: Track,
    toleranceMetres: Double = SIMPLIFY_TOLERANCE_METRES,
    timeFloor: Duration? = null,
): Track =
    usable(track).map { points ->
        val keep = rdpKeep(points, toleranceMetres)
        if (timeFloor != null) keepTimeFloor(points, timeFloor, keep)
        points.filterIndexed { i, _ -> keep[i] }
    }

/** Marks in [keep] the first point of every [floor] stretch of [points], counted from the first point's time. */
internal fun keepTimeFloor(
    points: List<GpsPoint>,
    floor: Duration,
    keep: BooleanArray,
) {
    val first = points.firstOrNull()?.time ?: return
    val millis = floor.toMillis().coerceAtLeast(1)
    var lastStretch: Long? = null
    points.forEachIndexed { i, point ->
        val stretch = Math.floorDiv(Duration.between(first, point.time).toMillis(), millis)
        if (stretch != lastStretch) {
            keep[i] = true
            lastStretch = stretch
        }
    }
}

/** Which points Ramer-Douglas-Peucker keeps at [tolerance]; always the first and the last. */
private fun rdpKeep(
    points: List<GpsPoint>,
    tolerance: Double,
): BooleanArray {
    if (points.size <= 2) return BooleanArray(points.size) { true }
    // Equirectangular projection around the first point, in metres; exact enough over a ride
    val origin = points.first()
    val metresPerDegree = Math.toRadians(1.0) * EARTH_RADIUS_METRES
    val lonScale = cos(Math.toRadians(origin.lat))
    val xs = DoubleArray(points.size) { (points[it].lon - origin.lon) * metresPerDegree * lonScale }
    val ys = DoubleArray(points.size) { (points[it].lat - origin.lat) * metresPerDegree }
    return rdpKeep(xs, ys, tolerance)
}

/**
 * A line of x and y pairs ([xy]) simplified by Ramer-Douglas-Peucker at [tolerance], in the units of the line; its
 * first and last point always kept. For coarser drawings of an already stored track, e.g. a zoomed-out ride map.
 */
fun simplifyLine(
    xy: FloatArray,
    tolerance: Double,
): FloatArray {
    val count = xy.size / 2
    if (count <= 2 || tolerance <= 0) return xy
    val xs = DoubleArray(count) { xy[2 * it].toDouble() }
    val ys = DoubleArray(count) { xy[2 * it + 1].toDouble() }
    val keep = rdpKeep(xs, ys, tolerance)
    val kept = FloatArray(2 * keep.count { it })
    var at = 0
    for (i in 0 until count) {
        if (!keep[i]) continue
        kept[at++] = xy[2 * i]
        kept[at++] = xy[2 * i + 1]
    }
    return kept
}

/** Which points of the line [xs], [ys] Ramer-Douglas-Peucker keeps at [tolerance]; always the first and the last. */
private fun rdpKeep(
    xs: DoubleArray,
    ys: DoubleArray,
    tolerance: Double,
): BooleanArray {
    val size = xs.size
    val keep = BooleanArray(size)
    if (size <= 2) return keep.also { it.fill(true) }
    keep[0] = true
    keep[size - 1] = true
    // Explicit stack instead of recursion: an hour of 1 Hz points could otherwise go thousands of calls deep
    val ranges = ArrayDeque<Pair<Int, Int>>()
    ranges.addLast(0 to size - 1)
    while (ranges.isNotEmpty()) {
        val (first, last) = ranges.removeLast()
        var farthest = -1
        var farthestDistance = tolerance
        for (i in first + 1 until last) {
            val d = distanceToSegment(xs[i], ys[i], xs[first], ys[first], xs[last], ys[last])
            if (d > farthestDistance) {
                farthest = i
                farthestDistance = d
            }
        }
        if (farthest >= 0) {
            keep[farthest] = true
            ranges.addLast(first to farthest)
            ranges.addLast(farthest to last)
        }
    }
    return keep
}

/** Distance of point p to the segment a-b, so a track that doubles back on itself keeps its turning point. */
internal fun distanceToSegment(
    px: Double,
    py: Double,
    ax: Double,
    ay: Double,
    bx: Double,
    by: Double,
): Double {
    val dx = bx - ax
    val dy = by - ay
    val lengthSquared = dx * dx + dy * dy
    val t = if (lengthSquared == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0.0, 1.0)
    return hypot(px - (ax + t * dx), py - (ay + t * dy))
}
