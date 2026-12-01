package de.revlog.app.reminder

/** A notification to post: task [taskId] has just become [state] (due soon or overdue). */
data class TaskNotification(
    val taskId: Long,
    val state: TaskState,
)

/**
 * Result of a reminder check: the notifications to post now, and the notified state to store per task for the
 * next check. [stored] holds every task of the check; [TaskState.Ok] means nothing is notified.
 */
data class NotificationUpdate(
    val notify: List<TaskNotification>,
    val stored: Map<Long, TaskState>,
)

/**
 * Which notifications to post, given the state last notified per task ([previous], as stored by the last check)
 * and each task's [current] status (null for a task without interval, which counts as ok). Callers pass only the
 * tasks of vehicles in the garage: archived vehicles post nothing.
 *
 * - A task posts once when it becomes due soon and once when it becomes overdue; no repeat while it stays there.
 * - A task going from ok straight to overdue posts only the overdue one.
 * - Going back to ok (a service was logged) resets it, so the next due soon posts again.
 * - Going back from overdue to due soon (reading or interval corrected) posts nothing but stores due soon, so
 *   becoming overdue again posts again.
 * - A task without a stored state counts as ok; a stored task missing from [current] (deleted) is dropped.
 *
 * Notifications follow the order of [current].
 */
fun notificationUpdate(
    previous: Map<Long, TaskState>,
    current: Map<Long, TaskStatus?>,
): NotificationUpdate {
    val notify = mutableListOf<TaskNotification>()
    val stored = LinkedHashMap<Long, TaskState>()
    for ((taskId, status) in current) {
        val state = status?.state ?: TaskState.Ok
        val before = previous[taskId] ?: TaskState.Ok
        val becameWorse =
            when (state) {
                TaskState.Ok -> false
                TaskState.DueSoon -> before == TaskState.Ok
                TaskState.Overdue -> before != TaskState.Overdue
            }
        if (becameWorse) notify += TaskNotification(taskId, state)
        stored[taskId] = state
    }
    return NotificationUpdate(notify, stored)
}
