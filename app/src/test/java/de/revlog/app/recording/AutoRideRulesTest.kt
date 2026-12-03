package de.revlog.app.recording

import de.revlog.app.data.RideTrigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

class AutoRideRulesTest {
    private val address = "00:1A:7D:DA:71:13"
    private val trigger = RideTrigger(id = 1, address = address, name = "Helmet", vehicleId = 2)

    private fun ride(
        status: RideStatus = RideStatus.Recording,
        device: String? = address,
        interrupted: Boolean = false,
        disconnectedAt: Instant? = null,
        saving: Boolean = false,
    ) = LiveRide(
        vehicleId = 2,
        startedAt = Instant.EPOCH,
        status = status,
        distanceMetres = 0.0,
        movingTime = Duration.ZERO,
        averageSpeedMps = null,
        maxSpeedMps = null,
        speedMps = null,
        lastFixAt = null,
        lastAccuracyMetres = null,
        preview = emptyList(),
        stoppedAt = null,
        automatic = device != null,
        device = device,
        interrupted = interrupted,
        disconnectedAt = disconnectedAt,
        saving = saving,
    )

    private fun connect(
        enabled: Boolean = true,
        trigger: RideTrigger? = this.trigger,
        checklist: Boolean = true,
        ride: LiveRide? = null,
        active: List<Long> = listOf(1, 2, 3),
        last: Long? = 3,
    ) = connectAction(address, enabled, trigger, checklist, ride, active, last)

    @Test
    fun `a device that is on starts a recording for its vehicle`() {
        assertEquals(ConnectAction.Start(2), connect())
    }

    @Test
    fun `nothing happens while switched off or for a device that is off`() {
        assertEquals(ConnectAction.Ignore, connect(enabled = false))
        assertEquals(ConnectAction.Ignore, connect(trigger = null))
        // Not even the checklist notice
        assertEquals(ConnectAction.Ignore, connect(enabled = false, checklist = false))
    }

    @Test
    fun `a missing checklist item starts nothing`() {
        assertEquals(ConnectAction.ChecklistMissing, connect(checklist = false))
        assertEquals(ConnectAction.ChecklistMissing, connect(checklist = false, ride = ride(RideStatus.Paused)))
    }

    @Test
    fun `another recording, or one waiting to be saved, is in the way`() {
        assertEquals(ConnectAction.Busy, connect(ride = ride(device = null)))
        assertEquals(ConnectAction.Busy, connect(ride = ride(device = "F4:5C:89:0B:2E:61")))
        assertEquals(ConnectAction.Busy, connect(ride = ride(RideStatus.Stopped)))
    }

    @Test
    fun `the device's own paused recording resumes and its running one is left alone`() {
        assertEquals(ConnectAction.Resume, connect(ride = ride(RideStatus.Paused)))
        assertEquals(ConnectAction.Resume, connect(ride = ride(RideStatus.Paused, interrupted = true)))
        assertEquals(ConnectAction.Ignore, connect(ride = ride(RideStatus.Recording)))
        assertEquals(ConnectAction.Ignore, connect(ride = ride(RideStatus.AutoPaused)))
    }

    @Test
    fun `an archived or missing vehicle falls back to the last used one, then the first`() {
        assertEquals(2L, resolveVehicle(2, listOf(1, 2, 3), 3))
        assertEquals(3L, resolveVehicle(9, listOf(1, 2, 3), 3))
        assertEquals(3L, resolveVehicle(null, listOf(1, 2, 3), 3))
        assertEquals(1L, resolveVehicle(null, listOf(1, 2, 3), 9))
        assertEquals(1L, resolveVehicle(9, listOf(1, 2, 3), null))
        assertNull(resolveVehicle(2, emptyList(), 2))
        assertEquals(ConnectAction.Ignore, connect(active = emptyList()))
    }

    @Test
    fun `a disconnect waits, saves an interrupted recording at once, and leaves other rides alone`() {
        assertEquals(DisconnectAction.Wait, disconnectAction(address, ride()))
        assertEquals(DisconnectAction.Wait, disconnectAction(address, ride(RideStatus.Paused)))
        assertEquals(DisconnectAction.Save, disconnectAction(address, ride(RideStatus.Paused, interrupted = true)))
        assertEquals(DisconnectAction.Ignore, disconnectAction(address, null))
        assertEquals(DisconnectAction.Ignore, disconnectAction(address, ride(device = null)))
        assertEquals(DisconnectAction.Ignore, disconnectAction(address, ride(device = "F4:5C:89:0B:2E:61")))
        assertEquals(DisconnectAction.Ignore, disconnectAction(address, ride(RideStatus.Stopped)))
        // Already waiting, also when it came back from the log: the first disconnect counts
        val waiting = ride(RideStatus.Paused, interrupted = true, disconnectedAt = Instant.EPOCH)
        assertEquals(DisconnectAction.Ignore, disconnectAction(address, waiting))
    }

    @Test
    fun `a wait that ran out is due to be saved, one still running is not`() {
        val at = Instant.parse("2026-06-01T10:00:00Z")
        val waiting = ride(RideStatus.Paused, interrupted = true, disconnectedAt = at)
        assertNull(expiredWait(waiting, at.plusSeconds(119)))
        assertEquals(at, expiredWait(waiting, at.plusSeconds(120)))
        assertEquals(at, expiredWait(waiting, at.plus(Duration.ofHours(5))))
        assertNull(expiredWait(ride(RideStatus.Paused), at.plusSeconds(600)))
        assertNull(expiredWait(waiting.copy(saving = true), at.plusSeconds(600)))
        assertNull(expiredWait(null, at))
    }

    @Test
    fun `an automatic ride under 300 m is discarded`() {
        assertEquals(false, keepsAutomaticRide(0.0))
        assertEquals(false, keepsAutomaticRide(299.9))
        assertEquals(true, keepsAutomaticRide(300.0))
        assertEquals(true, keepsAutomaticRide(12_400.0))
    }
}
