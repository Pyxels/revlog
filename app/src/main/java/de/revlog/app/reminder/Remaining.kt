package de.revlog.app.reminder

import kotlin.math.abs

/** Unit of a compact remaining time. */
enum class TimeUnit { Days, Weeks, Months }

/** What a compact row shows on the right: the remaining distance or time of the deciding dimension. */
sealed interface Remaining {
    /** [over]: overdue by [km] ("+120 km"), otherwise [km] left. */
    data class Distance(
        val km: Int,
        val over: Boolean,
    ) : Remaining

    /** [over]: overdue by [amount] [unit] ("3 days over"), otherwise that much left. */
    data class Time(
        val amount: Long,
        val unit: TimeUnit,
        val over: Boolean,
    ) : Remaining
}

private const val WEEKS_FROM_DAYS = 14L
private const val MONTHS_FROM_DAYS = 60L
private const val DAYS_PER_MONTH = 30L

/**
 * The remaining value of [status] in the dimension its [TaskStatus.limit] names. Times under two weeks are
 * counted in days, under 60 days in whole weeks, beyond that in whole 30-day months (rounded down).
 */
fun remaining(status: TaskStatus): Remaining? =
    when (status.limit) {
        IntervalLimit.Distance -> {
            status.remainingKm?.let { Remaining.Distance(abs(it), over = it < 0) }
        }

        IntervalLimit.Time -> {
            status.remainingDays?.let { days ->
                val length = abs(days)
                when {
                    length < WEEKS_FROM_DAYS -> Remaining.Time(length, TimeUnit.Days, days < 0)
                    length < MONTHS_FROM_DAYS -> Remaining.Time(length / 7, TimeUnit.Weeks, days < 0)
                    else -> Remaining.Time(length / DAYS_PER_MONTH, TimeUnit.Months, days < 0)
                }
            }
        }
    }

/** Share of the interval used, for the progress bar: 0 just after it was done, 1 at due and beyond. */
fun usedShare(status: TaskStatus): Float =
    if (status.state == TaskState.Overdue) 1f else (1 - status.shareLeft).toFloat().coerceIn(0f, 1f)
