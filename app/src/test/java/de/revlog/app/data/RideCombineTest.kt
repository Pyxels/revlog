package de.revlog.app.data

import de.revlog.app.ride.GpsPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RideCombineTest {
    private val day = LocalDate.parse("2026-12-01")
    private val noon = Instant.parse("2026-12-01T12:00:00Z")

    private fun ride(
        id: Long,
        startMinute: Long,
        endMinute: Long,
        manual: Boolean = false,
        date: LocalDate = day,
    ) = Ride(
        id = id,
        vehicleId = 1,
        date = date,
        manual = manual,
        distanceMetres = 10_000,
        startedAt = if (manual) null else noon.plusSeconds(startMinute * 60),
        endedAt = if (manual) null else noon.plusSeconds(endMinute * 60),
        durationSeconds = if (manual) null else (endMinute - startMinute) * 60,
        movingSeconds = if (manual) null else (endMinute - startMinute) * 60 - 60,
    )

    private fun point(minute: Long) = GpsPoint(noon.plusSeconds(minute * 60), 50.0 + minute / 1000.0, 10.0)

    @Test
    fun `figures add up, max speed is the larger and the average is recomputed`() {
        val first =
            ride(1, 0, 30).copy(
                maxSpeedMps = 30.0,
                elevationGainMetres = 120,
                automatic = true,
                title = "Morning ride",
                notes = "Out",
                readingId = 11,
            )
        val second =
            ride(2, 40, 60).copy(
                distanceMetres = 5_000,
                maxSpeedMps = 35.0,
                elevationGainMetres = null,
                title = "Afternoon ride",
                notes = "Back",
                readingId = 12,
            )

        val combined = combinedRide(first, second, emptyList(), emptyList(), CombineChoice()).ride

        assertEquals(1L, combined.id)
        assertEquals(15_000L, combined.distanceMetres)
        assertEquals(noon, combined.startedAt)
        assertEquals(noon.plusSeconds(3_600), combined.endedAt)
        assertEquals(3_600L, combined.durationSeconds)
        assertEquals(29L * 60 + 19 * 60, combined.movingSeconds)
        assertEquals(15_000.0 / (48 * 60), combined.averageSpeedMps!!, 1e-9)
        assertEquals(35.0, combined.maxSpeedMps!!, 0.0)
        assertEquals(120, combined.elevationGainMetres)
        assertTrue(combined.automatic)
        assertEquals("Morning ride", combined.title)
        assertEquals("Out\n\nBack", combined.notes)
        assertEquals(12L, combined.readingId)
    }

    @Test
    fun `picks take title, note and reading from either ride, falling back when the picked one has none`() {
        val first = ride(1, 0, 30).copy(title = "A", notes = "Out", readingId = 11)
        val second = ride(2, 40, 60).copy(title = "B", notes = " ", readingId = null)
        val choice = CombineChoice(title = CombinePick.Second, note = CombinePick.Second, reading = CombinePick.Second)

        val combined = combinedRide(first, second, emptyList(), emptyList(), choice).ride

        assertEquals("B", combined.title)
        assertEquals("Out", combined.notes)
        assertEquals(11L, combined.readingId)
        assertEquals("Out", combinedRide(first, second, emptyList(), emptyList(), CombineChoice()).ride.notes)
        assertNull(combinedRide(ride(1, 0, 30), ride(2, 40, 60), emptyList(), emptyList(), CombineChoice()).ride.notes)
    }

    @Test
    fun `both notes are joined only while they fit in a note, else the first's is taken`() {
        val long = "x".repeat(RIDE_NOTE_MAX_LENGTH - 3)
        val first = ride(1, 0, 30).copy(notes = long)
        val choice = CombineChoice(note = CombinePick.Both)

        assertEquals(
            "$long\n\ny",
            combinedRide(first, ride(2, 40, 60).copy(notes = "y"), emptyList(), emptyList(), choice).ride.notes,
        )
        assertEquals(
            long,
            combinedRide(first, ride(2, 40, 60).copy(notes = "yz"), emptyList(), emptyList(), choice).ride.notes,
        )
    }

    @Test
    fun `moving time stays within the duration of overlapping rides`() {
        val combined = combinedRide(ride(1, 0, 30), ride(2, 10, 20), emptyList(), emptyList(), CombineChoice()).ride

        assertEquals(1_800L, combined.durationSeconds)
        assertEquals(1_800L, combined.movingSeconds)
    }

    @Test
    fun `the tracks join with the second's segments after the first's, the gap a pause`() {
        val firstTrack = listOf(listOf(point(0), point(10)), listOf(point(20), point(30)))
        val secondTrack = listOf(listOf(point(40), point(60)))

        val combined = combinedRide(ride(1, 0, 30), ride(2, 40, 60), firstTrack, secondTrack, CombineChoice())
        val rows = combined.track.toTrackPoints(rideId = 1)

        assertEquals(listOf(0, 0, 1, 1, 2, 2), rows.map { it.segment })
        assertEquals((firstTrack + secondTrack).flatten().map { it.time }, rows.map { it.time })
        val withoutFirstTrack = combinedRide(ride(1, 0, 30), ride(2, 40, 60), emptyList(), secondTrack, CombineChoice())
        assertEquals(listOf(0, 0), withoutFirstTrack.track.toTrackPoints(rideId = 1).map { it.segment })
    }

    @Test
    fun `only the next ride in the list's order counts, and only when both are recorded`() {
        val first = ride(1, 0, 30)
        val second = ride(2, 40, 60)
        val later = ride(3, 90, 100)
        val manualNextDay = ride(4, 0, 0, manual = true, date = day.plusDays(1))
        val recordedNextDay = ride(5, 0, 10, date = day.plusDays(1)).copy(startedAt = noon.plusSeconds(86_400))

        assertEquals(second, nextCombinable(listOf(later, second, first), first))
        assertNull(nextCombinable(listOf(first, second), second))
        assertNull(nextCombinable(listOf(later, manualNextDay, recordedNextDay), later))
        assertNull(nextCombinable(listOf(first, second), first.copy(manual = true)))
        // A manual ride on the same day sorts before the recorded ones, so it does not come between them
        assertEquals(second, nextCombinable(listOf(first, second, ride(6, 0, 0, manual = true)), first))
    }

    @Test
    fun `joined notes leave out blank ones`() {
        assertEquals("a\n\nb", joinedNotes("a", "b"))
        assertEquals("b", joinedNotes(" ", "b"))
        assertNull(joinedNotes(null, ""))
    }

    private fun spot(
        rideId: Long?,
        previousRideId: Long?,
    ) = ParkedSpot(
        vehicleId = 1,
        lat = 50.0,
        lon = 10.0,
        parkedAt = noon,
        rideId = rideId,
        previousLat = previousRideId?.let { 49.0 },
        previousLon = previousRideId?.let { 9.0 },
        previousParkedAt = previousRideId?.let { noon.minusSeconds(600) },
        previousRideId = previousRideId,
    )

    @Test
    fun `a spot of the second ride names the combined one, a stop within the ride is no previous spot`() {
        assertEquals(spot(1, 7), combinedRideSpot(spot(2, 7), firstId = 1, secondId = 2))
        assertEquals(spot(1, null), combinedRideSpot(spot(2, 1), firstId = 1, secondId = 2))
        assertEquals(spot(1, null), combinedRideSpot(spot(1, 2), firstId = 1, secondId = 2))
        assertEquals(spot(7, 1), combinedRideSpot(spot(7, 2), firstId = 1, secondId = 2))
        assertEquals(spot(1, 7), combinedRideSpot(spot(1, 7), firstId = 1, secondId = 2))
        assertFalse(combinedRideSpot(spot(null, null), 1, 2).rideId == 1L)
    }
}
