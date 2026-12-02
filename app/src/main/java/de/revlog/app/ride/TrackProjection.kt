package de.revlog.app.ride

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow

/** A track projected onto a drawing area: each segment as x and y pairs, north up, y growing downwards. */
data class ProjectedTrack(
    val segments: List<FloatArray>,
    /** Ground metres per drawing unit, the same along both axes. */
    val metresPerUnit: Double,
)

/** Drawing units per metre when the whole track is a single spot. */
private const val SPOT_UNITS_PER_METRE = 1.0

/**
 * Projects [track] onto a [width] by [height] area: equirectangular around the centre of the track's bounding box,
 * scaled so the track fits inside [padding] on every side, with the same scale along both axes (aspect-correct)
 * and centred. Null for a track without points. Good for the span of a ride, not across the 180th meridian.
 */
fun projectTrack(
    track: Track,
    width: Float,
    height: Float,
    padding: Float,
): ProjectedTrack? {
    val points = track.flatten()
    if (points.isEmpty()) return null
    val minLat = points.minOf { it.lat }
    val maxLat = points.maxOf { it.lat }
    val minLon = points.minOf { it.lon }
    val maxLon = points.maxOf { it.lon }
    val centreLat = (minLat + maxLat) / 2
    val centreLon = (minLon + maxLon) / 2
    val metresPerDegree = Math.toRadians(1.0) * EARTH_RADIUS_METRES
    val lonMetres = metresPerDegree * cos(Math.toRadians(centreLat))
    val spanX = (maxLon - minLon) * lonMetres
    val spanY = (maxLat - minLat) * metresPerDegree
    val innerWidth = (width - 2 * padding).coerceAtLeast(1f)
    val innerHeight = (height - 2 * padding).coerceAtLeast(1f)
    val unitsPerMetre =
        when {
            spanX <= 0 && spanY <= 0 -> SPOT_UNITS_PER_METRE
            spanX <= 0 -> innerHeight / spanY
            spanY <= 0 -> innerWidth / spanX
            else -> min(innerWidth / spanX, innerHeight / spanY)
        }
    val segments =
        track.filter { it.isNotEmpty() }.map { segment ->
            FloatArray(segment.size * 2).also { xy ->
                segment.forEachIndexed { i, point ->
                    xy[2 * i] = (width / 2 + (point.lon - centreLon) * lonMetres * unitsPerMetre).toFloat()
                    xy[2 * i + 1] = (height / 2 - (point.lat - centreLat) * metresPerDegree * unitsPerMetre).toFloat()
                }
            }
        }
    return ProjectedTrack(segments, 1 / unitsPerMetre)
}

/** A scale bar: [metres] on the ground, drawn [length] units long. */
data class ScaleBar(
    val metres: Double,
    val length: Float,
)

/**
 * The longest round scale bar (1, 2 or 5 times a power of ten metres) that is at most [maxLength] units long at
 * [metresPerUnit]; null when not even a metre fits.
 */
fun scaleBar(
    metresPerUnit: Double,
    maxLength: Float,
): ScaleBar? {
    val maxMetres = maxLength * metresPerUnit
    if (maxMetres < 1) return null
    val power = 10.0.pow(floor(log10(maxMetres)))
    val metres = listOf(5.0, 2.0, 1.0).map { it * power }.first { it <= maxMetres }
    return ScaleBar(metres, (metres / metresPerUnit).toFloat())
}

/**
 * The shape of [track] for a small preview: projected into a unit square like [projectTrack] (north up,
 * aspect-correct, centred), each segment thinned to points at least [minStep] apart, its ends kept. Null for a
 * track without points.
 */
fun trackOutline(
    track: Track,
    minStep: Float = 0.02f,
): List<FloatArray>? =
    projectTrack(track, 1f, 1f, 0f)?.segments?.map { xy ->
        val kept = ArrayList<Float>(xy.size)
        val last = xy.size - 2
        for (i in 0..last step 2) {
            val keep =
                kept.isEmpty() || i == last ||
                    hypot(xy[i] - kept[kept.size - 2], xy[i + 1] - kept[kept.size - 1]) >= minStep
            if (keep) {
                kept += xy[i]
                kept += xy[i + 1]
            }
        }
        kept.toFloatArray()
    }
