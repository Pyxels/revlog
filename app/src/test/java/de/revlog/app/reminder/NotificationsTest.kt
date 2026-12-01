package de.revlog.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationsTest {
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

    private fun single(
        previous: TaskState?,
        current: TaskStatus?,
    ): NotificationUpdate = notificationUpdate(listOfNotNull(previous?.let { 1L to it }).toMap(), mapOf(1L to current))

    @Test
    fun `becoming due soon posts once`() {
        val first = single(TaskState.Ok, dueSoon)
        assertEquals(listOf(TaskNotification(1, TaskState.DueSoon)), first.notify)
        assertEquals(mapOf(1L to TaskState.DueSoon), first.stored)

        val second = single(first.stored[1L], dueSoon)
        assertEquals(emptyList<TaskNotification>(), second.notify)
        assertEquals(mapOf(1L to TaskState.DueSoon), second.stored)
    }

    @Test
    fun `becoming overdue after due soon posts once`() {
        val first = single(TaskState.DueSoon, overdue)
        assertEquals(listOf(TaskNotification(1, TaskState.Overdue)), first.notify)
        assertEquals(mapOf(1L to TaskState.Overdue), first.stored)

        assertEquals(emptyList<TaskNotification>(), single(TaskState.Overdue, overdue).notify)
    }

    @Test
    fun `ok straight to overdue posts only overdue`() {
        val update = single(TaskState.Ok, overdue)
        assertEquals(listOf(TaskNotification(1, TaskState.Overdue)), update.notify)
        assertEquals(mapOf(1L to TaskState.Overdue), update.stored)
    }

    @Test
    fun `ok stays quiet`() {
        val update = single(TaskState.Ok, ok)
        assertEquals(emptyList<TaskNotification>(), update.notify)
        assertEquals(mapOf(1L to TaskState.Ok), update.stored)
    }

    @Test
    fun `logging a service resets so the next cycle posts again`() {
        val reset = single(TaskState.Overdue, ok)
        assertEquals(emptyList<TaskNotification>(), reset.notify)
        assertEquals(mapOf(1L to TaskState.Ok), reset.stored)

        assertEquals(listOf(TaskNotification(1, TaskState.DueSoon)), single(reset.stored[1L], dueSoon).notify)
    }

    @Test
    fun `due soon back to ok resets`() {
        val reset = single(TaskState.DueSoon, ok)
        assertEquals(emptyList<TaskNotification>(), reset.notify)
        assertEquals(mapOf(1L to TaskState.Ok), reset.stored)

        assertEquals(listOf(TaskNotification(1, TaskState.DueSoon)), single(reset.stored[1L], dueSoon).notify)
    }

    @Test
    fun `overdue back to due soon is quiet but overdue again posts`() {
        val back = single(TaskState.Overdue, dueSoon)
        assertEquals(emptyList<TaskNotification>(), back.notify)
        assertEquals(mapOf(1L to TaskState.DueSoon), back.stored)

        assertEquals(listOf(TaskNotification(1, TaskState.Overdue)), single(back.stored[1L], overdue).notify)
    }

    @Test
    fun `a task without stored state counts as ok`() {
        assertEquals(listOf(TaskNotification(1, TaskState.DueSoon)), single(null, dueSoon).notify)
        assertEquals(listOf(TaskNotification(1, TaskState.Overdue)), single(null, overdue).notify)
        assertEquals(mapOf(1L to TaskState.Ok), single(null, ok).stored)
    }

    @Test
    fun `a task without interval counts as ok and resets`() {
        val update = single(TaskState.Overdue, null)
        assertEquals(emptyList<TaskNotification>(), update.notify)
        assertEquals(mapOf(1L to TaskState.Ok), update.stored)
    }

    @Test
    fun `deleted tasks are dropped and order follows current`() {
        val update =
            notificationUpdate(
                previous = mapOf(1L to TaskState.DueSoon, 2L to TaskState.Ok, 9L to TaskState.Overdue),
                current = linkedMapOf(3L to dueSoon, 1L to overdue, 2L to dueSoon),
            )
        assertEquals(
            listOf(
                TaskNotification(3, TaskState.DueSoon),
                TaskNotification(1, TaskState.Overdue),
                TaskNotification(2, TaskState.DueSoon),
            ),
            update.notify,
        )
        assertEquals(mapOf(3L to TaskState.DueSoon, 1L to TaskState.Overdue, 2L to TaskState.DueSoon), update.stored)
    }
}
