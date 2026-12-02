package de.revlog.app.ride

import java.time.Instant
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Tracks are walked in steps of about this length, so long straight lines of a simplified track are filled in. */
const val ROAD_STEP_METRES = 10.0

/** Side of a road memory cell; a step is known when its cell or one of the 8 around it was ridden before. */
const val ROAD_CELL_METRES = 25.0

/** A stretch of new steps shorter than this counts as known: GPS drift, a car park, a short detour. */
const val MIN_NEW_STRETCH_METRES = 200.0

/**
 * A ride's own cells count as ridden for it only once it is this far along the ride past them, so the cells just
 * behind (which touch the step's 3 by 3 block) do not make the road ahead known, while the way back of an
 * out-and-back does.
 */
const val OWN_ROAD_LAG_METRES = 150.0

/** A recorded ride's stored track for new road counting: per segment its points as latitude, longitude pairs. */
class RoadRide(
    val rideId: Long,
    val startedAt: Instant,
    val segments: List<DoubleArray>,
)

/**
 * A stretch along a stored track: in the [segment]-th non-empty segment, from point position [from] to [to], where
 * 3.4 is 40% of the way from point 3 to point 4.
 */
data class TrackStretch(
    val segment: Int,
    val from: Double,
    val to: Double,
)

/** How much of a ride was on roads not ridden before, and where along its track. */
class NewRoad(
    val newMetres: Double,
    /** The new stretches, in track order. */
    val stretches: List<TrackStretch>,
)

/**
 * Known stretches up to this long between new ones (crossing a known road, about 50 to 100 m of its cells) do not
 * break a new stretch: the new steps on both sides count together towards [MIN_NEW_STRETCH_METRES].
 */
const val MAX_KNOWN_GAP_METRES = 100.0

/**
 * New road of each ride in [rides] that has a track, taken by start time, then id (see [RoadMemory]). Rides without
 * a line (no points, or one) are left out of the result.
 */
fun newRoads(rides: List<RoadRide>): Map<Long, NewRoad> {
    val memory = RoadMemory()
    val result = HashMap<Long, NewRoad>()
    rides.sortedWith(compareBy<RoadRide> { it.startedAt }.thenBy { it.rideId }).forEach { ride ->
        memory.ride(ride.segments)?.let { result[ride.rideId] = it }
    }
    return result
}

/**
 * The roads ridden so far, fed one ride at a time in start order, so a caller can load each track only while it is
 * counted. Each track is walked in steps of about [ROAD_STEP_METRES] along its lines, and a step is new when no
 * earlier ride, and not this one [OWN_ROAD_LAG_METRES] or more before, passed its [ROAD_CELL_METRES] cell or one of
 * the 8 around it. New steps with known gaps of at most [MAX_KNOWN_GAP_METRES] between them form a run; a run with
 * less than [MIN_NEW_STRETCH_METRES] of new steps counts as known. Nothing joins across a pause. The cells are a
 * fixed grid in degrees (about [ROAD_CELL_METRES] on each side wherever they are), so a ride's result depends only
 * on the rides before it. Roads closer together than about 25 to 50 m (a parallel road, a hairpin's two legs) count
 * as one.
 */
class RoadMemory {
    private val ridden = CellMap()

    /** The new road of the next ride, with its [segments] as latitude, longitude pairs; null without a line. */
    fun ride(segments: List<DoubleArray>): NewRoad? {
        val own = ArrayList<Long>()
        var along = 0.0
        var newMetres = 0.0
        val stretches = ArrayList<TrackStretch>()
        var lines = false
        segments.filter { it.size >= 2 }.forEachIndexed { segmentIndex, latLon ->
            // The run in progress: its new pieces (from, to), its new metres and the known metres since its last new
            // step; the piece in progress starts at pieceFrom (negative: none)
            val pieces = ArrayList<TrackStretch>()
            var runMetres = 0.0
            var gapMetres = 0.0
            var pieceFrom = -1.0
            var pieceTo = -1.0

            fun closePiece() {
                if (pieceFrom >= 0) pieces += TrackStretch(segmentIndex, pieceFrom, pieceTo)
                pieceFrom = -1.0
            }

            fun closeRun() {
                closePiece()
                if (runMetres >= MIN_NEW_STRETCH_METRES) {
                    newMetres += runMetres
                    stretches += pieces
                }
                pieces.clear()
                runMetres = 0.0
                gapMetres = 0.0
            }
            for (i in 0 until latLon.size / 2 - 1) {
                val lat0 = latLon[2 * i]
                val lon0 = latLon[2 * i + 1]
                val lat1 = latLon[2 * i + 2]
                // Across the 180th meridian the short way round
                val dLon = wrapLongitude(latLon[2 * i + 3] - lon0)
                val length = greatCircleMetres(lat0, lon0, lat1, lon0 + dLon)
                if (length <= 0.0) continue
                lines = true
                val steps = ceil(length / ROAD_STEP_METRES).toInt().coerceAtLeast(1)
                val stepMetres = length / steps
                for (k in 0 until steps) {
                    val mid = (k + 0.5) / steps
                    val lat = lat0 + (lat1 - lat0) * mid
                    val lon = wrapLongitude(lon0 + dLon * mid)
                    val here = along + stepMetres / 2
                    val row = cellRow(lat)
                    val known = ridden.anyAround(row, lon, here - OWN_ROAD_LAG_METRES)
                    val cell = cellKey(row, cellColumn(lon, row))
                    if (ridden.putIfAbsent(cell, here)) own += cell
                    if (known) {
                        closePiece()
                        if (runMetres > 0) {
                            gapMetres += stepMetres
                            if (gapMetres > MAX_KNOWN_GAP_METRES) closeRun()
                        }
                    } else {
                        if (pieceFrom < 0) pieceFrom = i + k.toDouble() / steps
                        pieceTo = i + (k + 1).toDouble() / steps
                        runMetres += stepMetres
                        gapMetres = 0.0
                    }
                    along += stepMetres
                }
            }
            closeRun()
        }
        // From the next ride on, every cell of this one counts as ridden, whatever its place along this ride
        own.forEach { ridden[it] = Double.NEGATIVE_INFINITY }
        return if (lines) NewRoad(newMetres, stretches) else null
    }
}

/** [degrees] of longitude within -180 to 180. */
private fun wrapLongitude(degrees: Double): Double {
    val wrapped = (degrees + 180.0) % 360.0
    return (if (wrapped < 0) wrapped + 360.0 else wrapped) - 180.0
}

/** The length of the roads [rides] cover together: the new road of each counted against the others only. */
fun roadsRiddenMetres(rides: List<RoadRide>): Double = newRoads(rides).values.sumOf { it.newMetres }

/**
 * The part of a drawn segment [xy] (x and y pairs, one per point) from point position [from] to [to] (see
 * [TrackStretch]) as x and y pairs: its ends interpolated, the points between kept. Clamped to the segment.
 */
fun stretchOf(
    xy: FloatArray,
    from: Double,
    to: Double,
): FloatArray {
    val last = xy.size / 2 - 1
    if (last < 0) return FloatArray(0)
    val start = from.coerceIn(0.0, last.toDouble())
    val end = to.coerceIn(start, last.toDouble())
    val out = ArrayList<Float>()

    fun at(position: Double) {
        val i = floor(position).toInt().coerceAtMost(last)
        val f = (position - i).toFloat()
        val j = (i + 1).coerceAtMost(last)
        out += xy[2 * i] + (xy[2 * j] - xy[2 * i]) * f
        out += xy[2 * i + 1] + (xy[2 * j + 1] - xy[2 * i + 1]) * f
    }
    at(start)
    for (i in floor(start).toInt() + 1..ceil(end).toInt() - 1) at(i.toDouble())
    at(end)
    return out.toFloatArray()
}

private val CELL_DEGREES = ROAD_CELL_METRES / (Math.toRadians(1.0) * EARTH_RADIUS_METRES)

private fun cellRow(lat: Double): Int = floor(lat / CELL_DEGREES).toInt()

/** Columns are as wide in degrees of longitude as the row's latitude needs for about [ROAD_CELL_METRES]. */
private fun cellColumn(
    lon: Double,
    row: Int,
): Int {
    val lat = Math.toRadians((row + 0.5) * CELL_DEGREES)
    return floor(lon * cos(lat).coerceAtLeast(MIN_COS) / CELL_DEGREES).toInt()
}

/** Keeps the column width finite near the poles. */
private const val MIN_COS = 0.01

private fun cellKey(
    row: Int,
    column: Int,
): Long = (row.toLong() shl 32) or (column.toLong() and 0xFFFF_FFFFL)

private fun greatCircleMetres(
    lat0: Double,
    lon0: Double,
    lat1: Double,
    lon1: Double,
): Double {
    val sinLat = sin(Math.toRadians(lat1 - lat0) / 2)
    val sinLon = sin(Math.toRadians(lon1 - lon0) / 2)
    val h = sinLat * sinLat + cos(Math.toRadians(lat0)) * cos(Math.toRadians(lat1)) * sinLon * sinLon
    return 2 * EARTH_RADIUS_METRES * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

/**
 * Ridden cells and how far along the current ride each was first passed (minus infinity for earlier rides): an
 * open-addressing hash map of longs to doubles, so the millions of lookups of a long history allocate nothing.
 */
private class CellMap {
    private var keys = LongArray(INITIAL_CAPACITY)
    private var values = DoubleArray(INITIAL_CAPACITY)
    private var used = BooleanArray(INITIAL_CAPACITY)
    private var size = 0

    private fun slot(key: Long): Int {
        val mask = keys.size - 1
        var i = (mix(key) and mask.toLong()).toInt()
        while (used[i] && keys[i] != key) i = (i + 1) and mask
        return i
    }

    /** Whether the cell of [lon] in [row] or one of the 8 around it was passed at or before [upTo]. */
    fun anyAround(
        row: Int,
        lon: Double,
        upTo: Double,
    ): Boolean {
        for (r in row - 1..row + 1) {
            // Rows differ slightly in column width: the column under the point in each row
            val column = cellColumn(lon, r)
            for (c in column - 1..column + 1) {
                val i = slot(cellKey(r, c))
                if (used[i] && values[i] <= upTo) return true
            }
        }
        return false
    }

    /** Stores [value] for [key] unless it has one; true when it was added. */
    fun putIfAbsent(
        key: Long,
        value: Double,
    ): Boolean {
        val i = slot(key)
        if (used[i]) return false
        used[i] = true
        keys[i] = key
        values[i] = value
        size++
        if (size * 2 > keys.size) grow()
        return true
    }

    operator fun set(
        key: Long,
        value: Double,
    ) {
        val i = slot(key)
        if (!used[i]) {
            putIfAbsent(key, value)
        } else {
            values[i] = value
        }
    }

    private fun grow() {
        val oldKeys = keys
        val oldValues = values
        val oldUsed = used
        keys = LongArray(oldKeys.size * 2)
        values = DoubleArray(oldKeys.size * 2)
        used = BooleanArray(oldKeys.size * 2)
        for (j in oldKeys.indices) {
            if (oldUsed[j]) {
                val i = slot(oldKeys[j])
                used[i] = true
                keys[i] = oldKeys[j]
                values[i] = oldValues[j]
            }
        }
    }

    private companion object {
        const val INITIAL_CAPACITY = 1024

        fun mix(key: Long): Long {
            var h = key * -0x61c8864680b583ebL
            h = h xor (h ushr 32)
            return h xor (h ushr 16)
        }
    }
}
