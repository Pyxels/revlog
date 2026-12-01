package de.revlog.app.notification

import de.revlog.app.data.AppPreferences
import de.revlog.app.data.ReminderDao
import de.revlog.app.data.TaskReminder
import de.revlog.app.data.Vehicle
import de.revlog.app.reminder.ReminderPlan
import de.revlog.app.reminder.TaskStatus
import de.revlog.app.reminder.reminderPlan
import de.revlog.app.reminder.staleNotifications
import de.revlog.app.service.TaskItem
import de.revlog.app.service.taskItems
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/**
 * The reminder check: works out the status of every task of the garage, stores the notified state per task and
 * posts a notification for each task that just became due soon or overdue (see [reminderPlan]). Archived
 * vehicles are left out, so they post nothing and their stored states are dropped. Checks never overlap, and a
 * repeated check posts nothing new, so it can run as often as needed.
 */
class ReminderChecker(
    private val dao: ReminderDao,
    private val notifier: ReminderNotifier,
    private val preferences: AppPreferences,
) {
    private val mutex = Mutex()

    suspend fun check(today: LocalDate = LocalDate.now()) {
        mutex.withLock {
            var plan: ReminderPlan? = null
            val items = HashMap<Long, Pair<TaskItem, Vehicle>>()
            dao.update { garage ->
                val tasksByVehicle = garage.tasks.groupBy { it.vehicleId }
                val entriesByVehicle = garage.entries.groupBy { it.entry.vehicleId }
                val readingsByVehicle = garage.readings.groupBy { it.vehicleId }
                val current = LinkedHashMap<Long, TaskStatus?>()
                garage.vehicles.forEach { vehicle ->
                    taskItems(
                        vehicle = vehicle,
                        tasks = tasksByVehicle[vehicle.id].orEmpty(),
                        entries = entriesByVehicle[vehicle.id].orEmpty(),
                        readings = readingsByVehicle[vehicle.id].orEmpty(),
                        today = today,
                    ).forEach { item ->
                        current[item.task.id] = item.status
                        items[item.task.id] = item to vehicle
                    }
                }
                val stored = garage.reminders.associate { it.taskId to it.notified }
                reminderPlan(stored, current)
                    .also { plan = it }
                    .stored
                    .map { (taskId, state) -> TaskReminder(taskId, state) }
            }
            val done = plan ?: return
            // Reconcile with what is shown, so notifications of deleted, edited or imported tasks go too
            notifier.cancel(staleNotifications(notifier.posted(), done))
            if (preferences.remindersEnabled.first()) {
                notifier.post(
                    done.notify.mapNotNull { notification ->
                        val (item, vehicle) = items[notification.taskId] ?: return@mapNotNull null
                        item.status?.let { TaskReminderNotice(item.task, vehicle, it) }
                    },
                )
            }
        }
    }

    /**
     * Runs a check in [scope] now and after every change to [changes] (the tables a status depends on), so
     * distance-based changes notify right after a reading or service is saved. A failed check is skipped; the
     * next change or the daily job tries again.
     */
    fun watch(
        scope: CoroutineScope,
        changes: Flow<*>,
    ) {
        scope.launch {
            changes.conflate().collect {
                try {
                    check()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Nothing to show here; the stored states are unchanged, so the next check catches up
                }
            }
        }
    }
}
