package de.revlog.app.ride

import kotlin.math.cos
import kotlin.math.hypot

/** Points closer than this to the simplified line are dropped. */
const val SIMPLIFY_TOLERANCE_METRES = 5.0

/**
 * The track to store: per segment Ramer-Douglas-Peucker on a local flat projection, so points on straights are
 * dropped and corners kept. Inaccurate fixes are dropped as for the stats. The first and last point of each segment
 * (start, stop and the pause boundaries) are always kept.
 */
fun simplifyTrack(
    track: Track,
    toleranceMetres: Double = SIMPLIFY_TOLERANCE_METRES,
): Track = usable(track).map { simplify(it, toleranceMetres) }

private fun simplify(
    points: List<GpsPoint>,
    tolerance: Double,
): List<GpsPoint> {
    if (points.size <= 2) return points
    // Equirectangular projection around the first point, in metres; exact enough over a ride
    val origin = points.first()
    val metresPerDegree = Math.toRadians(1.0) * EARTH_RADIUS_METRES
    val lonScale = cos(Math.toRadians(origin.lat))
    val xs = DoubleArray(points.size) { (points[it].lon - origin.lon) * metresPerDegree * lonScale }
    val ys = DoubleArray(points.size) { (points[it].lat - origin.lat) * metresPerDegree }

    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.lastIndex] = true
    // Explicit stack instead of recursion: an hour of 1 Hz points could otherwise go thousands of calls deep
    val ranges = ArrayDeque<Pair<Int, Int>>()
    ranges.addLast(0 to points.lastIndex)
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
    return points.filterIndexed { i, _ -> keep[i] }
}

/** Distance of point p to the segment a-b, so a track that doubles back on itself keeps its turning point. */
private fun distanceToSegment(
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
