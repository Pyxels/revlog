package de.revlog.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.costs.CostOverview
import de.revlog.app.costs.ExpenseCost
import de.revlog.app.costs.FuelCost
import de.revlog.app.costs.KmReading
import de.revlog.app.costs.Ownership
import de.revlog.app.costs.ServiceCost
import de.revlog.app.costs.TrackingStart
import de.revlog.app.costs.costOverview
import de.revlog.app.data.Vehicle
import de.revlog.app.data.toFillUp
import de.revlog.app.fuel.FillUp
import de.revlog.app.fuel.FuelStats
import de.revlog.app.fuel.Segment
import de.revlog.app.fuel.averageConsumption
import de.revlog.app.fuel.fuelStats
import de.revlog.app.fuel.trackedFillUps
import de.revlog.app.odometer.withTrackingStart
import de.revlog.app.stats.KmHistory
import de.revlog.app.stats.RideKm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/**
 * Cost and fuel figures of one vehicle. [fuel] and [fillUps] hold only what counts from the tracking start on;
 * [dataBeforeStart] tells whether anything was logged before it, so the Stats tab says where the figures start.
 */
data class VehicleFigures(
    val vehicle: Vehicle,
    val costs: CostOverview,
    val fuel: FuelStats,
    val fillUps: List<FillUp>,
    val dataBeforeStart: Boolean = false,
) {
    /** The years the stats can show: from the first year with data (or this year) to this year. */
    fun years(today: LocalDate): IntRange {
        val first = costs.years.firstOrNull()?.year ?: today.year
        val last = maxOf(today.year, costs.years.lastOrNull()?.year ?: today.year)
        return minOf(first, today.year)..last
    }

    /** The valid full-to-full segments that close in [year], oldest first. */
    fun segmentsOf(year: Int): List<Segment> = fuel.segments.filter { it.closing.date.year == year }

    fun averageConsumptionOf(year: Int): Double? = averageConsumption(segmentsOf(year))

    /** Consumption of the newest valid segment closing in [year]. */
    fun lastConsumptionOf(year: Int): Double? = segmentsOf(year).lastOrNull()?.consumption

    /** Fuel cost over litres of the fill-ups in [year], cents per litre; null without litres. */
    fun pricePerLitreOf(year: Int): Double? {
        val inYear = fillUps.filter { it.date.year == year }
        val litres = inYear.sumOf { it.litres }
        return if (litres > 0) inYear.sumOf { it.totalPriceCents } / litres else null
    }
}

/**
 * What the vehicle cost and, once archived (sold), what it was sold for. A restored vehicle keeps its sale price for
 * a later archive, but is not sold, so the price stays out.
 */
fun Vehicle.ownership() =
    Ownership(
        startKm = startOdometerKm,
        purchasePriceCents = purchasePriceCents,
        salePriceCents = salePriceCents?.takeIf { archivedAt != null },
        trackingStart = TrackingStart(trackingStartDate, trackingStartKm),
    )

/** The figures of one vehicle for the overview and the Stats tab; one instance per vehicle (keyed). */
class StatsViewModel(
    container: AppContainer,
    vehicleId: Long,
) : ViewModel() {
    /** Null until loaded. */
    val figures: StateFlow<VehicleFigures?> =
        combine(
            container.vehicles.observe(vehicleId).filterNotNull(),
            container.service.observeEntries(vehicleId),
            container.fuel.observeEntries(vehicleId),
            container.expenses.observeForVehicle(vehicleId),
            container.odometer.observeForVehicle(vehicleId),
        ) { vehicle, services, fillUps, expenses, readings ->
            val costs =
                costOverview(
                    expenses = expenses.map { ExpenseCost(it.date, it.category, it.amountCents) },
                    services = services.map { ServiceCost(it.date, it.entry.costCents) },
                    fuel = fillUps.map { FuelCost(it.date, it.entry.totalPriceCents) },
                    readings = withTrackingStart(vehicle, readings).map { KmReading(it.id, it.date, it.km) },
                    ownership = vehicle.ownership(),
                )
            val start = vehicle.trackingStartDate
            val tracked = trackedFillUps(fillUps.map { it.toFillUp() }, start)
            val dates = expenses.map { it.date } + readings.map { it.date }
            VehicleFigures(vehicle, costs, fuelStats(tracked), tracked, dates.any { it < start })
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The km over time for the Stats chart, from every reading and ride; null until loaded. */
    val kmHistory: StateFlow<KmHistory?> =
        combine(
            container.vehicles.observe(vehicleId).filterNotNull(),
            container.odometer.observeForVehicle(vehicleId),
            container.rides.observeForVehicle(vehicleId),
        ) { vehicle, readings, rides ->
            KmHistory(
                readings = withTrackingStart(vehicle, readings).map { KmReading(it.id, it.date, it.km) },
                rides = rides.map { RideKm(it.ride.date, it.ride.distanceMetres / 1000.0) },
                startKm = vehicle.startOdometerKm,
                startDate = vehicle.purchaseDate ?: vehicle.trackingStartDate,
                startIsPurchase = vehicle.purchaseDate != null,
            )
        }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    private val selectedYear = MutableStateFlow<Int?>(null)

    /** The year the Stats tab shows; null for the current year. */
    val year: StateFlow<Int?> = selectedYear.asStateFlow()

    private val selectedAllTime = MutableStateFlow(false)

    /** Whether the Stats tab shows all time instead of [year]. */
    val allTime: StateFlow<Boolean> = selectedAllTime.asStateFlow()

    fun selectYear(year: Int) {
        selectedYear.value = year
        selectedAllTime.value = false
    }

    fun selectAllTime() {
        selectedAllTime.value = true
    }
}
