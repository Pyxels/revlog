package de.revlog.app.recording

import de.revlog.app.ride.GpsPoint
import de.revlog.app.ride.parseRecording
import de.revlog.app.ride.rideStats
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
    fun `the crawl across an auto-pause counts in the live distance, also after a restart`() {
        val dir = temp.newFolder()
        val recorder = recorder(dir)
        recorder.start(1)
        recorder.feed(0L..4)
        recorder.feed(5L..10, speed = 0.5)
        assertEquals(RideStatus.AutoPaused, recorder.state.value!!.status)
        // Crawling at 0.5 m/s is not recorded; the resuming fix opens the next segment
        recorder.feed(11L..20, speed = 0.5)
        recorder.feed(21L..25)
        recorder.feed(26L..32, speed = 0.5)
        assertEquals(RideStatus.AutoPaused, recorder.state.value!!.status)
        assertEquals(setOf(1), recorder.segmentsAfterAutoPause())
        assertEquals("a,1,e", logOf(dir).first { it.startsWith("a,") })
        val saved = rideStats(recorder.rawTrack(), recorder.segmentsAfterAutoPause())
        // 0..4 at 10 m a second, then the line from second 9 to 21 at 10 m a second, then 21..25
        assertEquals(40.0 + 120.0 + 40.0, saved.distanceMetres, 0.5)
        assertEquals(saved.distanceMetres, recorder.state.value!!.distanceMetres, 1e-6)
        // The process dies during the auto-pause: the log gives the same ride
        val restored = recorder(dir)
        restored.restore()
        assertEquals(recorder.rawTrack(), restored.rawTrack())
        assertEquals(setOf(1), restored.segmentsAfterAutoPause())
        assertEquals(saved, rideStats(restored.rawTrack(), restored.segmentsAfterAutoPause()))
        assertEquals(saved.distanceMetres, restored.state.value!!.distanceMetres, 1e-6)
        // Resuming it is a manual resume: nothing is measured across that gap
        restored.resume()
        restored.feed(60L..62)
        assertEquals(setOf(1), restored.segmentsAfterAutoPause())
        assertEquals(saved.distanceMetres + 20.0, restored.state.value!!.distanceMetres, 0.5)
    }

    @Test
    fun `an auto-pause line whose fix was cut off never marks a later segment`() {
        val dir = temp.newFolder()
        val first = recorder(dir)
        first.start(1)
        first.feed(0L..2)
        // The process dies right after the auto-pause line of segment 1, before its fix
        File(dir, "ride.log").appendText("a,1,e\n")
        val second = recorder(dir)
        second.restore()
        second.resume()
        second.feed(30L..32)
        second.pause()
        assertTrue(logOf(dir).last().startsWith("p,2,"))
        val third = recorder(dir)
        third.restore()
        assertEquals(listOf(3, 3), third.rawTrack().map { it.size })
        assertEquals(emptySet<Int>(), third.segmentsAfterAutoPause())
        assertEquals(40.0, third.state.value!!.distanceMetres, 0.5)
    }

    @Test
    fun `a manual pause during an auto-pause makes the gap a manual one`() {
        val dir = temp.newFolder()
        val recorder = recorder(dir)
        recorder.start(1)
        recorder.feed(0L..4)
        recorder.feed(5L..10, speed = 0.5)
        assertEquals(RideStatus.AutoPaused, recorder.state.value!!.status)
        recorder.pause()
        recorder.resume()
        recorder.feed(30L..32)
        assertEquals(listOf(10, 3), recorder.rawTrack().map { it.size })
        assertEquals(emptySet<Int>(), recorder.segmentsAfterAutoPause())
        assertTrue(logOf(dir).none { it.startsWith("a,") })
        assertEquals(60.0, recorder.state.value!!.distanceMetres, 0.5)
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

    private val device = "00:1A:7D:DA:71:13"

    @Test
    fun `a disconnect stops recording at once and a reconnect continues with the gap as a pause`() {
        val recorder = recorder(temp.newFolder())
        recorder.start(1, device = device)
        assertTrue(recorder.state.value!!.automatic)
        recorder.feed(0L..4)
        now = t0.plusSeconds(5)
        assertTrue(recorder.disconnect(device))
        val waiting = recorder.state.value!!
        assertEquals(RideStatus.Paused, waiting.status)
        assertEquals(t0.plusSeconds(5), waiting.disconnectedAt)
        // Nothing is recorded meanwhile
        recorder.feed(6L..10)
        // Back 1 km further on: the gap adds no distance, like a manual pause
        assertTrue(recorder.reconnect(device))
        assertEquals(RideStatus.Recording, recorder.state.value!!.status)
        assertNull(recorder.state.value!!.disconnectedAt)
        recorder.feed(100L..102)
        assertEquals(listOf(5, 3), recorder.rawTrack().map { it.size })
        assertEquals(emptySet<Int>(), recorder.segmentsAfterAutoPause())
        assertEquals(40.0 + 20.0, recorder.state.value!!.distanceMetres, 0.5)
        val saved = rideStats(recorder.rawTrack(), recorder.segmentsAfterAutoPause())
        assertEquals(60.0, saved.distanceMetres, 0.5)
    }

    @Test
    fun `a disconnect leaves a ride by hand or of another device alone`() {
        val byHand = recorder(temp.newFolder())
        byHand.start(1)
        byHand.feed(0L..2)
        assertEquals(false, byHand.disconnect(device))
        assertEquals(RideStatus.Recording, byHand.state.value!!.status)
        val other = recorder(temp.newFolder())
        other.start(1, device = "F4:5C:89:0B:2E:61")
        assertEquals(false, other.disconnect(device))
        assertEquals(false, other.reconnect(device))
        assertEquals(RideStatus.Recording, other.state.value!!.status)
    }

    @Test
    fun `keep recording goes on without the device, so a later disconnect does not count`() {
        val recorder = recorder(temp.newFolder())
        recorder.start(1, device = device)
        recorder.feed(0L..2)
        recorder.disconnect(device)
        recorder.keepRecording()
        val ride = recorder.state.value!!
        assertEquals(RideStatus.Recording, ride.status)
        assertNull(ride.device)
        assertNull(ride.disconnectedAt)
        assertTrue(ride.automatic)
        assertEquals(false, recorder.disconnect(device))
    }

    @Test
    fun `resuming by hand while the device is away also keeps recording without it`() {
        val recorder = recorder(temp.newFolder())
        recorder.start(1, device = device)
        recorder.disconnect(device)
        recorder.resume()
        assertNull(recorder.state.value!!.device)
        assertEquals(RideStatus.Recording, recorder.state.value!!.status)
    }

    @Test
    fun `an automatic recording comes back interrupted with its device and vehicle`() {
        val dir = temp.newFolder()
        val recorder = recorder(dir)
        recorder.start(1, device = device)
        recorder.feed(0L..2)
        recorder.changeVehicle(2)
        assertEquals(2L, recorder.state.value!!.vehicleId)
        val restored = recorder(dir)
        restored.restore()
        val ride = restored.state.value!!
        assertEquals(2L, ride.vehicleId)
        assertTrue(ride.automatic)
        assertEquals(device, ride.device)
        assertTrue(ride.interrupted)
        assertEquals(RideStatus.Paused, ride.status)
        // Its device connecting again resumes it
        assertTrue(restored.reconnect(device))
        assertEquals(false, restored.state.value!!.interrupted)
        assertEquals(RideStatus.Recording, restored.state.value!!.status)
    }

    @Test
    fun `stopping clears the wait for the device`() {
        val recorder = recorder(temp.newFolder())
        recorder.start(1, device = device)
        recorder.disconnect(device)
        recorder.stop()
        assertNull(recorder.state.value!!.disconnectedAt)
        assertEquals(false, recorder.reconnect(device))
    }

    @Test
    fun `a wait for the device comes back from the log, ended by a reconnect or keep recording`() {
        val dir = temp.newFolder()
        val recorder = recorder(dir)
        recorder.start(1, device = device)
        recorder.feed(0L..2)
        now = t0.plusSeconds(5)
        recorder.disconnect(device)
        val restored = recorder(dir)
        restored.restore()
        assertEquals(t0.plusSeconds(5), restored.state.value!!.disconnectedAt)
        assertTrue(restored.state.value!!.interrupted)
        // Back within the wait: resumes, and the log no longer waits
        assertTrue(restored.reconnect(device))
        val again = recorder(dir)
        again.restore()
        assertNull(again.state.value!!.disconnectedAt)
    }

    @Test
    fun `while saving by itself the recording cannot be stopped or changed, a failed save stops it`() {
        val recorder = recorder(temp.newFolder())
        recorder.start(1, device = device)
        recorder.feed(0L..2)
        now = t0.plusSeconds(5)
        recorder.disconnect(device)
        // Only the save for this very wait begins
        assertEquals(false, recorder.beginSave(t0))
        assertTrue(recorder.beginSave(t0.plusSeconds(5)))
        assertTrue(recorder.state.value!!.saving)
        assertEquals(false, recorder.beginSave(t0.plusSeconds(5)))
        recorder.stop()
        recorder.resume()
        recorder.keepRecording()
        recorder.changeVehicle(2)
        val ride = recorder.state.value!!
        assertEquals(RideStatus.Paused, ride.status)
        assertEquals(1L, ride.vehicleId)
        recorder.saveFailed()
        assertEquals(RideStatus.Stopped, recorder.state.value!!.status)
        assertEquals(false, recorder.state.value!!.saving)
    }
}
