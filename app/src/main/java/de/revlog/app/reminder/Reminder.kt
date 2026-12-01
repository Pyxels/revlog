package de.revlog.app.reminder

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * When a service task is due again: every [km] kilometres and/or every [months] calendar months, whichever comes
 * first. An interval of zero or less counts as not set. [warnKm] and [warnDays] replace the default due-soon margin
 * of their dimension, uncapped; a negative value counts as zero, which makes the task due soon only exactly at due.
 */
data class ServiceInterval(
    val km: Int?,
    val months: Int?,
    val warnKm: Int? = null,
    val warnDays: Int? = null,
)

/** The last time a task was done: the date and odometer of the service entry that contains it. */
data class LastDone(
    val date: LocalDate,
    val km: Int,
)

/** Where tracking of a vehicle starts: its purchase date (if known) and starting odometer. */
data class VehicleStart(
    val date: LocalDate?,
    val km: Int,
)

enum class TaskState { Ok, DueSoon, Overdue }

/** The dimension of an interval. */
enum class IntervalLimit { Distance, Time }

/**
 * Where a task stands. Distance fields are null without a distance interval, time fields without a time interval.
 * Remaining values are negative when overdue. [shareLeft] is the smallest share of an interval left (1 just after
 * the task was done, 0 at due, negative when overdue). [limit] is the dimension that decides the status: the one
 * with the worse state, on a tie the one with less of its interval left; compact rows show its remaining value.
 */
data class TaskStatus(
    val state: TaskState,
    val dueKm: Int?,
    val remainingKm: Int?,
    val dueDate: LocalDate?,
    val remainingDays: Long?,
    val shareLeft: Double,
    val limit: IntervalLimit,
)

/**
 * The default due-soon margin: 10% of the interval, but at least this much, and never more than a quarter of the
 * interval, so short intervals are not due soon right after they were done.
 */
const val MIN_WARN_KM = 500
const val MIN_WARN_DAYS = 30

/**
 * Status of a task with [interval] on [today] at odometer [currentKm]. The interval runs from [lastDone], or for a
 * task never done from the vehicle's [start] (purchase date and starting odometer). A time interval of a task
 * never done on a vehicle without purchase date cannot be placed and is left out. Returns null when no dimension
 * applies (no interval set).
 *
 * Per dimension: overdue when the remaining value is below zero (the due date itself and exactly reaching the due
 * km are still due soon), due soon when the remaining value is at most the margin.
 */
fun taskStatus(
    interval: ServiceInterval,
    lastDone: LastDone?,
    start: VehicleStart,
    currentKm: Int,
    today: LocalDate,
): TaskStatus? {
    val intervalKm = interval.km?.takeIf { it > 0 }
    val dueKm = intervalKm?.let { (lastDone?.km ?: start.km) + it }
    val remainingKm = dueKm?.let { it - currentKm }
    val distance =
        if (intervalKm != null && remainingKm != null) {
            val margin =
                interval.warnKm?.coerceAtLeast(0)?.toLong() ?: defaultMargin(intervalKm.toLong(), MIN_WARN_KM.toLong())
            Dimension(IntervalLimit.Distance, state(remainingKm.toLong(), margin), remainingKm.share(intervalKm))
        } else {
            null
        }

    val fromDate = lastDone?.date ?: start.date
    val dueDate = interval.months?.takeIf { it > 0 }?.let { fromDate?.plusMonths(it.toLong()) }
    val remainingDays = dueDate?.let { ChronoUnit.DAYS.between(today, it) }
    val time =
        if (fromDate != null && dueDate != null && remainingDays != null) {
            val intervalDays = ChronoUnit.DAYS.between(fromDate, dueDate)
            val margin =
                interval.warnDays?.coerceAtLeast(0)?.toLong() ?: defaultMargin(intervalDays, MIN_WARN_DAYS.toLong())
            Dimension(IntervalLimit.Time, state(remainingDays, margin), remainingDays.share(intervalDays))
        } else {
            null
        }

    val dimensions = listOfNotNull(distance, time)
    val decisive = dimensions.minWithOrNull(DimensionOrder) ?: return null
    return TaskStatus(
        state = decisive.state,
        dueKm = dueKm,
        remainingKm = remainingKm,
        dueDate = dueDate,
        remainingDays = remainingDays,
        shareLeft = dimensions.minOf { it.shareLeft },
        limit = decisive.limit,
    )
}

/** Most urgent first: overdue before due soon before ok, then the smallest share of its interval left. */
val MostUrgentFirst: Comparator<TaskStatus> = compareBy({ urgency(it.state) }, { it.shareLeft })

private fun urgency(state: TaskState): Int =
    when (state) {
        TaskState.Overdue -> 0
        TaskState.DueSoon -> 1
        TaskState.Ok -> 2
    }

/** 10% of [interval] but at least [minimum], capped at a quarter of [interval]; floored, as remaining is whole. */
private fun defaultMargin(
    interval: Long,
    minimum: Long,
): Long = minOf(maxOf(minimum, interval / 10), interval / 4)

private fun state(
    remaining: Long,
    margin: Long,
): TaskState =
    when {
        remaining < 0 -> TaskState.Overdue
        remaining <= margin -> TaskState.DueSoon
        else -> TaskState.Ok
    }

private data class Dimension(
    val limit: IntervalLimit,
    val state: TaskState,
    val shareLeft: Double,
)

private fun Number.share(interval: Number): Double = toDouble() / interval.toDouble()

private val DimensionOrder = compareBy<Dimension>({ urgency(it.state) }, { it.shareLeft })
