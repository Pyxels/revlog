package de.revlog.app.ride

import java.io.BufferedReader
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.Locale

/*
 * The stored track of a recorded ride: a small CSV file, the same in app storage and under tracks/ in the export.
 * Line one is [TRACK_HEADER]; then one line per point: segment index, UTC time (ISO-8601), latitude and longitude
 * with 7 decimals, elevation in metres with 1 decimal and speed in m/s with 2 decimals, each empty when unknown.
 * Segments are numbered from 0 without gaps. Locale-independent.
 */

/** The first line of a track file; also how the import recognises one. */
const val TRACK_HEADER = "segment,time,lat,lon,elevation,speed"

/**
 * The most points one stored track holds, so a track file stays far below the import's per-file limit (a line
 * takes at most about 80 bytes). That is more than 55 hours of riding with a point every second.
 */
const val MAX_TRACK_POINTS = 200_000

private val TrackFileName = Regex("[A-Za-z0-9_-]{1,64}\\.csv")

/** A track file name the export could have written: no path separators, no dots but the extension's. */
fun isValidTrackFileName(name: String): Boolean = TrackFileName.matches(name)

/** Elevations outside this range are GPS noise; they are stored as unknown and left out of the smoothing. */
internal val ElevationRange = -1_000.0..10_000.0

/** Speeds outside this range (m/s) are GPS noise; they are stored as unknown. */
private val SpeedRange = 0.0..1_000.0

/** Track times outside this range are refused, like the export's dates. */
private val EarliestTrackTime: Instant = Instant.parse("1900-01-01T00:00:00Z")
private val LatestTrackTime: Instant = Instant.parse("2201-01-01T00:00:00Z")

/**
 * The track to store for the [raw] recording: with the smoothed elevations the elevation gain is counted from (see
 * [smoothedTrack]), simplified with the shape points and a point every [TRACK_TIME_FLOOR] (see [simplifyTrack]), both
 * coarser while it has more than [MAX_TRACK_POINTS] points, and with every point the file format takes: a position
 * on the globe, a time from 1900 to 2200, an elevation from -1,000 to 10,000 m and a speed from 0 to 1,000 m/s (else
 * unknown). Accuracy is dropped.
 */
fun storedTrack(raw: Track): Track = storedTrackWithin(raw, MAX_TRACK_POINTS)

/** Doubling tolerance and time floor this often covers anything a recording can hold; then [everyNth] steps in. */
private const val MAX_THINNING_ROUNDS = 30

/**
 * At most [maxPoints] of [track]: every n-th point of each segment, and only as many segments as fit. Only for
 * thousands of pauses, where even the ends of each segment are too many.
 */
private fun everyNth(
    track: Track,
    maxPoints: Int,
): Track {
    val stride = (track.pointCount + maxPoints - 1) / maxPoints
    var left = maxPoints
    return track.mapNotNull { segment ->
        segment
            .filterIndexed {
                i,
                _,
                ->
                i % stride == 0
            }.take(left)
            .takeIf { it.isNotEmpty() }
            ?.also { left -= it.size }
    }
}

/** [storedTrack] with at most [maxPoints] points. */
internal fun storedTrackWithin(
    raw: Track,
    maxPoints: Int,
): Track {
    var tolerance = SIMPLIFY_TOLERANCE_METRES
    var floor = TRACK_TIME_FLOOR
    val fitting = smoothedTrack(raw).map { segment -> segment.filter(::fitsTrackFile) }
    var track = simplifyTrack(fitting, tolerance, floor)
    var rounds = 0
    while (track.pointCount > maxPoints && rounds++ < MAX_THINNING_ROUNDS) {
        tolerance *= 2
        floor = floor.multipliedBy(2)
        track = simplifyTrack(fitting, tolerance, floor)
    }
    if (track.pointCount > maxPoints) track = everyNth(track, maxPoints)
    return track
        .map { segment ->
            segment.map { point ->
                GpsPoint(
                    time = point.time,
                    lat = point.lat,
                    lon = point.lon,
                    elevation = point.elevation?.takeIf { it in ElevationRange },
                    speed = point.speed?.takeIf { it in SpeedRange },
                )
            }
        }.filter { it.isNotEmpty() }
}

private fun fitsTrackFile(point: GpsPoint): Boolean =
    point.lat in -90.0..90.0 && point.lon in -180.0..180.0 &&
        point.time >= EarliestTrackTime && point.time < LatestTrackTime

/** The number of points of [track]. */
val Track.pointCount: Int get() = sumOf { it.size }

/** Writes [track] as a track file; empty segments are left out. Lines end with `\n`. */
fun writeTrack(
    out: Appendable,
    track: Track,
) {
    out.append(TRACK_HEADER).append('\n')
    track.filter { it.isNotEmpty() }.forEachIndexed { segment, points ->
        for (point in points) {
            out
                .append(segment.toString())
                .append(',')
                .append(point.time.toString())
                .append(',')
                .append(String.format(Locale.ROOT, "%.7f", point.lat))
                .append(',')
                .append(String.format(Locale.ROOT, "%.7f", point.lon))
                .append(',')
            point.elevation?.let { out.append(String.format(Locale.ROOT, "%.1f", it)) }
            out.append(',')
            point.speed?.let { out.append(String.format(Locale.ROOT, "%.2f", it)) }
            out.append('\n')
        }
    }
}

/** [writeTrack] into a String. */
fun trackText(track: Track): String = buildString { writeTrack(this, track) }

private val SegmentPattern = Regex("0|[1-9][0-9]{0,8}")
private val CoordinatePattern = Regex("-?[0-9]{1,3}\\.[0-9]{1,7}")
private val ElevationPattern = Regex("-?[0-9]{1,5}(\\.[0-9])?")
private val SpeedPattern = Regex("[0-9]{1,4}(\\.[0-9]{1,2})?")

/**
 * Reads a track file, or null when it is not one the app writes: a wrong header, a line that is not six fields,
 * a segment that does not follow the one before (same or next index), a coordinate off the globe, a time outside
 * 1900..2200, an elevation outside -1,000..10,000 m, a speed outside 0..1,000 m/s, or more than [maxPoints] points.
 * A file without points is a track without points.
 */
fun readTrack(
    reader: BufferedReader,
    maxPoints: Int = MAX_TRACK_POINTS,
): Track? {
    if (reader.readLine() != TRACK_HEADER) return null
    val segments = ArrayList<MutableList<GpsPoint>>()
    var count = 0
    while (true) {
        val line = reader.readLine() ?: break
        if (++count > maxPoints) return null
        val fields = line.split(',')
        if (fields.size != 6) return null
        val (segmentText, timeText, latText, lonText, elevationText) = fields
        val speedText = fields[5]
        if (!SegmentPattern.matches(segmentText)) return null
        val segment = segmentText.toInt()
        when (segment) {
            segments.size - 1 -> Unit
            segments.size -> segments.add(ArrayList())
            else -> return null
        }
        val time =
            try {
                Instant.parse(timeText)
            } catch (_: DateTimeParseException) {
                return null
            }
        if (time < EarliestTrackTime || time >= LatestTrackTime) return null
        if (!CoordinatePattern.matches(latText) || !CoordinatePattern.matches(lonText)) return null
        val lat = latText.toDouble()
        val lon = lonText.toDouble()
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val elevation =
            if (elevationText.isEmpty()) {
                null
            } else {
                if (!ElevationPattern.matches(elevationText)) return null
                elevationText.toDouble().takeIf { it in ElevationRange } ?: return null
            }
        val speed =
            if (speedText.isEmpty()) {
                null
            } else {
                if (!SpeedPattern.matches(speedText)) return null
                speedText.toDouble().takeIf { it in SpeedRange } ?: return null
            }
        segments.last().add(GpsPoint(time, lat, lon, elevation, speed))
    }
    return segments
}
