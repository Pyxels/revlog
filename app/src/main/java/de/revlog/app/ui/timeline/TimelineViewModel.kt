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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

/** The filter chips, in order. Ride joins when rides exist. */
enum class TimelineFilter { All, Fuel, Service, Expense }

/** One row of the timeline. */
sealed interface TimelineItem {
    val date: LocalDate

    /**
     * Id of the item's reading: orders items of the same date like their readings. Null for an expense, which has
     * no reading and sorts below the items with one on its date.
     */
    val readingId: Long?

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
            }
        }.sortedWith(
            compareByDescending<TimelineItem> { it.date }
                .thenByDescending { it.readingId ?: 0L }
                .thenByDescending { (it as? TimelineItem.Expense)?.expense?.id ?: 0L },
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

    val state: StateFlow<TimelineState> =
        combine(
            container.service.observeEntries(vehicleId),
            container.fuel.observeEntries(vehicleId),
            container.expenses.observeForVehicle(vehicleId),
            container.odometer.observeForVehicle(vehicleId),
            filter,
        ) { entries, fillUps, expenses, readings, filter ->
            val stats = fuelStats(fillUps.map { it.toFillUp() })
            val items =
                entries.map(TimelineItem::Service) +
                    fillUps.map { TimelineItem.Fuel(it, stats.consumptionOf(it.entry.id)) } +
                    expenses.map(TimelineItem::Expense) +
                    readings.filter { it.source == OdometerSource.Manual }.map(TimelineItem::Reading)
            TimelineState(filter, timelineMonths(items, filter))
        }.stateIn(viewModelScope, SharingStarted.Eagerly, TimelineState())

    fun select(filter: TimelineFilter) {
        this.filter.value = filter
    }
}
