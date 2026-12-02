package de.revlog.app.odometer

import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.Vehicle
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Order of readings in time: by date, and on the same date by id, so the reading saved last counts as the
 * later one.
 */
private val ReadingOrder = compareBy<OdometerReading>({ it.date }, { it.id })

/** The reading that defines the odometer: the one with the newest date, see [ReadingOrder]. */
fun currentReading(readings: List<OdometerReading>): OdometerReading? = readings.maxWithOrNull(ReadingOrder)

/**
 * The tracking start of [vehicle] as a reading of its day, when it has an odometer of its own (not the starting
 * one). It is not stored; id 0 sorts it before stored readings of the same day.
 */
fun trackingStartReading(vehicle: Vehicle): OdometerReading? =
    if (vehicle.trackingStartKm == vehicle.startOdometerKm) {
        null
    } else {
        OdometerReading(
            id = 0,
            vehicleId = vehicle.id,
            date = vehicle.trackingStartDate,
            km = vehicle.trackingStartKm,
            source = OdometerSource.Manual,
        )
    }

/** The stored [readings] of [vehicle] plus its tracking start, see [trackingStartReading]. */
fun withTrackingStart(
    vehicle: Vehicle,
    readings: List<OdometerReading>,
): List<OdometerReading> = readings + listOfNotNull(trackingStartReading(vehicle))

/** Result of checking a reading against its neighbours by date. Anything but [Fits] is a confirmable warning. */
sealed interface ReadingCheck {
    data object Fits : ReadingCheck

    /** Lower than the reading before it. */
    data class BelowPrevious(
        val previous: OdometerReading,
    ) : ReadingCheck

    /** Lower than the vehicle's starting odometer, with no reading before it. */
    data class BelowStart(
        val startKm: Int,
    ) : ReadingCheck

    /** Higher than the reading after it. */
    data class AboveNext(
        val next: OdometerReading,
    ) : ReadingCheck
}

/**
 * Checks [km] on [date] against the reading before and the reading after it by date, not against the latest.
 * Without an earlier reading, the vehicle's [startKm] is the lower bound. A new reading sorts after existing
 * ones of the same date; an edited reading ([editingId]) keeps its place among them and is not its own
 * neighbour.
 */
fun checkReading(
    km: Int,
    date: LocalDate,
    readings: List<OdometerReading>,
    startKm: Int,
    editingId: Long? = null,
): ReadingCheck {
    val others = readings.filter { it.id != editingId }
    val position =
        OdometerReading(
            id = editingId ?: Long.MAX_VALUE,
            vehicleId = 0,
            date = date,
            km = km,
            source = OdometerSource.Manual,
        )
    val previous = others.filter { ReadingOrder.compare(it, position) < 0 }.maxWithOrNull(ReadingOrder)
    val next = others.filter { ReadingOrder.compare(it, position) > 0 }.minWithOrNull(ReadingOrder)
    return when {
        previous != null && km < previous.km -> ReadingCheck.BelowPrevious(previous)
        previous == null && km < startKm -> ReadingCheck.BelowStart(startKm)
        next != null && km > next.km -> ReadingCheck.AboveNext(next)
        else -> ReadingCheck.Fits
    }
}

/** How old a reading is, for the "read N days ago" line. */
sealed interface ReadingAge {
    data object Today : ReadingAge

    data object Yesterday : ReadingAge

    data class DaysAgo(
        val days: Long,
    ) : ReadingAge
}

/** Age of a reading taken on [date]. A date after [today] (clock changed) counts as today. */
fun readingAge(
    date: LocalDate,
    today: LocalDate,
): ReadingAge =
    when (val days = ChronoUnit.DAYS.between(date, today)) {
        in Long.MIN_VALUE..0L -> ReadingAge.Today
        1L -> ReadingAge.Yesterday
        else -> ReadingAge.DaysAgo(days)
    }
