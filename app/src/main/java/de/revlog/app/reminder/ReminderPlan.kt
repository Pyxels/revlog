package de.revlog.app.reminder

/**
 * Result of one reminder check: what to post, the notified state to store per task, and the tasks whose posted
 * notification is outdated (back to ok, deleted, or of a vehicle that left the garage).
 */
data class ReminderPlan(
    val notify: List<TaskNotification>,
    val stored: Map<Long, TaskState>,
    val cancel: Set<Long>,
)

/**
 * Plans a check from the stored states ([stored], by task id) and the [current] status of every task of the
 * garage. A task without a stored state is seeded: its current state is stored and nothing is posted, so tasks
 * that were already due when they entered the check (first run, new vehicle or task, edited interval, restored
 * vehicle, import) do not notify. The others follow [notificationUpdate]. Tasks no longer in [current] are
 * dropped.
 */
fun reminderPlan(
    stored: Map<Long, TaskState>,
    current: Map<Long, TaskStatus?>,
): ReminderPlan {
    val update = notificationUpdate(stored, current.filterKeys { it in stored })
    val states = LinkedHashMap<Long, TaskState>()
    for ((taskId, status) in current) {
        states[taskId] = update.stored[taskId] ?: status?.state ?: TaskState.Ok
    }
    val cancel =
        stored
            .filter { (taskId, before) -> before != TaskState.Ok && states[taskId] in setOf(null, TaskState.Ok) }
            .keys
    return ReminderPlan(update.notify, states, cancel)
}
