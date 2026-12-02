package de.revlog.app.stats

import de.revlog.app.costs.KmReading
import java.time.LocalDate

/** The km of a ride (recorded or manual) on its date. */
data class RideKm(
    val date: LocalDate,
    val km: Double,
)

/** An odometer reading drawn as a dot on a [KmLine], at its value on the line's scale. */
data class KmDot(
    val date: LocalDate,
    val km: Double,
)

/**
 * Km per day: [values] holds the km at the end of each day from [start] on, one per day. [dots] are the readings the
 * line runs through, oldest first.
 */
class KmLine(
    val start: LocalDate,
    val values: DoubleArray,
    val dots: List<KmDot>,
) {
    val end: LocalDate get() = start.plusDays(values.size - 1L)

    /** The km at the end of [date]; null outside the line. */
    fun valueAt(date: LocalDate): Double? {
        val index = date.toEpochDay() - start.toEpochDay()
        return if (index in values.indices) values[index.toInt()] else null
    }
}

/** This year against last year: [differenceKm] more (or fewer, negative) km by [date] than by the same day then. */
data class YearComparison(
    val date: LocalDate,
    val differenceKm: Double,
)

/**
 * The km over time of one vehicle, for the Stats chart. A chart only: the figures never use this estimate.
 *
 * The line hits every reading and is estimated between two consecutive ones: the rides dated after the first and on
 * or before the second add their km on their date, and the rest of the difference (the unrecorded km) is spread
 * evenly over the days between. Rides of more km than the difference are scaled down to fit it exactly; a
 * difference of 0 or less stays flat until the second reading. Without rides that is a straight line between the
 * readings. The line never goes past the newest reading.
 *
 * Before the first reading the odometer stands at [startKm] from the start of [startDate] (the purchase or tracking
 * start date), or from the first reading's date when that is earlier; no line exists before that. Readings on the
 * same date count in [KmReading.id] order. The chart marks [startDate] when it reaches further back; [startIsPurchase]
 * says which of the two dates it is.
 */
class KmHistory(
    readings: List<KmReading>,
    rides: List<RideKm>,
    private val startKm: Int,
    val startDate: LocalDate,
    val startIsPurchase: Boolean = false,
) {
    private val readings = readings.sortedWith(compareBy({ it.date }, { it.id }))
    private val rides = rides.sortedBy { it.date }
    private val origin = minOf(startDate, this.readings.firstOrNull()?.date ?: startDate)

    /**
     * The km of [year], cumulative from 0 on 1 January (or from the start, when the vehicle starts within the year;
     * the line begins there), following the distance per year of the cost overview: the
     * km from the previous year's last reading (else the starting odometer) to the year's first reading are spread
     * over 1 January up to that reading, so the line ends at the year's distance. When the first reading is below the
     * starting odometer (a reading that warns), the first year counts from that reading instead. After the year's last reading it
     * stays flat to 31 December when a later reading exists (those km count to the next year), else it ends there.
     * Null for a year without a reading.
     */
    fun year(year: Int): KmLine? {
        val inYear = readings.filter { it.date.year == year }
        if (inYear.isEmpty()) return null
        val before = readings.lastOrNull { it.date.year < year }
        // A first reading below the starting odometer counts from there, so the line starts at 0
        val base = before?.km ?: minOf(startKm, readings.first().km)
        val firstDay = LocalDate.of(year, 1, 1)
        val anchors = mutableListOf(Anchor(firstDay.toEpochDay() - 1, base.toDouble()))
        // A vehicle that starts within the year has no line before it does
        val lineStart = if (before == null && origin > firstDay) origin else firstDay
        if (lineStart > firstDay) anchors += Anchor(origin.toEpochDay() - 1, startKm.toDouble())
        inYear.forEach { anchors += Anchor(it.date.toEpochDay(), it.km.toDouble()) }
        val end = if (readings.last().date.year > year) LocalDate.of(year, 12, 31) else inYear.last().date
        val values = estimate(anchors, lineStart.toEpochDay(), end.toEpochDay())
        for (i in values.indices) values[i] -= base
        return KmLine(lineStart, values, inYear.map { KmDot(it.date, (it.km - base).toDouble()) })
    }

    /** The odometer from the start (see [KmHistory]) to the newest reading; null without a reading. */
    fun allTime(): KmLine? {
        if (readings.isEmpty()) return null
        val anchors =
            listOf(Anchor(origin.toEpochDay() - 1, startKm.toDouble())) +
                readings.map { Anchor(it.date.toEpochDay(), it.km.toDouble()) }
        val values = estimate(anchors, origin.toEpochDay(), readings.last().date.toEpochDay())
        return KmLine(origin, values, readings.map { KmDot(it.date, it.km.toDouble()) })
    }

    /**
     * The values from day [from] to day [to] (epoch days, both included, within the anchors) at the end of each
     * day, estimated between consecutive [anchors] (ascending days; on equal days the later one counts).
     */
    private fun estimate(
        anchors: List<Anchor>,
        from: Long,
        to: Long,
    ): DoubleArray {
        val values = DoubleArray((to - from + 1).toInt()) { anchors.first().km }
        var rideIndex = 0
        for (i in 1 until anchors.size) {
            val a = anchors[i - 1]
            val b = anchors[i]
            if (b.day < from) continue
            if (b.day == a.day) {
                if (b.day <= to) values[(b.day - from).toInt()] = b.km
                continue
            }
            while (rideIndex < rides.size && rides[rideIndex].date.toEpochDay() <= a.day) rideIndex++
            val firstRide = rideIndex
            while (rideIndex < rides.size && rides[rideIndex].date.toEpochDay() <= b.day) rideIndex++
            val inInterval = rides.subList(firstRide, rideIndex)
            val delta = b.km - a.km
            val rideKm = inInterval.sumOf { it.km }
            val scale =
                when {
                    delta <= 0 -> 0.0
                    rideKm > delta -> delta / rideKm
                    else -> 1.0
                }
            val spread = if (delta > 0) delta - rideKm * scale else 0.0
            val days = (b.day - a.day).toDouble()
            var ridden = 0.0
            var next = 0
            for (day in (a.day + 1)..minOf(b.day, to)) {
                while (next < inInterval.size && inInterval[next].date.toEpochDay() <= day) {
                    ridden += inInterval[next].km * scale
                    next++
                }
                if (day < from) continue
                values[(day - from).toInt()] =
                    if (day == b.day) b.km else a.km + spread * (day - a.day) / days + ridden
            }
        }
        // Past the last anchor the line stays where it ended
        val last = anchors.last()
        if (last.day < to) {
            for (day in maxOf(from, last.day + 1)..to) values[(day - from).toInt()] = last.km
        }
        return values
    }

    private class Anchor(
        val day: Long,
        val km: Double,
    )
}

/**
 * [thisYear] against [lastYear] at the date of the newest reading of [thisYear] and the same day a year earlier
 * (28 February for 29 February). Null without last year's line.
 */
fun compareYears(
    thisYear: KmLine,
    lastYear: KmLine?,
): YearComparison? {
    if (lastYear == null) return null
    val date = thisYear.dots.lastOrNull()?.date ?: return null
    val now = thisYear.valueAt(date) ?: return null
    val then = lastYear.valueAt(date.minusYears(1)) ?: return null
    return YearComparison(date, now - then)
}

/**
 * [lastYear] on the days of [year], matched by date: each day takes last year's value on the same date a year
 * earlier (29 February takes 28 February, and a leap year's 29 February is left out), so last year's 31 December
 * lands on this year's. Starts and ends where [lastYear] does, without dots; null when nothing lands in [year].
 */
fun alignToYear(
    lastYear: KmLine,
    year: Int,
): KmLine? {
    val first = LocalDate.of(year, 1, 1)
    var start: LocalDate? = null
    val values = ArrayList<Double>(first.lengthOfYear())
    for (i in 0 until first.lengthOfYear()) {
        val date = first.plusDays(i.toLong())
        val value = lastYear.valueAt(date.minusYears(1))
        if (value == null) {
            if (start == null) continue else break
        }
        if (start == null) start = date
        values += value
    }
    return start?.let { KmLine(it, values.toDoubleArray(), emptyList()) }
}
