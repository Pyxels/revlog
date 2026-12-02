package de.revlog.app.ride

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The track point a touch at [x], [y] snaps to, from the drawn points [xy] (x and y pairs, all segments in order).
 * Without a [previous] index it is the nearest point. While scrubbing, every point within [tolerance] of the nearest
 * distance is a candidate; the candidates form runs of consecutive indices (stretches of the ride under the
 * finger), and the run closest along the ride to [previous] wins, ties by the nearer point. Within that run the
 * points within [tie] of its nearest distance count as equally near and the one closest along the ride to
 * [previous] wins, so at the turnaround of an out-and-back the scrub does not flip between the two legs. So where
 * the ride passes the same spot twice (out and back, a crossing), the scrub stays on the stretch it is on and only
 * jumps when the finger leaves it. -1 without points. Allocates nothing, so it can run on every move.
 */
fun trackHit(
    xy: FloatArray,
    x: Float,
    y: Float,
    tolerance: Float,
    previous: Int? = null,
    tie: Float = 0f,
): Int {
    val count = xy.size / 2
    if (count == 0) return -1

    fun squared(i: Int): Float {
        val dx = xy[2 * i] - x
        val dy = xy[2 * i + 1] - y
        return dx * dx + dy * dy
    }

    var nearest = 0
    var nearestSquared = squared(0)
    for (i in 1 until count) {
        val d = squared(i)
        if (d < nearestSquared) {
            nearest = i
            nearestSquared = d
        }
    }
    if (previous == null || previous !in 0 until count) return nearest
    val reach = sqrt(nearestSquared) + tolerance
    val limit = reach * reach
    // The winning run [runStart, runEnd) and its nearest point's squared distance
    var runStart = nearest
    var runEnd = nearest + 1
    var runSquared = nearestSquared
    var bestGap = Int.MAX_VALUE
    var i = 0
    while (i < count) {
        if (squared(i) > limit) {
            i++
            continue
        }
        var end = i
        var closest = Float.MAX_VALUE
        while (end < count) {
            val d = squared(end)
            if (d > limit) break
            if (d < closest) closest = d
            end++
        }
        val gap =
            when {
                previous < i -> i - previous
                previous >= end -> previous - (end - 1)
                else -> 0
            }
        if (gap < bestGap || (gap == bestGap && closest < runSquared)) {
            runStart = i
            runEnd = end
            runSquared = closest
            bestGap = gap
        }
        i = end
    }
    // Within the run: the nearest point, points within [tie] of it decided by their index distance to [previous]
    val near = sqrt(runSquared) + tie
    // At least the run's nearest itself, whatever the rounding of the square root
    val nearSquared = maxOf(near * near, runSquared)
    var best = -1
    var bestSquared = Float.MAX_VALUE
    for (j in runStart until runEnd) {
        val d = squared(j)
        if (d > nearSquared) continue
        val better =
            best < 0 ||
                abs(j - previous) < abs(best - previous) ||
                (abs(j - previous) == abs(best - previous) && d < bestSquared)
        if (better) {
            best = j
            bestSquared = d
        }
    }
    return best
}

/**
 * The index in [rides] of the ride whose line passes nearest to [x], [y] (map metres), at most [tolerance] away; -1
 * when none does. Measured to the lines between the stored points (level 0), a lone point to itself; a ride's box
 * rules it out cheaply. Of equally near rides (the same road ridden twice) the first in the list wins.
 */
fun rideHit(
    rides: List<MapRide>,
    x: Float,
    y: Float,
    tolerance: Float,
): Int {
    var best = -1
    var bestDistance = tolerance.toDouble()
    val px = x.toDouble()
    val py = y.toDouble()
    rides.forEachIndexed { index, ride ->
        val box = ride.bounds
        val outside =
            px < box.left - bestDistance || px > box.right + bestDistance ||
                py < box.top - bestDistance || py > box.bottom + bestDistance
        if (outside) return@forEachIndexed
        ride.levels.first().forEach { xy ->
            val count = xy.size / 2
            for (i in 0 until count) {
                val ax = xy[2 * i].toDouble()
                val ay = xy[2 * i + 1].toDouble()
                val d =
                    if (count == 1) {
                        distanceToSegment(px, py, ax, ay, ax, ay)
                    } else if (i + 1 < count) {
                        distanceToSegment(px, py, ax, ay, xy[2 * i + 2].toDouble(), xy[2 * i + 3].toDouble())
                    } else {
                        continue
                    }
                // Strictly nearer, so the first of equally near rides keeps the hit
                if (d < bestDistance || (best < 0 && d <= bestDistance)) {
                    best = index
                    bestDistance = d
                }
            }
        }
    }
    return best
}
