package de.revlog.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Test

class RemainingTest {
    private fun status(
        state: TaskState = TaskState.Ok,
        km: Int? = null,
        days: Long? = null,
        shareLeft: Double = 0.5,
        limit: IntervalLimit = if (km != null) IntervalLimit.Distance else IntervalLimit.Time,
    ) = TaskStatus(state, null, km, null, days, shareLeft, limit)

    @Test
    fun `distance shows the km left or over`() {
        assertEquals(Remaining.Distance(682, over = false), remaining(status(km = 682)))
        assertEquals(Remaining.Distance(120, over = true), remaining(status(km = -120)))
        assertEquals(Remaining.Distance(0, over = false), remaining(status(km = 0)))
    }

    @Test
    fun `time uses days, then weeks, then months`() {
        assertEquals(Remaining.Time(0, TimeUnit.Days, over = false), remaining(status(days = 0)))
        assertEquals(Remaining.Time(13, TimeUnit.Days, over = false), remaining(status(days = 13)))
        assertEquals(Remaining.Time(2, TimeUnit.Weeks, over = false), remaining(status(days = 14)))
        assertEquals(Remaining.Time(8, TimeUnit.Weeks, over = false), remaining(status(days = 59)))
        assertEquals(Remaining.Time(2, TimeUnit.Months, over = false), remaining(status(days = 60)))
        assertEquals(Remaining.Time(4, TimeUnit.Months, over = false), remaining(status(days = 135)))
    }

    @Test
    fun `overdue time counts the days past due`() {
        assertEquals(Remaining.Time(1, TimeUnit.Days, over = true), remaining(status(days = -1)))
        assertEquals(Remaining.Time(3, TimeUnit.Weeks, over = true), remaining(status(days = -21)))
        assertEquals(Remaining.Time(13, TimeUnit.Months, over = true), remaining(status(days = -400)))
    }

    @Test
    fun `the deciding dimension is shown`() {
        val both = TaskStatus(TaskState.DueSoon, null, 4000, null, 20, 0.1, IntervalLimit.Time)
        assertEquals(Remaining.Time(2, TimeUnit.Weeks, over = false), remaining(both))
    }

    @Test
    fun `used share fills up and is full when overdue`() {
        assertEquals(0.25f, usedShare(status(shareLeft = 0.75)), 1e-6f)
        assertEquals(0f, usedShare(status(shareLeft = 1.2)), 0f)
        assertEquals(1f, usedShare(status(state = TaskState.DueSoon, shareLeft = 0.0)), 0f)
        assertEquals(1f, usedShare(status(state = TaskState.Overdue, shareLeft = -0.1)), 0f)
    }
}
