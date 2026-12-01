package de.revlog.app.recording

import de.revlog.app.ride.GpsPoint
import de.revlog.app.ride.parseRecording
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant

class RideRecorderTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val t0 = Instant.parse("2026-06-01T10:00:00Z")
    private var now = t0

    private fun recorder(dir: File) = RideRecorder(dir) { now }

    /** A fix [second] seconds after the start, [second] * 10 m north, at [speed] m/s. */
    private fun fix(
        second: Long,
        speed: Double = 10.0,
        accuracy: Double? = 5.0,
    ) = GpsPoint(t0.plusSeconds(second), 48.0 + second * 10 / 111_195.0, 11.0, speed = speed, accuracy = accuracy)

    private fun RideRecorder.feed(
        seconds: LongRange,
        speed: Double = 10.0,
        accuracy: Double? = 5.0,
    ) = seconds.forEach {
        now = t0.plusSeconds(it)
        onFix(fix(it, speed, accuracy))
    }

    private fun logOf(dir: File) = File(dir, "ride.log").readLines()

    @Test
    fun `a manual pause ends the segment, resume starts the next`() {
        val recorder = recorder(temp.newFolder())
        assertEquals(StartResult.Started, recorder.start(1))
        recorder.feed(0L..2)
        recorder.pause()
        assertEquals(RideStatus.Paused, recorder.state.value!!.status)
        // Fixes while paused are not recorded
        recorder.feed(3L..4)
        recorder.resume()
        recorder.feed(10L..11)
        val track = recorder.rawTrack()
        assertEquals(listOf(3, 2), track.map { it.size })
        assertEquals(t0.plusSeconds(10), track[1].first().time)
    }

    @Test
    fun `standing still auto-pauses, the resuming fix opens the next segment`() {
        val recorder = recorder(temp.newFolder())
        recorder.start(1)
        recorder.feed(0L..4)
        recorder.feed(5L..10, speed = 0.2)
        assertEquals(RideStatus.AutoPaused, recorder.state.value!!.status)
        recorder.feed(11L..11, speed = 0.5)
        assertEquals(RideStatus.AutoPaused, recorder.state.value!!.status)
        recorder.feed(12L..13, speed = 3.0)
        assertEquals(RideStatus.Recording, recorder.state.value!!.status)
        val track = recorder.rawTrack()
        // Still fixes count until the pause sets in; the pausing fix and those while paused do not
        assertEquals((0L..9).map { t0.plusSeconds(it) }, track[0].map { it.time })
        assertEquals(listOf(t0.plusSeconds(12), t0.plusSeconds(13)), track[1].map { it.time })
    }

    @Test
    fun `fixes worse than 30 m do not drive auto-pause but are recorded`() {
        val recorder = recorder(temp.newFolder())
        recorder.start(1)
        recorder.feed(0L..1)
        recorder.feed(2L..12, speed = 0.2, accuracy = 50.0)
        assertEquals(RideStatus.Recording, recorder.state.value!!.status)
        assertEquals(13, recorder.rawTrack().single().size)
        assertEquals(50.0, recorder.state.value!!.lastAccuracyMetres!!, 0.0)
    }

    @Test
    fun `a running recording comes back paused and continues above the logged segments`() {
        val dir = temp.newFolder()
        val first = recorder(dir)
        first.start(4)
        first.feed(0L..2)
        first.pause()
        first.resume()
        first.feed(5L..6)
        first.pause()
        // The process dies; a new one reads the log
        val second = recorder(dir)
        second.restore()
        val restored = second.state.value!!
        assertEquals(RideStatus.Paused, restored.status)
        assertEquals(4L, restored.vehicleId)
        assertEquals(t0, restored.startedAt)
        assertEquals(listOf(3, 2), second.rawTrack().map { it.size })
        second.resume()
        second.feed(20L..20)
        assertTrue(logOf(dir).last().startsWith("p,2,"))
        assertEquals(listOf(3, 2, 1), parseRecording(logOf(dir).asSequence())!!.track.map { it.size })
        // A recording that exists is not replaced
        assertEquals(StartResult.Exists, second.start(9))
    }

    @Test
    fun `a stopped recording writes the stop line and comes back stopped`() {
        val dir = temp.newFolder()
        val first = recorder(dir)
        first.start(1)
        first.feed(0L..3)
        now = t0.plusSeconds(30)
        first.stop()
        assertEquals("stop,${t0.plusSeconds(30).toEpochMilli()},e", logOf(dir).last())
        val second = recorder(dir)
        second.restore()
        assertEquals(RideStatus.Stopped, second.state.value!!.status)
        assertEquals(t0.plusSeconds(30), second.state.value!!.stoppedAt)
        second.clear()
        assertNull(second.state.value)
        assertTrue(!File(dir, "ride.log").exists())
    }

    @Test
    fun `no recording starts while an import runs, and no import while one records`() {
        val recorder = recorder(temp.newFolder())
        assertTrue(recorder.beginImport())
        assertEquals(StartResult.ImportRunning, recorder.start(1))
        recorder.endImport()
        assertEquals(StartResult.Started, recorder.start(1))
        assertTrue(!recorder.beginImport())
    }
}
