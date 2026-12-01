package de.revlog.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReminderTest {
    private val start = VehicleStart(date = LocalDate.parse("2020-01-01"), km = 1_000)
    private val done = LastDone(date = LocalDate.parse("2026-01-01"), km = 10_000)

    private fun status(
        interval: ServiceInterval,
        currentKm: Int = 10_000,
        today: String = "2026-01-01",
        lastDone: LastDone? = done,
        vehicleStart: VehicleStart = start,
    ) = taskStatus(interval, lastDone, vehicleStart, currentKm, LocalDate.parse(today))!!

    private val km10k = ServiceInterval(km = 10_000, months = null)
    private val km2k = ServiceInterval(km = 2_000, months = null)
    private val year = ServiceInterval(km = null, months = 12)
    private val month = ServiceInterval(km = null, months = 1)

    @Test
    fun `distance interval counts from the last service`() {
        val s = status(km10k, currentKm = 14_000)
        assertEquals(TaskState.Ok, s.state)
        assertEquals(20_000, s.dueKm)
        assertEquals(6_000, s.remainingKm)
        assertEquals(0.6, s.shareLeft, 1e-9)
        assertEquals(IntervalLimit.Distance, s.limit)
        assertNull(s.dueDate)
        assertNull(s.remainingDays)
    }

    @Test
    fun `due soon at 10 percent of a large distance interval`() {
        assertEquals(TaskState.Ok, status(km10k, currentKm = 18_999).state)
        assertEquals(TaskState.DueSoon, status(km10k, currentKm = 19_000).state)
    }

    @Test
    fun `distance margin is at least 500 km`() {
        // 10% of 2000 km is 200 km, so the 500 km floor applies
        assertEquals(TaskState.Ok, status(km2k, currentKm = 11_499).state)
        assertEquals(TaskState.DueSoon, status(km2k, currentKm = 11_500).state)
    }

    @Test
    fun `reaching the due km exactly is due soon, one km past is overdue`() {
        val atDue = status(km10k, currentKm = 20_000)
        assertEquals(TaskState.DueSoon, atDue.state)
        assertEquals(0, atDue.remainingKm)
        assertEquals(0.0, atDue.shareLeft, 1e-9)

        val past = status(km10k, currentKm = 20_001)
        assertEquals(TaskState.Overdue, past.state)
        assertEquals(-1, past.remainingKm)
    }

    @Test
    fun `time interval uses calendar months`() {
        val s = status(ServiceInterval(km = null, months = 1), lastDone = LastDone(LocalDate.parse("2026-01-31"), 0))
        assertEquals(LocalDate.parse("2026-02-28"), s.dueDate)
        assertEquals(IntervalLimit.Time, s.limit)
        assertNull(s.dueKm)
        assertNull(s.remainingKm)
    }

    @Test
    fun `due soon at 10 percent of a long time interval`() {
        // 2026-01-01 plus 24 months is 2028-01-01, 730 days, so the margin is 73 days
        val twoYears = ServiceInterval(km = null, months = 24)
        assertEquals(TaskState.Ok, status(twoYears, today = "2027-10-19").state)
        val s = status(twoYears, today = "2027-10-20")
        assertEquals(TaskState.DueSoon, s.state)
        assertEquals(73L, s.remainingDays)
    }

    @Test
    fun `time margin is at least 30 days`() {
        // 10% of a year is 36 days, above the floor
        assertEquals(TaskState.Ok, status(year, today = "2026-11-25").state)
        assertEquals(TaskState.DueSoon, status(year, today = "2026-11-26").state)
        // 6 months are 181 days: 10% is 18 days, so the 30 day floor applies (below the 45 day cap)
        val halfYear = ServiceInterval(km = null, months = 6)
        assertEquals(TaskState.Ok, status(halfYear, today = "2026-05-31").state)
        assertEquals(TaskState.DueSoon, status(halfYear, today = "2026-06-01").state)
    }

    @Test
    fun `default margin is capped at a quarter of a short distance interval`() {
        // Chain lube every 500 km: the 500 km floor is capped at 125 km
        val chain = ServiceInterval(km = 500, months = null)
        assertEquals(TaskState.Ok, status(chain, currentKm = 10_374).state)
        assertEquals(TaskState.DueSoon, status(chain, currentKm = 10_375).state)
        // 1500 km: the cap of 375 km is below the floor
        val short = ServiceInterval(km = 1_500, months = null)
        assertEquals(TaskState.Ok, status(short, currentKm = 11_124).state)
        assertEquals(TaskState.DueSoon, status(short, currentKm = 11_125).state)
    }

    @Test
    fun `default margin is capped at a quarter of a short time interval`() {
        // A month of 31 days: the 30 day floor is capped at 7 days
        assertEquals(TaskState.Ok, status(month, today = "2026-01-01").state)
        assertEquals(TaskState.Ok, status(month, today = "2026-01-24").state)
        val s = status(month, today = "2026-01-25")
        assertEquals(TaskState.DueSoon, s.state)
        assertEquals(7L, s.remainingDays)
    }

    @Test
    fun `the due date itself is due soon, the day after is overdue`() {
        val onDue = status(year, today = "2027-01-01")
        assertEquals(TaskState.DueSoon, onDue.state)
        assertEquals(0L, onDue.remainingDays)

        val after = status(year, today = "2027-01-02")
        assertEquals(TaskState.Overdue, after.state)
        assertEquals(-1L, after.remainingDays)
        assertEquals(-1.0 / 365, after.shareLeft, 1e-9)
    }

    @Test
    fun `with both intervals whichever comes first decides`() {
        val both = ServiceInterval(km = 10_000, months = 12)

        val byKm = status(both, currentKm = 20_500, today = "2026-03-01")
        assertEquals(TaskState.Overdue, byKm.state)
        assertEquals(IntervalLimit.Distance, byKm.limit)
        assertEquals(-500, byKm.remainingKm)
        assertEquals(306L, byKm.remainingDays)

        val byTime = status(both, currentKm = 11_000, today = "2027-02-01")
        assertEquals(TaskState.Overdue, byTime.state)
        assertEquals(IntervalLimit.Time, byTime.limit)
        assertEquals(9_000, byTime.remainingKm)
    }

    @Test
    fun `with both intervals the worse state decides even if the other has less share left`() {
        // Distance: 15% left of 50000 km is ok. Time: 1 month with 6 of 31 days left (19%) is due soon.
        val s = status(ServiceInterval(km = 50_000, months = 1), currentKm = 52_500, today = "2026-01-26")
        assertEquals(TaskState.DueSoon, s.state)
        assertEquals(IntervalLimit.Time, s.limit)
        assertEquals(0.15, s.shareLeft, 1e-9)
    }

    @Test
    fun `with both intervals in the same state the smaller share decides`() {
        val s = status(ServiceInterval(km = 10_000, months = 12), currentKm = 14_000, today = "2026-03-01")
        assertEquals(TaskState.Ok, s.state)
        assertEquals(IntervalLimit.Distance, s.limit)
        assertEquals(0.6, s.shareLeft, 1e-9)
    }

    @Test
    fun `overrides replace the default margin`() {
        val tight = km10k.copy(warnKm = 100)
        assertEquals(TaskState.Ok, status(tight, currentKm = 19_899).state)
        assertEquals(TaskState.DueSoon, status(tight, currentKm = 19_900).state)

        val wide = km2k.copy(warnKm = 1_500)
        assertEquals(TaskState.DueSoon, status(wide, currentKm = 10_500).state)

        val days = year.copy(warnDays = 7)
        assertEquals(TaskState.Ok, status(days, today = "2026-12-24").state)
        assertEquals(TaskState.DueSoon, status(days, today = "2026-12-25").state)

        // Overrides are not capped
        assertEquals(TaskState.DueSoon, status(month.copy(warnDays = 20), today = "2026-01-12").state)
        assertEquals(TaskState.Ok, status(month.copy(warnDays = 20), today = "2026-01-11").state)

        val zero = km10k.copy(warnKm = 0)
        assertEquals(TaskState.Ok, status(zero, currentKm = 19_999).state)
        assertEquals(TaskState.DueSoon, status(zero, currentKm = 20_000).state)
    }

    @Test
    fun `negative overrides count as zero`() {
        val km = km10k.copy(warnKm = -100)
        assertEquals(TaskState.Ok, status(km, currentKm = 19_999).state)
        assertEquals(TaskState.DueSoon, status(km, currentKm = 20_000).state)
        assertEquals(TaskState.Overdue, status(km, currentKm = 20_001).state)

        val days = year.copy(warnDays = -7)
        assertEquals(TaskState.Ok, status(days, today = "2026-12-31").state)
        assertEquals(TaskState.DueSoon, status(days, today = "2027-01-01").state)
    }

    @Test
    fun `an override only touches its own dimension`() {
        val both = ServiceInterval(km = 10_000, months = 12, warnKm = 100)
        assertEquals(TaskState.DueSoon, status(both, currentKm = 11_000, today = "2026-12-01").state)
    }

    @Test
    fun `a task never done counts from the vehicle start`() {
        val s =
            status(ServiceInterval(km = 10_000, months = 24), currentKm = 5_000, today = "2021-06-01", lastDone = null)
        assertEquals(11_000, s.dueKm)
        assertEquals(LocalDate.parse("2022-01-01"), s.dueDate)
        assertEquals(TaskState.Ok, s.state)

        val overdue = status(year, today = "2026-01-01", lastDone = null)
        assertEquals(TaskState.Overdue, overdue.state)
    }

    @Test
    fun `a task never done on a vehicle without purchase date has no time dimension`() {
        val noDate = VehicleStart(date = null, km = 1_000)
        val both =
            status(ServiceInterval(km = 10_000, months = 12), currentKm = 2_000, lastDone = null, vehicleStart = noDate)
        assertEquals(IntervalLimit.Distance, both.limit)
        assertNull(both.dueDate)
        assertNull(taskStatus(year, null, noDate, 2_000, LocalDate.parse("2026-01-01")))
    }

    @Test
    fun `no interval means no status`() {
        assertNull(taskStatus(ServiceInterval(null, null), done, start, 10_000, LocalDate.parse("2026-01-01")))
        assertNull(taskStatus(ServiceInterval(0, 0), done, start, 10_000, LocalDate.parse("2026-01-01")))
    }

    @Test
    fun `an odometer below the last service gives more than the full interval`() {
        val s = status(km10k, currentKm = 9_000)
        assertEquals(TaskState.Ok, s.state)
        assertEquals(11_000, s.remainingKm)
        assertEquals(1.1, s.shareLeft, 1e-9)
    }

    @Test
    fun `most urgent orders by state, then by share left`() {
        val okFar = status(km10k, currentKm = 11_000)
        val okNear = status(km10k, currentKm = 17_000)
        val soon = status(km10k, currentKm = 19_500)
        val overdueLittle = status(km10k, currentKm = 20_100)
        val overdueMuch = status(year, today = "2027-06-01")
        val sorted = listOf(okFar, soon, overdueLittle, okNear, overdueMuch).sortedWith(MostUrgentFirst)
        assertEquals(listOf(overdueMuch, overdueLittle, soon, okNear, okFar), sorted)
    }

    @Test
    fun `a due soon task by margin floor sorts before an ok task with less share left`() {
        // Ok with 11% of a 10000 km interval left
        val okLittle = status(km10k, currentKm = 18_900)
        // Due soon by the 30 day floor with 30 of 181 days (17%) left
        val soonMore = status(ServiceInterval(km = null, months = 6), today = "2026-06-01")
        assertEquals(TaskState.DueSoon, soonMore.state)
        assertEquals(listOf(soonMore, okLittle), listOf(okLittle, soonMore).sortedWith(MostUrgentFirst))
    }
}
