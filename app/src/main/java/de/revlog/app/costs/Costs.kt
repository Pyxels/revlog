package de.revlog.app.costs

import java.time.LocalDate

/** Category of a standalone expense: everything that is not a service or a fill-up. */
enum class ExpenseCategory { Insurance, Tax, Parts, Gear, Parking, Other }

/** Category of the cost overview: service and fuel next to the expense categories. */
enum class CostCategory { Fuel, Service, Insurance, Tax, Parts, Gear, Parking, Other }

fun ExpenseCategory.toCostCategory(): CostCategory =
    when (this) {
        ExpenseCategory.Insurance -> CostCategory.Insurance
        ExpenseCategory.Tax -> CostCategory.Tax
        ExpenseCategory.Parts -> CostCategory.Parts
        ExpenseCategory.Gear -> CostCategory.Gear
        ExpenseCategory.Parking -> CostCategory.Parking
        ExpenseCategory.Other -> CostCategory.Other
    }

data class ExpenseCost(
    val date: LocalDate,
    val category: ExpenseCategory,
    val amountCents: Long,
)

/** A service entry; one without cost counts nothing. */
data class ServiceCost(
    val date: LocalDate,
    val costCents: Long?,
)

data class FuelCost(
    val date: LocalDate,
    val totalCents: Long,
)

/** An odometer reading of any source (manual, fuel, service, ride). [id] orders readings of the same date. */
data class KmReading(
    val id: Long,
    val date: LocalDate,
    val km: Int,
)

/** When tracking in revlog started: per-km figures and consumption count from [date] on, from [km] on. */
data class TrackingStart(
    val date: LocalDate,
    val km: Int,
)

/**
 * The vehicle's side of the overview: its starting odometer, its optional purchase price, for an archived (sold)
 * vehicle its sale price, and its tracking start (null: everything counts from the starting odometer).
 */
data class Ownership(
    val startKm: Int,
    val purchasePriceCents: Long? = null,
    val salePriceCents: Long? = null,
    val trackingStart: TrackingStart? = null,
)

/** One row of the costs by category: [share] of the period's total (0 to 1) for its bar. */
data class CategoryCost(
    val category: CostCategory,
    val cents: Long,
    val share: Double,
)

/**
 * Costs of a period. [categories] holds only categories with costs, largest first (ties in [CostCategory] order).
 * [distanceKm] is the odometer at the end of the period minus the odometer at its start. It is negative only when
 * the readings go down (a typo saved anyway, an instrument cluster swap); the UI shows that as 0 / no data.
 * [trackedCents] and [trackedDistanceKm] are the part of the period from the tracking start on, for cost per km.
 */
data class CostSummary(
    val categories: List<CategoryCost>,
    val totalCents: Long,
    val distanceKm: Int,
    val trackedCents: Long = totalCents,
    val trackedDistanceKm: Int = distanceKm,
) {
    /** Costs from the tracking start over the distance since, cents per km; null when that distance is 0 or less. */
    val costPerKmCents: Double?
        get() = if (trackedDistanceKm > 0) trackedCents.toDouble() / trackedDistanceKm else null
}

data class YearCosts(
    val year: Int,
    val summary: CostSummary,
)

/**
 * The cost overview of one vehicle. [years] runs without gaps from the first to the last year with a cost or a
 * reading, oldest first. [overall] covers everything.
 *
 * [totalCostOfOwnershipCents] is the purchase price plus all costs minus the sale price. Without a purchase price
 * the sale price is left out too, so it is the sum of all costs: subtracting only the sale price would understate
 * what the vehicle cost.
 */
data class CostOverview(
    val years: List<YearCosts>,
    val overall: CostSummary,
    val totalCostOfOwnershipCents: Long,
) {
    /** The summary of [year]; an empty one for a year without costs or readings. */
    fun year(year: Int): CostSummary = years.find { it.year == year }?.summary ?: CostSummary(emptyList(), 0, 0)
}

/**
 * The cost overview from all expenses, service entries, fill-ups and odometer [readings] of a vehicle.
 *
 * Distance uses real readings only, no estimation between them: the odometer at the end of a year is the reading
 * with the newest date on or before 31 December (on the same date the one with the higher id), else the starting
 * odometer. A year's distance is its end odometer minus the previous year's, so km driven between the last reading
 * of one year and the first of the next count to the next year. Nothing is clamped, so the years always add up to
 * the overall distance (newest reading minus starting odometer), even when the readings go down.
 *
 * Cost per km starts at the tracking start: it counts the costs dated on or after its date, over the distance from
 * its km to the newest reading dated on or after its date (the tracked odometer; its km without such a reading).
 * Per year the same with the tracked odometer at the end of each year, so years before the start have none and the
 * tracked years add up to the overall tracked distance. Totals, categories and distances count everything.
 */
fun costOverview(
    expenses: List<ExpenseCost>,
    services: List<ServiceCost>,
    fuel: List<FuelCost>,
    readings: List<KmReading>,
    ownership: Ownership,
): CostOverview {
    val costs =
        expenses.map { Cost(it.date, it.category.toCostCategory(), it.amountCents) } +
            services.mapNotNull { s -> s.costCents?.let { Cost(s.date, CostCategory.Service, it) } } +
            fuel.map { Cost(it.date, CostCategory.Fuel, it.totalCents) }
    val sortedReadings = readings.sortedWith(compareBy({ it.date }, { it.id }))

    fun odometerAtEndOf(year: Int): Int = sortedReadings.lastOrNull { it.date.year <= year }?.km ?: ownership.startKm

    val start = ownership.trackingStart ?: TrackingStart(LocalDate.MIN, ownership.startKm)
    val trackedReadings = sortedReadings.filter { it.date >= start.date }

    fun trackedOdometerAtEndOf(year: Int): Int = trackedReadings.lastOrNull { it.date.year <= year }?.km ?: start.km

    fun tracked(
        costs: List<Cost>,
        year: Int?,
    ): Pair<Long, Int> {
        val cents = costs.filter { it.date >= start.date }.sumOf { it.cents }
        val distance =
            when {
                year == null -> trackedOdometerAtEndOf(Int.MAX_VALUE) - start.km
                year < start.date.year -> 0
                else -> trackedOdometerAtEndOf(year) - trackedOdometerAtEndOf(year - 1)
            }
        return cents to distance
    }

    val dataYears = costs.map { it.date.year } + sortedReadings.map { it.date.year }
    val years =
        if (dataYears.isEmpty()) {
            emptyList()
        } else {
            (dataYears.min()..dataYears.max()).map { year ->
                val distance = odometerAtEndOf(year) - odometerAtEndOf(year - 1)
                val inYear = costs.filter { it.date.year == year }
                YearCosts(year, summary(inYear, distance, tracked(inYear, year)))
            }
        }
    val overallDistance = (sortedReadings.lastOrNull()?.km ?: ownership.startKm) - ownership.startKm
    val overall = summary(costs, overallDistance, tracked(costs, null))
    val purchase = ownership.purchasePriceCents
    val tco = purchase?.let { it + overall.totalCents - (ownership.salePriceCents ?: 0) } ?: overall.totalCents
    return CostOverview(years, overall, tco)
}

private data class Cost(
    val date: LocalDate,
    val category: CostCategory,
    val cents: Long,
)

private fun summary(
    costs: List<Cost>,
    distanceKm: Int,
    tracked: Pair<Long, Int>,
): CostSummary {
    val total = costs.sumOf { it.cents }
    val categories =
        costs
            .groupBy { it.category }
            .map { (category, items) -> category to items.sumOf { it.cents } }
            .filter { (_, cents) -> cents != 0L }
            .sortedWith(compareByDescending<Pair<CostCategory, Long>> { it.second }.thenBy { it.first })
            .map { (category, cents) ->
                CategoryCost(category, cents, if (total != 0L) cents.toDouble() / total else 0.0)
            }
    return CostSummary(categories, total, distanceKm, tracked.first, tracked.second)
}
