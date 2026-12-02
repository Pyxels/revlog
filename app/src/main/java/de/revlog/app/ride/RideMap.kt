package de.revlog.app.ride

/** A ride's stored track for the ride map: per segment (split at pauses) its points as latitude, longitude pairs. */
class MapSource(
    val rideId: Long,
    val segments: List<DoubleArray>,
)

/** A box in map metres: x east, y south. */
data class MetreBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centreX: Float get() = (left + right) / 2
    val centreY: Float get() = (top + bottom) / 2
}

/**
 * One ride on the map. [levels] holds its segments as x and y pairs in map metres at each simplification level (see
 * [mapTolerance]), level 0 being the stored track; [bounds] encloses level 0.
 */
class MapRide(
    val rideId: Long,
    val levels: List<List<FloatArray>>,
    val bounds: MetreBounds,
)

/** Rides projected around one shared centre, in the order given, with the box around all of them. */
class RideMap(
    val rides: List<MapRide>,
    val bounds: MetreBounds,
)

/** Simplification levels of the map: 0 is the stored track, each further level doubles the tolerance. */
const val MAP_LEVELS = 8

/** The tolerance of level 1; stored tracks are already simplified at 5 m, so finer levels would change nothing. */
private const val MAP_BASE_TOLERANCE_METRES = 4.0

/** The simplification tolerance of [level] in metres: none for level 0, then 8, 16, 32 m and so on. */
fun mapTolerance(level: Int): Double = if (level <= 0) 0.0 else MAP_BASE_TOLERANCE_METRES * (1 shl level)

/**
 * The coarsest level whose tolerance is at most [metresPerPixel], so the simplified lines stay within a pixel of the
 * stored track on screen.
 */
fun mapLevel(metresPerPixel: Double): Int =
    (MAP_LEVELS - 1 downTo 1).firstOrNull { mapTolerance(it) <= metresPerPixel } ?: 0

/**
 * Projects the [sources] onto one map in metres: equirectangular around the centre of the box around all their
 * points (see [LocalProjection]), x east, y south, so every ride lands in the same frame. Each ride is projected once
 * and simplified at every level up to [levels] (from its stored track each time, so a level is never more than its
 * tolerance off). Rides without points are left out. Null when no ride has a point.
 */
fun projectRides(
    sources: List<MapSource>,
    levels: Int = MAP_LEVELS,
): RideMap? {
    var minLat = Double.POSITIVE_INFINITY
    var maxLat = Double.NEGATIVE_INFINITY
    var minLon = Double.POSITIVE_INFINITY
    var maxLon = Double.NEGATIVE_INFINITY
    sources.forEach { source ->
        source.segments.forEach { latLon ->
            for (i in 0 until latLon.size / 2) {
                val lat = latLon[2 * i]
                val lon = latLon[2 * i + 1]
                if (lat < minLat) minLat = lat
                if (lat > maxLat) maxLat = lat
                if (lon < minLon) minLon = lon
                if (lon > maxLon) maxLon = lon
            }
        }
    }
    if (minLat > maxLat) return null
    val projection = LocalProjection(minLat, maxLat, minLon, maxLon)
    val rides =
        sources.mapNotNull { source ->
            val segments =
                source.segments.filter { it.size >= 2 }.map { latLon ->
                    FloatArray(latLon.size / 2 * 2).also { xy ->
                        for (i in 0 until latLon.size / 2) {
                            xy[2 * i] = projection.x(latLon[2 * i + 1]).toFloat()
                            xy[2 * i + 1] = projection.y(latLon[2 * i]).toFloat()
                        }
                    }
                }
            if (segments.isEmpty()) return@mapNotNull null
            val all = List(levels.coerceAtLeast(1)) { level -> segments.map { simplifyLine(it, mapTolerance(level)) } }
            MapRide(source.rideId, all, boundsOf(segments))
        }
    val bounds =
        MetreBounds(
            left = rides.minOf { it.bounds.left },
            top = rides.minOf { it.bounds.top },
            right = rides.maxOf { it.bounds.right },
            bottom = rides.maxOf { it.bounds.bottom },
        )
    return RideMap(rides, bounds)
}

private fun boundsOf(segments: List<FloatArray>): MetreBounds {
    var left = Float.POSITIVE_INFINITY
    var top = Float.POSITIVE_INFINITY
    var right = Float.NEGATIVE_INFINITY
    var bottom = Float.NEGATIVE_INFINITY
    segments.forEach { xy ->
        for (i in 0 until xy.size / 2) {
            val x = xy[2 * i]
            val y = xy[2 * i + 1]
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
    }
    return MetreBounds(left, top, right, bottom)
}
