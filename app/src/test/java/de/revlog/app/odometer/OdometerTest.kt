package de.revlog.app.odometer

import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.Vehicle
import de.revlog.app.data.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class OdometerTest {
    private fun reading(
        id: Long,
        date: String,
        km: Int,
    ) = OdometerReading(id = id, vehicleId = 1, date = LocalDate.parse(date), km = km, source = OdometerSource.Manual)

    private val march = reading(1, "2026-03-01", 10_000)
    private val june = reading(2, "2026-06-01", 12_000)
    private val september = reading(3, "2026-09-01", 15_000)
    private val readings = listOf(june, september, march)

    @Test
    fun `current reading is the one with the newest date, not the highest id`() {
        val backdated = reading(4, "2026-01-01", 9_000)
        assertEquals(september, currentReading(readings + backdated))
    }

    @Test
    fun `on the same date the reading saved last is current`() {
        val sameDay = reading(4, "2026-09-01", 15_050)
        assertEquals(sameDay, currentReading(listOf(sameDay, september, march)))
    }

    @Test
    fun `no readings means no current reading`() {
        assertNull(currentReading(emptyList()))
    }

    @Test
    fun `a value between its neighbours fits`() {
        assertEquals(ReadingCheck.Fits, checkReading(13_000, LocalDate.parse("2026-07-01"), readings, startKm = 0))
    }

    @Test
    fun `a value equal to a neighbour fits`() {
        assertEquals(ReadingCheck.Fits, checkReading(12_000, LocalDate.parse("2026-07-01"), readings, startKm = 0))
        assertEquals(ReadingCheck.Fits, checkReading(15_000, LocalDate.parse("2026-07-01"), readings, startKm = 0))
    }

    @Test
    fun `a backdated value is checked against its neighbours, not the latest reading`() {
        assertEquals(ReadingCheck.Fits, checkReading(11_000, LocalDate.parse("2026-04-01"), readings, startKm = 0))
        assertEquals(
            ReadingCheck.AboveNext(june),
            checkReading(13_000, LocalDate.parse("2026-04-01"), readings, startKm = 0),
        )
    }

    @Test
    fun `a value below the reading before warns`() {
        assertEquals(
            ReadingCheck.BelowPrevious(september),
            checkReading(14_000, LocalDate.parse("2026-10-01"), readings, startKm = 0),
        )
    }

    @Test
    fun `a new reading on the date of an existing one sorts after it`() {
        assertEquals(
            ReadingCheck.BelowPrevious(september),
            checkReading(14_990, LocalDate.parse("2026-09-01"), readings, startKm = 0),
        )
        assertEquals(ReadingCheck.Fits, checkReading(15_010, LocalDate.parse("2026-09-01"), readings, startKm = 0))
    }

    @Test
    fun `without an earlier reading the starting odometer is the lower bound`() {
        assertEquals(
            ReadingCheck.BelowStart(9_500),
            checkReading(9_000, LocalDate.parse("2026-01-01"), readings, startKm = 9_500),
        )
        assertEquals(ReadingCheck.BelowStart(500), checkReading(400, LocalDate.parse("2026-01-01"), emptyList(), 500))
        assertEquals(ReadingCheck.Fits, checkReading(500, LocalDate.parse("2026-01-01"), emptyList(), startKm = 500))
    }

    @Test
    fun `an earlier reading replaces the starting odometer as lower bound`() {
        assertEquals(ReadingCheck.Fits, checkReading(10_500, LocalDate.parse("2026-04-01"), readings, startKm = 99_999))
    }

    @Test
    fun `an edited reading is not its own neighbour and keeps its place on its date`() {
        assertEquals(
            ReadingCheck.Fits,
            checkReading(14_000, LocalDate.parse("2026-06-01"), readings, startKm = 0, editingId = june.id),
        )
        val sameDayLater = reading(4, "2026-06-01", 12_100)
        assertEquals(
            ReadingCheck.AboveNext(sameDayLater),
            checkReading(12_200, LocalDate.parse("2026-06-01"), readings + sameDayLater, 0, editingId = june.id),
        )
    }

    private fun vehicle(
        trackingDate: String,
        trackingKm: Int,
    ) = Vehicle(
        id = 1,
        name = "Tracer",
        type = VehicleType.Motorcycle,
        startOdometerKm = 5_000,
        trackingStartDate = LocalDate.parse(trackingDate),
        trackingStartKm = trackingKm,
    )

    @Test
    fun `a tracking start after the newest reading is the current odometer`() {
        val current = currentReading(withTrackingStart(vehicle("2026-12-01", 17_132), readings))
        assertEquals(LocalDate.parse("2026-12-01"), current?.date)
        assertEquals(17_132, current?.km)
    }

    @Test
    fun `a tracking start before the newest reading does not change the current one`() {
        assertEquals(september, currentReading(withTrackingStart(vehicle("2026-04-01", 11_000), readings)))
    }

    @Test
    fun `a reading on the tracking start day counts after it`() {
        val sameDay = reading(4, "2026-12-01", 17_140)
        assertEquals(sameDay, currentReading(withTrackingStart(vehicle("2026-12-01", 17_132), readings + sameDay)))
    }

    @Test
    fun `a tracking start at the starting odometer is no reading`() {
        assertNull(trackingStartReading(vehicle("2026-12-01", 5_000)))
        assertEquals(september, currentReading(withTrackingStart(vehicle("2026-12-01", 5_000), readings)))
    }

    @Test
    fun `a reading below the tracking start before it warns`() {
        val start = vehicle("2026-10-01", 16_000)
        val check = checkReading(15_500, LocalDate.parse("2026-11-01"), withTrackingStart(start, readings), 5_000)
        assertEquals(ReadingCheck.BelowPrevious(trackingStartReading(start)!!), check)
    }

    @Test
    fun `reading age counts calendar days`() {
        val today = LocalDate.parse("2026-12-01")
        assertEquals(ReadingAge.Today, readingAge(today, today))
        assertEquals(ReadingAge.Yesterday, readingAge(LocalDate.parse("2026-11-30"), today))
        assertEquals(ReadingAge.DaysAgo(3), readingAge(LocalDate.parse("2026-11-28"), today))
        assertEquals(ReadingAge.DaysAgo(366), readingAge(LocalDate.parse("2025-11-30"), today))
    }

    @Test
    fun `a reading dated after today counts as today`() {
        val today = LocalDate.parse("2026-12-01")
        assertEquals(ReadingAge.Today, readingAge(LocalDate.parse("2026-12-05"), today))
    }
}
