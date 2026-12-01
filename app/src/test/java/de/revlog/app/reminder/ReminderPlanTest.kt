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
        assertEquals(emptySet<Long>(), plan.cancel)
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
    fun `notified tasks back to ok or gone are cancelled and dropped`() {
        val plan =
            reminderPlan(
                mapOf(1L to TaskState.Overdue, 2L to TaskState.DueSoon, 3L to TaskState.Ok, 4L to TaskState.Overdue),
                mapOf(1L to ok, 4L to dueSoon),
            )
        assertEquals(setOf(1L, 2L), plan.cancel)
        assertEquals(mapOf(1L to TaskState.Ok, 4L to TaskState.DueSoon), plan.stored)
        assertEquals(emptyList<TaskNotification>(), plan.notify)
    }
}
