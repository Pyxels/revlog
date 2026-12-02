package de.revlog.app.service

import de.revlog.app.data.OdometerReading
import de.revlog.app.data.ServiceEntryDetails
import de.revlog.app.data.ServiceTask
import de.revlog.app.data.Vehicle
import de.revlog.app.odometer.currentReading
import de.revlog.app.odometer.withTrackingStart
import de.revlog.app.reminder.LastDone
import de.revlog.app.reminder.MostUrgentFirst
import de.revlog.app.reminder.ServiceInterval
import de.revlog.app.reminder.TaskStatus
import de.revlog.app.reminder.VehicleStart
import de.revlog.app.reminder.taskStatus
import java.time.LocalDate

/** A task with the last time it was done (null if never) and its status (null without an applicable interval). */
data class TaskItem(
    val task: ServiceTask,
    val last: LastService?,
    val status: TaskStatus?,
)

/**
 * The tasks of [vehicle] with their status on [today], most urgent first; tasks without status follow in
 * creation order. [entries] and [readings] are the vehicle's; the odometer is the current reading (the tracking
 * start included), or the starting odometer without one.
 */
fun taskItems(
    vehicle: Vehicle,
    tasks: List<ServiceTask>,
    entries: List<ServiceEntryDetails>,
    readings: List<OdometerReading>,
    today: LocalDate,
): List<TaskItem> {
    val last = lastServices(entries)
    val currentKm = currentReading(withTrackingStart(vehicle, readings))?.km ?: vehicle.startOdometerKm
    val start = VehicleStart(vehicle.purchaseDate, vehicle.startOdometerKm)
    return tasks
        .map { task ->
            val done = last[task.id]
            val interval = ServiceInterval(task.intervalKm, task.intervalMonths, task.warnKm, task.warnDays)
            val status = taskStatus(interval, done?.let { LastDone(it.date, it.km) }, start, currentKm, today)
            TaskItem(task, done, status)
        }.sortedWith(MostUrgentItemFirst)
}

/** Tasks with a status first, most urgent first; tasks without one after them, in creation order. */
private val MostUrgentItemFirst =
    Comparator<TaskItem> { a, b ->
        when {
            a.status != null && b.status != null -> {
                MostUrgentFirst.compare(a.status, b.status).takeIf { it != 0 } ?: a.task.id.compareTo(b.task.id)
            }

            a.status != null -> {
                -1
            }

            b.status != null -> {
                1
            }

            else -> {
                a.task.id.compareTo(b.task.id)
            }
        }
    }
