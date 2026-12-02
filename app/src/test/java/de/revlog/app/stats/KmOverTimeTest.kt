package de.revlog.app.stats

import de.revlog.app.costs.KmReading
import de.revlog.app.costs.Ownership
import de.revlog.app.costs.costOverview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class KmOverTimeTest {
    private val delta = 1e-9

    private fun date(s: String) = LocalDate.parse(s)

    private var nextId = 1L

    private fun reading(
        d: String,
        km: Int,
    ) = KmReading(nextId++, date(d), km)

    private fun ride(
        d: String,
        km: Double,
    ) = RideKm(date(d), km)

    private fun history(
        readings: List<KmReading>,
        rides: List<RideKm> = emptyList(),
        startKm: Int = 1_000,
        startDate: String = "2020-01-01",
    ) = KmHistory(readings, rides, startKm, date(startDate))

    @Test
    fun `without rides the line is straight between readings`() {
        val line = history(listOf(reading("2025-01-01", 1_000), reading("2025-01-11", 1_100))).allTime()!!
        assertEquals(date("2020-01-01"), line.start)
        assertEquals(1_000.0, line.valueAt(date("2025-01-01"))!!, delta)
        assertEquals(1_010.0, line.valueAt(date("2025-01-02"))!!, delta)
        assertEquals(1_050.0, line.valueAt(date("2025-01-06"))!!, delta)
        assertEquals(1_100.0, line.valueAt(date("2025-01-11"))!!, delta)
    }

    @Test
    fun `rides add their km on their date and the rest spreads over the interval`() {
        val line =
            history(
                listOf(reading("2025-01-01", 1_000), reading("2025-01-11", 1_100)),
                listOf(ride("2025-01-04", 40.0), ride("2025-01-08", 20.0)),
            ).allTime()!!
        // 40 km unrecorded over 10 days: 4 km a day
        assertEquals(1_052.0, line.valueAt(date("2025-01-04"))!!, delta)
        assertEquals(1_064.0, line.valueAt(date("2025-01-07"))!!, delta)
        assertEquals(1_088.0, line.valueAt(date("2025-01-08"))!!, delta)
        assertEquals(1_100.0, line.valueAt(date("2025-01-11"))!!, delta)
    }

    @Test
    fun `rides on the date of a reading count towards it`() {
        val line =
            history(
                listOf(reading("2025-01-01", 1_000), reading("2025-01-03", 1_100), reading("2025-01-05", 1_200)),
                listOf(ride("2025-01-01", 30.0), ride("2025-01-03", 80.0)),
            ).allTime()!!
        // The ride on 1 Jan belongs before the first reading, the one on 3 Jan leaves 20 km over two days
        assertEquals(1_010.0, line.valueAt(date("2025-01-02"))!!, delta)
        assertEquals(1_100.0, line.valueAt(date("2025-01-03"))!!, delta)
        assertEquals(1_150.0, line.valueAt(date("2025-01-04"))!!, delta)
    }

    @Test
    fun `rides of more km than the difference are scaled down to fit it`() {
        val line =
            history(
                listOf(reading("2025-01-01", 1_000), reading("2025-01-11", 1_100)),
                listOf(ride("2025-01-03", 150.0), ride("2025-01-06", 50.0)),
            ).allTime()!!
        assertEquals(1_000.0, line.valueAt(date("2025-01-02"))!!, delta)
        assertEquals(1_075.0, line.valueAt(date("2025-01-03"))!!, delta)
        assertEquals(1_075.0, line.valueAt(date("2025-01-05"))!!, delta)
        assertEquals(1_100.0, line.valueAt(date("2025-01-06"))!!, delta)
        assertEquals(1_100.0, line.valueAt(date("2025-01-10"))!!, delta)
        assertEquals(1_100.0, line.valueAt(date("2025-01-11"))!!, delta)
    }

    @Test
    fun `a difference going down stays flat until the reading`() {
        val line =
            history(
                listOf(reading("2025-01-01", 1_000), reading("2025-01-11", 900)),
                listOf(ride("2025-01-05", 30.0)),
            ).allTime()!!
        assertEquals(1_000.0, line.valueAt(date("2025-01-05"))!!, delta)
        assertEquals(1_000.0, line.valueAt(date("2025-01-10"))!!, delta)
        assertEquals(900.0, line.valueAt(date("2025-01-11"))!!, delta)
    }

    @Test
    fun `the line hits every reading and stops at the newest`() {
        val readings = listOf(reading("2025-03-01", 1_200), reading("2025-06-10", 2_345), reading("2025-11-25", 4_000))
        val h = history(readings, listOf(ride("2025-07-01", 300.0), ride("2025-12-01", 50.0)))
        val all = h.allTime()!!
        readings.forEach { assertEquals(it.km.toDouble(), all.valueAt(it.date)!!, delta) }
        assertEquals(date("2025-11-25"), all.end)
        val year = h.year(2025)!!
        assertEquals(date("2025-11-25"), year.end)
        assertEquals(3_000.0, year.values.last(), delta)
        assertEquals(listOf(200.0, 1_345.0, 3_000.0), year.dots.map { it.km })
    }

    @Test
    fun `the stretch across new year spreads over the start of the year`() {
        val h =
            history(
                listOf(reading("2024-12-01", 5_000), reading("2025-01-10", 5_100), reading("2025-02-01", 5_200)),
                // The ride in December counts to the unrecorded rest of the next year
                listOf(ride("2024-12-20", 60.0), ride("2025-01-05", 30.0)),
            )
        val year = h.year(2025)!!
        assertEquals(date("2025-01-01"), year.start)
        // 70 km unrecorded over 1 to 10 January: 7 km a day
        assertEquals(7.0, year.valueAt(date("2025-01-01"))!!, delta)
        assertEquals(28.0, year.valueAt(date("2025-01-04"))!!, delta)
        assertEquals(65.0, year.valueAt(date("2025-01-05"))!!, delta)
        assertEquals(100.0, year.valueAt(date("2025-01-10"))!!, delta)
        // A past year stays flat after its last reading until 31 December
        val last = h.year(2024)!!
        assertEquals(date("2024-12-31"), last.end)
        assertEquals(4_000.0, last.valueAt(date("2024-12-01"))!!, delta)
        assertEquals(4_000.0, last.valueAt(date("2024-12-31"))!!, delta)
    }

    @Test
    fun `a vehicle starting within the year has no line before then`() {
        val h = history(listOf(reading("2025-03-10", 1_100)), startDate = "2025-03-01")
        val year = h.year(2025)!!
        assertEquals(date("2025-03-01"), year.start)
        assertNull(year.valueAt(date("2025-02-28")))
        assertEquals(10.0, year.valueAt(date("2025-03-01"))!!, delta)
        assertEquals(100.0, year.valueAt(date("2025-03-10"))!!, delta)
        val all = h.allTime()!!
        assertEquals(date("2025-03-01"), all.start)
        assertEquals(1_010.0, all.values.first(), delta)
    }

    @Test
    fun `a reading before a later start below the starting odometer begins the year at 0`() {
        // Tracking from 1 Jun at 10,000 km, an earlier reading on 1 Mar at 9,000 km
        val h =
            history(
                listOf(reading("2025-03-01", 9_000), reading("2025-12-31", 12_000)),
                startKm = 10_000,
                startDate = "2025-06-01",
            )
        val year = h.year(2025)!!
        assertEquals(date("2025-03-01"), year.start)
        assertEquals(0.0, year.values.first(), delta)
        assertEquals(3_000.0, year.values.last(), delta)
        assertTrue(year.values.all { it >= 0 })
        assertEquals(9_000.0, h.allTime()!!.values.first(), delta)
    }

    @Test
    fun `a reading before a later start above the starting odometer keeps the year's distance`() {
        val readings = listOf(reading("2025-03-01", 10_500), reading("2025-12-31", 12_000))
        val year = history(readings, startKm = 10_000, startDate = "2025-06-01").year(2025)!!
        assertEquals(500.0, year.values.first(), delta)
        val overview = costOverview(emptyList(), emptyList(), emptyList(), readings, Ownership(startKm = 10_000))
        assertEquals(
            overview.years
                .single()
                .summary.distanceKm
                .toDouble(),
            year.values.last(),
            delta,
        )
    }

    @Test
    fun `a year without readings has no line`() {
        val h = history(listOf(reading("2023-05-01", 2_000), reading("2025-05-01", 3_000)))
        assertNull(h.year(2024))
        assertNull(history(emptyList()).allTime())
    }

    @Test
    fun `each year ends at the distance of the cost overview`() {
        val readings =
            listOf(
                reading("2022-04-02", 1_500),
                reading("2022-09-15", 4_000),
                reading("2023-02-10", 4_300),
                reading("2023-02-10", 4_310),
                reading("2023-12-31", 9_000),
                reading("2025-01-01", 9_400),
                reading("2025-06-30", 9_200),
                reading("2025-08-01", 12_000),
            )
        val rides =
            listOf(
                ride("2022-05-01", 300.0),
                ride("2022-12-24", 100.0),
                ride("2023-01-01", 500.0),
                ride("2023-07-07", 2_000.0),
                ride("2024-06-01", 120.0),
                ride("2025-07-01", 5_000.0),
            )
        val h = KmHistory(readings, rides, 1_000, date("2022-03-01"))
        val overview = costOverview(emptyList(), emptyList(), emptyList(), readings, Ownership(startKm = 1_000))
        overview.years.forEach { (year, summary) ->
            val line = h.year(year)
            assertEquals("$year", summary.distanceKm.toDouble(), line?.values?.last() ?: 0.0, delta)
        }
        assertEquals(listOf(2022, 2023, 2024, 2025), overview.years.map { it.year })
    }

    @Test
    fun `this year is compared with last year at the same day`() {
        val h =
            history(
                listOf(
                    reading("2024-01-01", 1_000),
                    reading("2024-11-25", 4_000),
                    reading("2025-01-01", 4_100),
                    reading("2025-11-25", 7_340),
                ),
            )
        val thisYear = h.year(2025)!!
        val lastYear = h.year(2024)
        val comparison = compareYears(thisYear, lastYear)!!
        assertEquals(date("2025-11-25"), comparison.date)
        // 3,340 km by 25 Nov this year against 3,000 by 25 Nov last year
        assertEquals(3_340.0, thisYear.valueAt(date("2025-11-25"))!!, delta)
        assertEquals(3_000.0, lastYear!!.valueAt(date("2024-11-25"))!!, delta)
        assertEquals(340.0, comparison.differenceKm, delta)
        assertNull(compareYears(thisYear, null))
    }

    @Test
    fun `29 February is compared with 28 February last year`() {
        val h =
            history(
                listOf(
                    reading("2027-01-01", 1_000),
                    reading("2027-02-28", 1_590),
                    reading("2027-12-31", 5_000),
                    reading("2028-02-29", 5_700),
                ),
            )
        val comparison = compareYears(h.year(2028)!!, h.year(2027))!!
        assertEquals(date("2028-02-29"), comparison.date)
        assertEquals(700.0 - 590.0, comparison.differenceKm, delta)
    }

    @Test
    fun `readings on the same date both show and the later one counts`() {
        val line =
            history(listOf(reading("2025-01-01", 1_000), reading("2025-01-01", 1_050), reading("2025-01-11", 1_150)))
                .allTime()!!
        assertEquals(listOf(1_000.0, 1_050.0, 1_150.0), line.dots.map { it.km })
        assertEquals(1_050.0, line.valueAt(date("2025-01-01"))!!, delta)
        assertEquals(1_060.0, line.valueAt(date("2025-01-02"))!!, delta)
        assertEquals(1_150.0, line.valueAt(date("2025-01-11"))!!, delta)
    }

    @Test
    fun `a leap year maps onto the next year by date`() {
        val h =
            history(listOf(reading("2024-01-01", 1_000), reading("2024-12-31", 1_366), reading("2025-03-01", 1_400)))
        val aligned = alignToYear(h.year(2024)!!, 2025)!!.values
        assertEquals(365, aligned.size)
        // 28 Feb, then 1 Mar: last year's 29 Feb is left out
        assertEquals(h.year(2024)!!.valueAt(date("2024-02-28"))!!, aligned[58], delta)
        assertEquals(h.year(2024)!!.valueAt(date("2024-03-01"))!!, aligned[59], delta)
        assertEquals(366.0, aligned.last(), delta)
        // It ends where last year ends
        val back = alignToYear(h.year(2025)!!, 2026)!!
        assertEquals(h.year(2025)!!.values.size, back.values.size)
    }

    @Test
    fun `last year starting within the year starts there on this year's days`() {
        val h = history(listOf(reading("2024-06-30", 1_100), reading("2025-03-01", 1_400)), startDate = "2024-06-01")
        val aligned = alignToYear(h.year(2024)!!, 2025)!!
        assertEquals(date("2025-06-01"), aligned.start)
        assertEquals(100.0, aligned.valueAt(date("2025-12-31"))!!, delta)
        // No comparison where last year had no line yet
        assertNull(compareYears(h.year(2025)!!, h.year(2024)))
    }
}
