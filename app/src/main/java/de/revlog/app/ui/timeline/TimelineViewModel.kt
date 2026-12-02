package de.revlog.app.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.FuelEntryDetails
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.ServiceEntryDetails
import de.revlog.app.data.toFillUp
import de.revlog.app.fuel.fuelStats
import de.revlog.app.ride.NewRoad
import de.revlog.app.ui.ride.RideOutlines
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

/** The filter chips, in order. */
enum class TimelineFilter { All, Fuel, Service, Expense, Ride }

/** One row of the timeline. */
sealed interface TimelineItem {
    val date: LocalDate

    /**
     * Id of the item's reading: orders items of the same date like their readings. Null for an expense or a ride
     * without one, which sort below the items with one on their date.
     */
    val readingId: Long?

    /** Orders items of the same date without a reading: newest id first. */
    val tieId: Long get() = 0

    val costCents: Long?

    data class Service(
        val details: ServiceEntryDetails,
    ) : TimelineItem {
        override val date get() = details.date
        override val readingId get() = details.reading.id
        override val costCents get() = details.entry.costCents
    }

    /** A fill-up with the consumption of the segment it closes, if it closes a valid one. */
    data class Fuel(
        val details: FuelEntryDetails,
        val consumption: Double?,
    ) : TimelineItem {
        override val date get() = details.date
        override val readingId get() = details.reading.id
        override val costCents: Long get() = details.entry.totalPriceCents
    }

    /** An expense; on the same date, expenses order by id. */
    data class Expense(
        val expense: de.revlog.app.data.Expense,
    ) : TimelineItem {
        override val date get() = expense.date
        override val readingId: Long? get() = null
        override val costCents: Long get() = expense.amountCents
        override val tieId: Long get() = expense.id
    }

    /** A recorded or manual ride; it has no cost. */
    data class Ride(
        val ride: de.revlog.app.data.Ride,
    ) : TimelineItem {
        override val date get() = ride.date
        override val readingId: Long? get() = ride.readingId
        override val costCents: Long? get() = null
        override val tieId: Long get() = ride.id
    }

    /** A manual odometer reading; shown under "all" only. */
    data class Reading(
        val reading: OdometerReading,
    ) : TimelineItem {
        override val date get() = reading.date
        override val readingId get() = reading.id
        override val costCents: Long? get() = null
    }
}

/** The items of one month, newest first, with the sum of their costs (0 when none has a cost). */
data class TimelineMonth(
    val month: YearMonth,
    val totalCents: Long,
    val items: List<TimelineItem>,
)

data class TimelineState(
    val filter: TimelineFilter = TimelineFilter.All,
    /** Null until loaded. */
    val months: List<TimelineMonth>? = null,
)

/** Items of [filter], newest first, grouped by month. */
fun timelineMonths(
    items: List<TimelineItem>,
    filter: TimelineFilter,
): List<TimelineMonth> =
    items
        .filter {
            when (filter) {
                TimelineFilter.All -> true
                TimelineFilter.Fuel -> it is TimelineItem.Fuel
                TimelineFilter.Service -> it is TimelineItem.Service
                TimelineFilter.Expense -> it is TimelineItem.Expense
                TimelineFilter.Ride -> it is TimelineItem.Ride
            }
        }.sortedWith(
            compareByDescending<TimelineItem> { it.date }
                .thenByDescending { it.readingId ?: 0L }
                .thenByDescending { it.tieId },
        ).groupBy { YearMonth.from(it.date) }
        .map { (month, monthItems) ->
            TimelineMonth(month, monthItems.sumOf { it.costCents ?: 0L }, monthItems)
        }

/** All entries of one vehicle. One instance per vehicle (keyed), since the tabs outlive a vehicle switch. */
class TimelineViewModel(
    container: AppContainer,
    vehicleId: Long,
) : ViewModel() {
    private val filter = MutableStateFlow(TimelineFilter.All)

    val rideOutlines = RideOutlines(container.rides)

    /** New road by ride id for the ride rows; null while it is counted. */
    val newRoad: StateFlow<Map<Long, NewRoad>?> =
        container.newRoads.byRide.stateIn(viewModelScope, SharingStarted.WhileSubscribed(NEW_ROAD_STOP_MILLIS), null)

    val state: StateFlow<TimelineState> =
        combine(
            container.service.observeEntries(vehicleId),
            container.fuel.observeEntries(vehicleId),
            container.expenses.observeForVehicle(vehicleId),
            container.odometer.observeForVehicle(vehicleId),
            container.rides.observeForVehicle(vehicleId),
        ) { entries, fillUps, expenses, readings, rides ->
            val stats = fuelStats(fillUps.map { it.toFillUp() })
            entries.map(TimelineItem::Service) +
                fillUps.map { TimelineItem.Fuel(it, stats.consumptionOf(it.entry.id)) } +
                expenses.map(TimelineItem::Expense) +
                readings.filter { it.source == OdometerSource.Manual }.map(TimelineItem::Reading) +
                rides.map { TimelineItem.Ride(it.ride) }
        }.combine(filter) { items, filter -> TimelineState(filter, timelineMonths(items, filter)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, TimelineState())

    fun select(filter: TimelineFilter) {
        this.filter.value = filter
    }
}

/** How long the new road stays watched after the timeline stops showing, e.g. across a rotation. */
private const val NEW_ROAD_STOP_MILLIS = 5_000L
