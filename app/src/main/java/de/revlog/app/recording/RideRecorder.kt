package de.revlog.app.recording

import de.revlog.app.ride.AutoPause
import de.revlog.app.ride.GpsPoint
import de.revlog.app.ride.LiveStats
import de.revlog.app.ride.MAX_ACCURACY_METRES
import de.revlog.app.ride.Track
import de.revlog.app.ride.haversineMetres
import de.revlog.app.ride.parseRecording
import de.revlog.app.ride.recordingAutoPauseLine
import de.revlog.app.ride.recordingDeviceLine
import de.revlog.app.ride.recordingHeader
import de.revlog.app.ride.recordingLine
import de.revlog.app.ride.recordingStopLine
import de.revlog.app.ride.recordingVehicleLine
import de.revlog.app.ride.recordingWaitLine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.io.Writer
import java.time.Duration
import java.time.Instant

/** What a ride recording is doing. */
enum class RideStatus {
    Recording,

    /** Paused by the rider; also how a recording comes back after the app was closed. */
    Paused,

    /** Standing still, see [AutoPause]; resumes by itself. */
    AutoPaused,

    /** Stopped and waiting to be saved or discarded. */
    Stopped,
}

/** How starting a recording went. */
enum class StartResult {
    Started,

    /** A recording exists already; it is left as it is. */
    Exists,

    /** An import is replacing all data; a recording could lose its vehicle. */
    ImportRunning,

    /** The log could not be written. */
    Failed,
}

/** The ride being recorded, as the live screen, the banner and the notification show it. */
data class LiveRide(
    val vehicleId: Long,
    val startedAt: Instant,
    val status: RideStatus,
    val distanceMetres: Double,
    val movingTime: Duration,
    val averageSpeedMps: Double?,
    val maxSpeedMps: Double?,
    /** Speed of the last fix, if it had one and recording runs. */
    val speedMps: Double?,
    /** When the last fix arrived (device clock) and how accurate it was. */
    val lastFixAt: Instant?,
    val lastAccuracyMetres: Double?,
    /** The accurate points so far, thinned out, for the live track. */
    val preview: Track,
    val stoppedAt: Instant?,
    /** Started by a paired Bluetooth device. */
    val automatic: Boolean = false,
    /** The device whose disconnect finishes the recording; null for one started by hand or kept recording. */
    val device: String? = null,
    /** Cut off by the app being closed and not resumed since. */
    val interrupted: Boolean = false,
    /**
     * When [device] disconnected; the recording listens to nothing and waits for it to come back until saved. Kept
     * in the log, so a recording cut off during the wait still knows when it began.
     */
    val disconnectedAt: Instant? = null,
    /** Being saved without the finish form (an automatic ride whose device left); nothing changes it meanwhile. */
    val saving: Boolean = false,
)

/** Points of the live track are at least this far apart. */
private const val PREVIEW_SPACING_METRES = 10.0

/**
 * The one ride recording of the app: its state and its log in [dir], written fix by fix so the raw points survive
 * the process dying. A recording found in the log at start comes back paused (or stopped, if it was), never
 * running: only the rider resumes it, from the foreground. Thread-safe; fixes arrive on the recording thread.
 */
class RideRecorder(
    private val dir: File,
    private val clock: () -> Instant = Instant::now,
) {
    private val log = File(dir, "ride.log")
    private val lock = Any()
    private val mutableState = MutableStateFlow<LiveRide?>(null)

    /** The recording, or null when there is none. */
    val state: StateFlow<LiveRide?> = mutableState.asStateFlow()

    private var restored = false
    private var writer: Writer? = null
    private var vehicleId = 0L
    private var startedAt: Instant = Instant.EPOCH
    private var status = RideStatus.Paused
    private var stoppedAt: Instant? = null
    private val raw = ArrayList<MutableList<GpsPoint>>()

    /** The indices in [raw] of the segments that began after an auto-pause. */
    private val afterAutoPause = HashSet<Int>()
    private var segment = 0
    private var segmentPoints: MutableList<GpsPoint>? = null

    /** Whether the next recorded fix opens a segment after an auto-pause (and no manual pause came in between). */
    private var autoPauseGap = false
    private var segmentAfterAutoPause = false
    private var stats = LiveStats()
    private var autoPause = AutoPause()
    private val preview = ArrayList<MutableList<GpsPoint>>()
    private var lastFixAt: Instant? = null
    private var lastAccuracy: Double? = null
    private var lastSpeed: Double? = null
    private var automatic = false
    private var device: String? = null
    private var interrupted = false
    private var disconnectedAt: Instant? = null
    private var saving = false

    /** Reads a recording left in the log by an earlier process; done once, before anything else touches it. */
    fun restore() = synchronized(lock) { ensureRestored() }

    private fun ensureRestored() {
        if (restored) return
        restored = true
        val recovered =
            try {
                if (log.isFile) log.useLines { parseRecording(it) } else null
            } catch (_: IOException) {
                null
            }
        if (recovered == null) {
            log.delete()
            return
        }
        vehicleId = recovered.vehicleId
        startedAt = recovered.startedAt
        stoppedAt = recovered.stoppedAt
        status = if (recovered.stoppedAt != null) RideStatus.Stopped else RideStatus.Paused
        automatic = recovered.automatic
        device = recovered.device
        interrupted = status == RideStatus.Paused
        disconnectedAt = recovered.disconnectedAt
        afterAutoPause += recovered.afterAutoPause
        recovered.track.forEachIndexed { index, points ->
            raw += points.toMutableList()
            points.forEach { point ->
                stats.add(index, point, index in afterAutoPause)
                addPreview(index, point)
            }
        }
        // Continue above every segment in the log, so a resumed stretch never joins an old one
        segment = recovered.lastSegment + 1
        segmentPoints = null
        publish()
    }

    private var importing = false

    /**
     * Marks an import as running, so no recording starts until [endImport]; false (and nothing marked) when a
     * recording exists, which the import could take the vehicle from.
     */
    fun beginImport(): Boolean =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value != null) return false
            importing = true
            true
        }

    fun endImport() = synchronized(lock) { importing = false }

    /**
     * Starts recording for [vehicleId], unless a recording exists or an import runs. With a [device] (its address)
     * the recording is automatic: that device's disconnect finishes it.
     */
    fun start(
        vehicleId: Long,
        device: String? = null,
    ): StartResult =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value != null) return StartResult.Exists
            if (importing) return StartResult.ImportRunning
            val now = clock()
            dir.mkdirs()
            val opened =
                try {
                    log.writer().also {
                        it.write(recordingHeader(vehicleId, now, automatic = device != null, device = device) + "\n")
                    }
                } catch (_: IOException) {
                    return StartResult.Failed
                }
            writer = opened
            opened.flush()
            this.vehicleId = vehicleId
            startedAt = now
            status = RideStatus.Recording
            stoppedAt = null
            raw.clear()
            afterAutoPause.clear()
            preview.clear()
            previewSegment = -1
            segment = 0
            segmentPoints = null
            autoPauseGap = false
            stats = LiveStats()
            autoPause = AutoPause()
            lastFixAt = null
            lastAccuracy = null
            lastSpeed = null
            automatic = device != null
            this.device = device
            interrupted = false
            disconnectedAt = null
            saving = false
            publish()
            StartResult.Started
        }

    /** A fix from the receiver; recorded while recording, used to resume while auto-paused, else ignored. */
    fun onFix(point: GpsPoint): Unit =
        synchronized(lock) {
            if (status != RideStatus.Recording && status != RideStatus.AutoPaused) return
            lastFixAt = clock()
            lastAccuracy = point.accuracy
            val accurate = (point.accuracy ?: 0.0) <= MAX_ACCURACY_METRES
            if (accurate) {
                val paused = autoPause.update(point.time, point.speed)
                when {
                    paused && status == RideStatus.Recording -> {
                        status = RideStatus.AutoPaused
                        newSegment()
                        autoPauseGap = true
                    }

                    !paused && status == RideStatus.AutoPaused -> {
                        status = RideStatus.Recording
                    }
                }
            }
            lastSpeed = if (status == RideStatus.Recording) point.speed else null
            if (status == RideStatus.Recording) record(point)
            publish()
        }

    private fun record(point: GpsPoint) {
        val points =
            segmentPoints ?: ArrayList<GpsPoint>().also {
                segmentPoints = it
                raw += it
                segmentAfterAutoPause = autoPauseGap
                autoPauseGap = false
                if (segmentAfterAutoPause) {
                    afterAutoPause += raw.lastIndex
                    append(recordingAutoPauseLine(segment))
                }
            }
        points += point
        append(recordingLine(segment, point))
        stats.add(segment, point, segmentAfterAutoPause)
        addPreview(segment, point)
    }

    /** Ends the current segment; the next recorded fix starts a new one, after a manual pause unless said otherwise. */
    private fun newSegment() {
        if (segmentPoints != null) segment++
        segmentPoints = null
        autoPauseGap = false
    }

    private var previewSegment = -1

    private fun addPreview(
        index: Int,
        point: GpsPoint,
    ) {
        if ((point.accuracy ?: 0.0) > MAX_ACCURACY_METRES) return
        if (index != previewSegment) {
            previewSegment = index
            preview += ArrayList<GpsPoint>()
        }
        val points = preview.last()
        val last = points.lastOrNull()
        if (last == null || haversineMetres(last, point) >= PREVIEW_SPACING_METRES) points += point
    }

    fun pause(): Unit =
        synchronized(lock) {
            ensureRestored()
            if (saving) return
            if (status != RideStatus.Recording && status != RideStatus.AutoPaused) return
            status = RideStatus.Paused
            newSegment()
            lastSpeed = null
            publish()
        }

    /**
     * Resumes a paused recording by the rider's hand. While its device is away this keeps recording without it:
     * a later disconnect no longer finishes the ride.
     */
    fun resume(): Unit =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value == null || status != RideStatus.Paused || saving) return
            if (disconnectedAt != null) detachDevice()
            continueRecording()
        }

    private fun continueRecording() {
        status = RideStatus.Recording
        autoPause = AutoPause()
        interrupted = false
        if (disconnectedAt != null) append(recordingWaitLine(null))
        disconnectedAt = null
        newSegment()
        publish()
    }

    private fun detachDevice() {
        device = null
        append(recordingDeviceLine(null))
    }

    /** Moves the recording to another vehicle; saved with it, and logged, so a restart keeps it. */
    fun changeVehicle(vehicleId: Long): Unit =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value == null || status == RideStatus.Stopped || saving || vehicleId == this.vehicleId) {
                return
            }
            this.vehicleId = vehicleId
            append(recordingVehicleLine(vehicleId))
            publish()
        }

    /**
     * The device [address] disconnected: when it started this recording, stops listening at once (like a manual
     * pause, so the gap adds no distance) and marks the time; true then. A ride started by hand or by another
     * device goes on.
     */
    fun disconnect(address: String): Boolean =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value == null || status == RideStatus.Stopped || saving || device != address) return false
            if (disconnectedAt != null) return true
            if (status != RideStatus.Paused) {
                status = RideStatus.Paused
                newSegment()
            }
            lastSpeed = null
            val now = clock()
            disconnectedAt = now
            append(recordingWaitLine(now))
            publish()
            true
        }

    /**
     * The device [address] connected again: a paused recording it started (waiting after a disconnect, cut off by
     * the app being closed, or paused by hand) continues, the gap a pause. True when it did.
     */
    fun reconnect(address: String): Boolean =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value == null || status != RideStatus.Paused || saving || device != address) return false
            continueRecording()
            true
        }

    /** "Keep recording" after a disconnect: goes on as a recording without a device, which no disconnect ends. */
    fun keepRecording(): Unit =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value == null || disconnectedAt == null || saving) return
            detachDevice()
            continueRecording()
        }

    /** Stops recording; the ride then waits to be saved (the finish form) or discarded. */
    fun stop(): Unit =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value == null || status == RideStatus.Stopped || saving) return
            stopNow()
        }

    /**
     * Marks the waiting automatic recording as being saved, when it still waits since [disconnectedAt] (null: a
     * recording cut off by the app being closed, not waiting); false, and nothing marked, otherwise. It then ends
     * with [clear], or [saveFailed].
     */
    fun beginSave(disconnectedAt: Instant?): Boolean =
        synchronized(lock) {
            ensureRestored()
            if (mutableState.value == null || status == RideStatus.Stopped || saving) return false
            val waiting = if (disconnectedAt == null) interrupted else this.disconnectedAt == disconnectedAt
            if (!waiting) return false
            saving = true
            publish()
            true
        }

    /** The save begun with [beginSave] failed: the recording is stopped, so it waits for the finish form. */
    fun saveFailed(): Unit =
        synchronized(lock) {
            if (!saving) return
            saving = false
            stopNow()
        }

    private fun stopNow() {
        val now = clock()
        status = RideStatus.Stopped
        disconnectedAt = null
        stoppedAt = now
        lastSpeed = null
        append(recordingStopLine(now))
        publish()
    }

    /** The raw fixes so far, by segment. */
    fun rawTrack(): Track = synchronized(lock) { raw.map { it.toList() } }

    /** The indices in [rawTrack] of the segments that began after an auto-pause. */
    fun segmentsAfterAutoPause(): Set<Int> = synchronized(lock) { afterAutoPause.toSet() }

    /** Ends the recording for good (saved or discarded) and deletes its log. */
    fun clear() =
        synchronized(lock) {
            ensureRestored()
            try {
                writer?.close()
            } catch (_: IOException) {
                // Deleted next anyway
            }
            writer = null
            log.delete()
            raw.clear()
            afterAutoPause.clear()
            preview.clear()
            previewSegment = -1
            segmentPoints = null
            saving = false
            disconnectedAt = null
            interrupted = false
            mutableState.value = null
        }

    /** Appends a line to the log and pushes it to the file system, so a crash keeps it. */
    private fun append(line: String) {
        try {
            val out = writer ?: java.io.FileWriter(log, true).also { writer = it }
            out.write(line)
            out.write("\n")
            out.flush()
        } catch (_: IOException) {
            // A full or failing disk: the recording goes on in memory and is still saved on stop
        }
    }

    private fun publish() {
        mutableState.value =
            LiveRide(
                vehicleId = vehicleId,
                startedAt = startedAt,
                status = status,
                distanceMetres = stats.distanceMetres,
                movingTime = stats.movingTime,
                averageSpeedMps = stats.averageSpeedMps,
                maxSpeedMps = stats.maxSpeedMps,
                speedMps = lastSpeed,
                lastFixAt = lastFixAt,
                lastAccuracyMetres = lastAccuracy,
                preview = preview.map { it.toList() },
                stoppedAt = stoppedAt,
                automatic = automatic,
                device = device,
                interrupted = interrupted,
                disconnectedAt = disconnectedAt,
                saving = saving,
            )
    }
}
