package de.revlog.app.ride

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin

class RecordingTest {
    private val t0 = Instant.parse("2026-06-01T10:00:00Z")
    private val metresPerDegree = Math.toRadians(1.0) * 6_371_000.0

    private fun point(
        second: Long,
        x: Double,
        y: Double,
        speed: Double? = null,
        accuracy: Double? = null,
        elevation: Double? = null,
        verticalAccuracy: Double? = null,
    ) = GpsPoint(
        time = t0.plusSeconds(second),
        lat = 48.0 + y / metresPerDegree,
        lon = 11.0 + x / (metresPerDegree * cos(Math.toRadians(48.0))),
        elevation = elevation,
        speed = speed,
        accuracy = accuracy,
        verticalAccuracy = verticalAccuracy,
    )

    private fun log(vararg lines: String) = parseRecording(lines.asSequence())

    @Test
    fun `a log reads back the fixes by segment, exactly`() {
        val a = point(0, 0.0, 0.0, speed = 12.5, accuracy = 4.2, elevation = 312.25, verticalAccuracy = 6.5)
        val b = point(1, 0.0, 12.5)
        val c = point(30, 0.0, 400.0, speed = 3.0)
        val recovered =
            log(
                recordingHeader(7, t0),
                recordingLine(0, a),
                recordingLine(0, b),
                recordingLine(2, c),
            )!!
        assertEquals(7L, recovered.vehicleId)
        assertEquals(t0, recovered.startedAt)
        assertEquals(listOf(listOf(a, b), listOf(c)), recovered.track)
        assertNull(recovered.stoppedAt)
        assertEquals(2, recovered.lastSegment)
        assertEquals(emptySet<Int>(), recovered.afterAutoPause)
    }

    @Test
    fun `segments after an auto-pause are read back by their index in the track`() {
        val recovered =
            log(
                recordingHeader(1, t0),
                recordingLine(0, point(0, 0.0, 0.0)),
                recordingLine(1, point(10, 0.0, 50.0)),
                // Segment 2 was cut off before its first fix
                recordingAutoPauseLine(2),
                recordingAutoPauseLine(3),
                recordingLine(3, point(30, 0.0, 100.0)),
                recordingAutoPauseLine(4),
                recordingLine(4, point(50, 0.0, 150.0)),
            )!!
        assertEquals(4, recovered.track.size)
        assertEquals(setOf(2, 3), recovered.afterAutoPause)
    }

    @Test
    fun `a resumed recording continues above an auto-pause line without fixes`() {
        val recovered =
            log(recordingHeader(1, t0), recordingLine(0, point(0, 0.0, 0.0)), recordingAutoPauseLine(1))!!
        assertEquals(1, recovered.lastSegment)
        assertEquals(emptySet<Int>(), recovered.afterAutoPause)
    }

    @Test
    fun `a version 1 log from before an update is still read`() {
        val recovered =
            log(
                "revlog-recording,1,5,${t0.toEpochMilli()}",
                "p,0,${t0.toEpochMilli()},48.0,11.0,512.5,3.25,4.0,e",
                "p,0,${t0.plusSeconds(1).toEpochMilli()},48.0001,11.0,,,,e",
            )!!
        assertEquals(5L, recovered.vehicleId)
        val (first, second) = recovered.track.single()
        assertEquals(GpsPoint(t0, 48.0, 11.0, 512.5, 3.25, 4.0), first)
        assertNull(second.elevation)
        assertNull(second.verticalAccuracy)
    }

    @Test
    fun `a version 2 log is a recording by hand`() {
        val recovered = log("revlog-recording,2,5,${t0.toEpochMilli()}", recordingLine(0, point(0, 0.0, 0.0)))!!
        assertEquals(5L, recovered.vehicleId)
        assertEquals(false, recovered.automatic)
        assertNull(recovered.device)
    }

    @Test
    fun `an automatic recording keeps its device, a changed vehicle and a dropped device`() {
        val header = recordingHeader(1, t0, automatic = true, device = "00:1A:7D:DA:71:13")
        val started = log(header)!!
        assertEquals(true, started.automatic)
        assertEquals("00:1A:7D:DA:71:13", started.device)
        val changed = log(header, recordingVehicleLine(4), recordingDeviceLine(null))!!
        assertEquals(4L, changed.vehicleId)
        assertEquals(true, changed.automatic)
        assertNull(changed.device)
    }

    @Test
    fun `a stop line marks the recording as stopped`() {
        val recovered =
            log(
                recordingHeader(1, t0),
                recordingLine(0, point(0, 0.0, 0.0)),
                recordingStopLine(t0.plusSeconds(9)),
            )!!
        assertEquals(t0.plusSeconds(9), recovered.stoppedAt)
    }

    @Test
    fun `a line cut off by a crash and other broken lines are skipped`() {
        val good = point(0, 0.0, 0.0, speed = 5.0)
        val full = recordingLine(0, point(1, 0.0, 5.0, speed = 5.0, accuracy = 3.0))
        val recovered =
            log(
                recordingHeader(1, t0),
                recordingLine(0, good),
                "p,0,1780308001000,48.0000",
                "p,x,1780308001000,48.0,11.0,,,,e",
                "p,0,1780308001000,48.0,11.0,abc,,,e",
                "p,-1,1780308001000,48.0,11.0,,,,e",
                "p,0,1780308001000,48.0,11.0,,,",
                "p,0,1780308001000,48.0,11.0,,,,x,e",
                "p,0,1780308001000,48.0,11.0,,,,,,e",
                "a,x,e",
                "nonsense",
                // Cut off: still numbers, but without the end field
                full.dropLast(5),
            )!!
        assertEquals(listOf(listOf(good)), recovered.track)
        assertEquals(0, recovered.lastSegment)
    }

    @Test
    fun `without a readable header there is nothing to recover`() {
        assertNull(log())
        assertNull(log("revlog-recording,3,1,0"))
        assertNull(log("revlog-recording,1,0,0"))
        assertNull(log("revlog-recording,1,1"))
        assertNull(log(recordingLine(0, point(0, 0.0, 0.0))))
        // A header alone is a recording without fixes
        val empty = log(recordingHeader(3, t0))!!
        assertEquals(emptyList<List<GpsPoint>>(), empty.track)
        assertEquals(-1, empty.lastSegment)
    }

    @Test
    fun `live figures match the saved stats`() {
        // A winding ride with a pause, a jitter spike, an inaccurate fix and standing still
        val first =
            List(120) { i ->
                val angle = i / 20.0
                point(i.toLong(), 300 * sin(angle), 300 * (1 - cos(angle)) + i * 2.0, speed = 8.0 + (i % 7))
            } + point(120, 50.0, 50.0, speed = 80.0, accuracy = 60.0) +
                List(10) { point(121L + it, 0.0, 500.0, speed = 0.2) }
        val second = List(60) { i -> point(300L + i, 500.0 + i * 11.0, 600.0, speed = if (i == 30) 45.0 else 11.0) }
        // Crawled on during an auto-pause
        val third = List(30) { i -> point(400L + i, 1_200.0 + i * 9.0, 650.0, speed = 9.0) }
        val track = listOf(first, second, third)
        val live = LiveStats()
        track.forEachIndexed { segment, points -> points.forEach { live.add(segment, it, segment == 2) } }
        val saved = rideStats(track, afterAutoPause = setOf(2))
        assertTrue(saved.distanceMetres > rideStats(track).distanceMetres + 50)
        assertEquals(saved.distanceMetres, live.distanceMetres, 1e-6)
        assertEquals(saved.movingTime, live.movingTime)
        assertEquals(saved.averageSpeedMps!!, live.averageSpeedMps!!, 1e-9)
        assertEquals(saved.maxSpeedMps!!, live.maxSpeedMps!!, 1e-9)
    }

    @Test
    fun `live max speed of a short segment is its lower median, like the saved one`() {
        val live = LiveStats()
        assertNull(live.maxSpeedMps)
        // A spike first: in a segment of three speeds it does not count
        val short = listOf(30.0, 10.0, 10.0).mapIndexed { i, speed -> point(i.toLong(), 0.0, i * 10.0, speed = speed) }
        short.forEach { live.add(0, it) }
        assertEquals(rideStats(listOf(short)).maxSpeedMps, live.maxSpeedMps)
        assertEquals(10.0, live.maxSpeedMps!!, 0.0)
    }
}
