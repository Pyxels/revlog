package de.revlog.app.ride

/**
 * The track point a touch at [x], [y] snaps to, from the drawn points [xy] (x and y pairs, all segments in order).
 * Without a [previous] index it is the nearest point. While scrubbing, every point within [tolerance] of the nearest
 * distance is a candidate; the candidates form runs of consecutive indices (stretches of the ride under the
 * finger), and the run closest along the ride to [previous] wins, ties by the nearer point. Within that run the
 * nearest point wins. So where the ride passes the same spot twice (out and back, a crossing), the scrub stays on
 * the stretch it is on and only jumps when the finger leaves it. -1 without points.
 */
fun trackHit(
    xy: FloatArray,
    x: Float,
    y: Float,
    tolerance: Float,
    previous: Int? = null,
): Int {
    val count = xy.size / 2
    if (count == 0) return -1
    val squared = FloatArray(count)
    var nearest = 0
    for (i in 0 until count) {
        val dx = xy[2 * i] - x
        val dy = xy[2 * i + 1] - y
        squared[i] = dx * dx + dy * dy
        if (squared[i] < squared[nearest]) nearest = i
    }
    if (previous == null || previous !in 0 until count) return nearest
    val reach = kotlin.math.sqrt(squared[nearest]) + tolerance
    val limit = reach * reach
    var best = nearest
    var bestGap = Int.MAX_VALUE
    var i = 0
    while (i < count) {
        if (squared[i] > limit) {
            i++
            continue
        }
        // A run of candidates from i to end - 1 and its nearest point
        var end = i
        var runBest = i
        while (end < count && squared[end] <= limit) {
            if (squared[end] < squared[runBest]) runBest = end
            end++
        }
        val gap =
            when {
                previous < i -> i - previous
                previous >= end -> previous - (end - 1)
                else -> 0
            }
        if (gap < bestGap || (gap == bestGap && squared[runBest] < squared[best])) {
            best = runBest
            bestGap = gap
        }
        i = end
    }
    return best
}
