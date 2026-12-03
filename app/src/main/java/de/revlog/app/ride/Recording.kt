package de.revlog.app.ride

import java.time.Duration
import java.time.Instant

/*
 * The log of the ride being recorded: an append-only text file in app storage, written line by line as fixes come
 * in, so the raw points survive the process dying. Line one is the header `revlog-recording,3,<vehicle id>,<start
 * epoch ms>,<automatic 0 or 1>,<device address or empty>`; then `p,<segment>,<time epoch ms>,<lat>,<lon>,
 * <elevation>,<speed>,<accuracy>,<vertical accuracy>,e` per fix (unknown values empty), `a,<segment>,e` before the
 * first fix of a segment that began after an auto-pause, `v,<vehicle id>,e` when the vehicle changed, `d,<device
 * address or empty>,e` when the device the recording listens to changed, `w,<epoch ms>,e` when that device left
 * (the wait before an automatic save began), `w,,e` when the wait ended without a save (device back, kept
 * recording), and `stop,<epoch ms>,e` once the recording was stopped. Every line ends in the field `e`, so a line
 * cut off by a crash (which could still look like numbers) is told apart and skipped on reading. Version 1 and 2
 * logs (fix lines without the vertical accuracy, no auto-pause lines; a header without the automatic fields) are
 * still read, so a recording survives an app update.
 */

private const val LOG_MAGIC = "revlog-recording"
private const val LOG_VERSION = "3"
private val READABLE_VERSIONS = setOf("1", "2", LOG_VERSION)

/**
 * The first line of a recording log; [automatic] for a recording a paired device started, [device] the address of
 * the device whose disconnect finishes it (null: none).
 */
fun recordingHeader(
    vehicleId: Long,
    startedAt: Instant,
    automatic: Boolean = false,
    device: String? = null,
): String =
    "$LOG_MAGIC,$LOG_VERSION,$vehicleId,${startedAt.toEpochMilli()},${if (automatic) 1 else 0},${device.orEmpty()}"

/** The log line of one fix in [segment]. */
fun recordingLine(
    segment: Int,
    point: GpsPoint,
): String =
    buildString {
        append("p,").append(segment).append(',').append(point.time.toEpochMilli())
        append(',').append(point.lat).append(',').append(point.lon)
        append(',').append(point.elevation?.toString().orEmpty())
        append(',').append(point.speed?.toString().orEmpty())
        append(',').append(point.accuracy?.toString().orEmpty())
        append(',').append(point.verticalAccuracy?.toString().orEmpty())
        append(LINE_END)
    }

/** The log line that marks [segment] as begun after an auto-pause; written before its first fix. */
fun recordingAutoPauseLine(segment: Int): String = "a,$segment$LINE_END"

/** The last field of every log line after the header. */
private const val LINE_END = ",e"

/** The log line that moves the recording to another vehicle. */
fun recordingVehicleLine(vehicleId: Long): String = "v,$vehicleId$LINE_END"

/** The log line that sets the device whose disconnect finishes the recording; null: none any more. */
fun recordingDeviceLine(device: String?): String = "d,${device.orEmpty()}$LINE_END"

/** The log line that starts the wait for the recording's device at [at]; null: the wait ended without a save. */
fun recordingWaitLine(at: Instant?): String = "w,${at?.toEpochMilli()?.toString().orEmpty()}$LINE_END"

/** The log line that marks the recording as stopped. */
fun recordingStopLine(at: Instant): String = "stop,${at.toEpochMilli()}$LINE_END"

/** A recording read back from its log. */
data class RecoveredRecording(
    val vehicleId: Long,
    val startedAt: Instant,
    /** The raw fixes by segment, in log order; empty segments left out. */
    val track: Track,
    /** When it was stopped; null while it was still running when the log ended. */
    val stoppedAt: Instant?,
    /**
     * The highest segment index in the log, of fixes and auto-pause lines, -1 without either; a resumed recording
     * continues above it, so an auto-pause line whose fix was cut off never pairs with a later segment.
     */
    val lastSegment: Int = -1,
    /** The indices in [track] of the segments that began after an auto-pause. */
    val afterAutoPause: Set<Int> = emptySet(),
    /** Started by a paired device. */
    val automatic: Boolean = false,
    /** The device whose disconnect finishes the recording; null for none. */
    val device: String? = null,
    /** When the device left, if the log ended during the wait for it. */
    val disconnectedAt: Instant? = null,
)

/**
 * Reads a recording log, or null when its header is missing or broken (then there is nothing to recover). Lines
 * that cannot be read, such as one cut off by a crash, are skipped.
 */
fun parseRecording(lines: Sequence<String>): RecoveredRecording? {
    val iterator = lines.iterator()
    if (!iterator.hasNext()) return null
    val header = iterator.next().split(',')
    if (header.size < 2 || header[0] != LOG_MAGIC || header[1] !in READABLE_VERSIONS) return null
    if (header.size != if (header[1] == LOG_VERSION) 6 else 4) return null
    var vehicleId = header[2].toLongOrNull()?.takeIf { it > 0 } ?: return null
    val startedAt = header[3].toLongOrNull()?.let(Instant::ofEpochMilli) ?: return null
    val automatic = header.getOrNull(4) == "1"
    var device = header.getOrNull(5)?.ifEmpty { null }
    var disconnectedAt: Instant? = null
    val segments = sortedMapOf<Int, MutableList<GpsPoint>>()
    var stoppedAt: Instant? = null
    val autoPaused = mutableSetOf<Int>()
    for (line in iterator) {
        if (!line.endsWith(LINE_END)) continue
        val fields = line.removeSuffix(LINE_END).split(',')
        when {
            fields.size == 2 && fields[0] == "stop" -> {
                stoppedAt = fields[1].toLongOrNull()?.let(Instant::ofEpochMilli) ?: stoppedAt
            }

            fields.size == 2 && fields[0] == "v" -> {
                vehicleId = fields[1].toLongOrNull()?.takeIf { it > 0 } ?: vehicleId
            }

            fields.size == 2 && fields[0] == "d" -> {
                device = fields[1].ifEmpty { null }
            }

            fields.size == 2 && fields[0] == "w" -> {
                disconnectedAt = fields[1].toLongOrNull()?.let(Instant::ofEpochMilli)
            }

            fields.size == 2 && fields[0] == "a" -> {
                fields[1].toIntOrNull()?.takeIf { it >= 0 }?.let(autoPaused::add)
            }

            (fields.size == 8 || fields.size == 9) && fields[0] == "p" -> {
                val segment = fields[1].toIntOrNull()?.takeIf { it >= 0 } ?: continue
                val point = pointOf(fields) ?: continue
                segments.getOrPut(segment) { ArrayList() }.add(point)
            }
        }
    }
    return RecoveredRecording(
        vehicleId,
        startedAt,
        segments.values.toList(),
        stoppedAt,
        maxOf(segments.keys.lastOrNull() ?: -1, autoPaused.maxOrNull() ?: -1),
        segments.keys
            .withIndex()
            .filter { it.value in autoPaused }
            .map { it.index }
            .toSet(),
        automatic,
        device,
        disconnectedAt.takeIf { stoppedAt == null && device != null },
    )
}

private fun pointOf(fields: List<String>): GpsPoint? {
    val time = fields[2].toLongOrNull()?.let(Instant::ofEpochMilli) ?: return null
    val lat = fields[3].toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
    val lon = fields[4].toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null

    fun optional(text: String): Double? = text.toDoubleOrNull()?.takeIf { it.isFinite() }
    // An empty field is unknown, as is the vertical accuracy a version 1 line lacks; anything else unreadable
    // makes the line broken
    val values = fields.drop(5)
    if (values.any { it.isNotEmpty() && optional(it) == null }) return null
    return GpsPoint(
        time,
        lat,
        lon,
        optional(values[0]),
        optional(values[1]),
        optional(values[2]),
        values.getOrNull(3)?.let(::optional),
    )
}

/**
 * The running figures of a recording, updated fix by fix with the rules of [rideStats], so the live screen
 * shows what the saved ride will say without going over all points every second. Feed every recorded fix with the
 * index of its segment and whether that segment began after an auto-pause, in order.
 */
class LiveStats {
    var distanceMetres: Double = 0.0
        private set
    var movingTime: Duration = Duration.ZERO
        private set

    /**
     * The max speed as the saved stats count it: per segment the highest median of [SPEED_WINDOW] speeds in a row,
     * or the lower median of all its speeds while it has fewer; the highest of all segments. Null before any speed.
     */
    val maxSpeedMps: Double?
        get() = listOfNotNull(fullWindowMax, shortSegmentsMax, currentShortMedian).maxOrNull()

    private var fullWindowMax: Double? = null
    private var shortSegmentsMax: Double? = null
    private var currentShortMedian: Double? = null
    private var segmentFull = false

    /** Distance over moving time; null without moving time. */
    val averageSpeedMps: Double?
        get() = if (movingTime.isZero) null else distanceMetres * 1000 / movingTime.toMillis()

    private var segment = -1

    /** The last accurate point of the current segment; null at its start. */
    private var last: GpsPoint? = null

    /** The last accurate point of any segment, where the line across an auto-pause starts. */
    private var lastOfAll: GpsPoint? = null
    private val window = ArrayDeque<Double>()

    fun add(
        segment: Int,
        point: GpsPoint,
        afterAutoPause: Boolean = false,
    ) {
        if ((point.accuracy ?: 0.0) > MAX_ACCURACY_METRES) return
        if (segment != this.segment) {
            endSegment()
            this.segment = segment
            val before = lastOfAll
            if (afterAutoPause && before != null) distanceMetres += haversineMetres(before, point)
        }
        val previous = last
        last = point
        lastOfAll = point
        if (previous == null) {
            point.speed?.let(::addSpeed)
            return
        }
        val millis = Duration.between(previous.time, point.time).toMillis()
        if (millis <= 0) return
        val metres = haversineMetres(previous, point)
        val speed = point.speed ?: (metres * 1000 / millis)
        addSpeed(speed)
        if (speed >= MOVING_SPEED_MPS) {
            distanceMetres += metres
            movingTime += Duration.ofMillis(millis)
        }
    }

    private fun endSegment() {
        currentShortMedian?.let { shortSegmentsMax = maxOf(shortSegmentsMax ?: it, it) }
        currentShortMedian = null
        segmentFull = false
        last = null
        window.clear()
    }

    private fun addSpeed(speed: Double) {
        window.addLast(speed)
        if (window.size > SPEED_WINDOW) window.removeFirst()
        val median = window.sorted()[(window.size - 1) / 2]
        if (window.size == SPEED_WINDOW) {
            segmentFull = true
            currentShortMedian = null
            fullWindowMax = maxOf(fullWindowMax ?: median, median)
        } else if (!segmentFull) {
            currentShortMedian = median
        }
    }
}
