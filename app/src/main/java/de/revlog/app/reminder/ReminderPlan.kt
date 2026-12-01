package de.revlog.app.reminder

/**
 * Result of one reminder check: what to post, the notified state to store per task, and the tasks that went from
 * overdue back to due soon ([downgraded]), whose overdue notification no longer applies.
 */
data class ReminderPlan(
    val notify: List<TaskNotification>,
    val stored: Map<Long, TaskState>,
    val downgraded: Set<Long>,
)

/**
 * Plans a check from the stored states ([stored], by task id) and the [current] status of every task of the
 * garage. A task without a stored state is seeded: its current state is stored and nothing is posted, so tasks
 * that were already due when they entered the check (first run, new vehicle or task, edited interval or vehicle
 * start, restored vehicle, import) do not notify. The others follow [notificationUpdate]. Tasks no longer in
 * [current] are dropped.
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
    val downgraded =
        stored
            .filter { (taskId, before) -> before == TaskState.Overdue && states[taskId] == TaskState.DueSoon }
            .keys
    return ReminderPlan(update.notify, states, downgraded)
}

/**
 * The posted notifications (by task id, as the system lists them) that no longer apply after [plan]: every task
 * not stored as due soon or overdue (back to ok, deleted, archived, or unknown after an import), and every task
 * that went from overdue back to due soon. The latter is cancelled without a repost; its stored due soon makes a
 * later overdue post again.
 */
fun staleNotifications(
    posted: Set<Long>,
    plan: ReminderPlan,
): Set<Long> =
    posted
        .filter { taskId ->
            plan.stored[taskId].let { it != TaskState.DueSoon && it != TaskState.Overdue } ||
                taskId in plan.downgraded
        }.toSet()
