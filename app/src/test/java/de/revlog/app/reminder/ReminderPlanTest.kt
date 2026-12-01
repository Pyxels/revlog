package de.revlog.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderPlanTest {
    private fun status(state: TaskState) =
        TaskStatus(
            state = state,
            dueKm = null,
            remainingKm = null,
            dueDate = null,
            remainingDays = null,
            shareLeft = 0.5,
            limit = IntervalLimit.Time,
        )

    private val ok = status(TaskState.Ok)
    private val dueSoon = status(TaskState.DueSoon)
    private val overdue = status(TaskState.Overdue)

    @Test
    fun `tasks without stored state are seeded silently`() {
        val plan = reminderPlan(emptyMap(), mapOf(1L to overdue, 2L to dueSoon, 3L to ok, 4L to null))
        assertEquals(emptyList<TaskNotification>(), plan.notify)
        assertEquals(
            mapOf(1L to TaskState.Overdue, 2L to TaskState.DueSoon, 3L to TaskState.Ok, 4L to TaskState.Ok),
            plan.stored,
        )
        assertEquals(emptySet<Long>(), plan.downgraded)
    }

    @Test
    fun `a seeded task notifies its next transition`() {
        val seeded = reminderPlan(emptyMap(), mapOf(1L to dueSoon))
        val next = reminderPlan(seeded.stored, mapOf(1L to overdue))
        assertEquals(listOf(TaskNotification(1, TaskState.Overdue)), next.notify)
        assertEquals(mapOf(1L to TaskState.Overdue), next.stored)
    }

    @Test
    fun `stored tasks follow the transitions while new ones are seeded`() {
        val plan =
            reminderPlan(
                mapOf(1L to TaskState.Ok, 2L to TaskState.DueSoon),
                mapOf(1L to dueSoon, 2L to dueSoon, 3L to overdue),
            )
        assertEquals(listOf(TaskNotification(1, TaskState.DueSoon)), plan.notify)
        assertEquals(
            mapOf(1L to TaskState.DueSoon, 2L to TaskState.DueSoon, 3L to TaskState.Overdue),
            plan.stored,
        )
    }

    @Test
    fun `a repeated check posts nothing`() {
        val first = reminderPlan(mapOf(1L to TaskState.Ok), mapOf(1L to overdue))
        val second = reminderPlan(first.stored, mapOf(1L to overdue))
        assertEquals(emptyList<TaskNotification>(), second.notify)
        assertEquals(first.stored, second.stored)
    }

    @Test
    fun `overdue back to due soon is stored and marked downgraded without a post`() {
        val plan = reminderPlan(mapOf(1L to TaskState.Overdue), mapOf(1L to dueSoon))
        assertEquals(emptyList<TaskNotification>(), plan.notify)
        assertEquals(mapOf(1L to TaskState.DueSoon), plan.stored)
        assertEquals(setOf(1L), plan.downgraded)

        val again = reminderPlan(plan.stored, mapOf(1L to overdue))
        assertEquals(listOf(TaskNotification(1, TaskState.Overdue)), again.notify)
    }

    @Test
    fun `posted notifications that no longer apply are stale`() {
        val plan =
            reminderPlan(
                mapOf(1L to TaskState.Overdue, 2L to TaskState.DueSoon, 3L to TaskState.Overdue, 5L to TaskState.Ok),
                // 1 back to ok, 2 still due soon, 3 overdue to due soon, 4 deleted (or unknown after an import),
                // 5 newly overdue, 6 seeded overdue
                mapOf(1L to ok, 2L to dueSoon, 3L to dueSoon, 5L to overdue, 6L to overdue),
            )
        assertEquals(setOf(1L, 3L, 4L), staleNotifications(setOf(1L, 2L, 3L, 4L, 5L, 6L), plan))
    }

    @Test
    fun `nothing posted means nothing to cancel`() {
        val plan = reminderPlan(mapOf(1L to TaskState.Overdue), mapOf(1L to ok))
        assertEquals(emptySet<Long>(), staleNotifications(emptySet(), plan))
    }
}
