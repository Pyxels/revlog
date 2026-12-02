package de.revlog.app.costs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CostsTest {
    private fun date(s: String) = LocalDate.parse(s)

    private fun expense(
        d: String,
        category: ExpenseCategory,
        cents: Long,
    ) = ExpenseCost(date(d), category, cents)

    private var nextId = 1L

    private fun reading(
        d: String,
        km: Int,
        id: Long = nextId++,
    ) = KmReading(id, date(d), km)

    private val start = Ownership(startKm = 10_000)

    private fun overview(
        expenses: List<ExpenseCost> = emptyList(),
        services: List<ServiceCost> = emptyList(),
        fuel: List<FuelCost> = emptyList(),
        readings: List<KmReading> = emptyList(),
        ownership: Ownership = start,
    ) = costOverview(expenses, services, fuel, readings, ownership)

    @Test
    fun `totals by category with service and fuel as their own`() {
        val o =
            overview(
                expenses =
                    listOf(
                        expense("2025-03-01", ExpenseCategory.Insurance, 30_000),
                        expense("2025-04-01", ExpenseCategory.Parking, 500),
                        expense("2025-05-01", ExpenseCategory.Parking, 500),
                    ),
                services = listOf(ServiceCost(date("2025-06-01"), 20_000), ServiceCost(date("2025-07-01"), null)),
                fuel = listOf(FuelCost(date("2025-06-02"), 4_000), FuelCost(date("2025-08-02"), 5_000)),
            )
        val year = o.year(2025)
        assertEquals(60_000L, year.totalCents)
        assertEquals(
            listOf(
                CategoryCost(CostCategory.Insurance, 30_000, 0.5),
                CategoryCost(CostCategory.Service, 20_000, 1.0 / 3),
                CategoryCost(CostCategory.Fuel, 9_000, 0.15),
                CategoryCost(CostCategory.Parking, 1_000, 1.0 / 60),
            ),
            year.categories,
        )
        assertEquals(1.0, year.categories.sumOf { it.share }, 1e-9)
    }

    @Test
    fun `ties keep category order and empty categories are left out`() {
        val o =
            overview(
                expenses = listOf(expense("2025-01-01", ExpenseCategory.Tax, 1_000)),
                fuel = listOf(FuelCost(date("2025-01-02"), 1_000)),
            )
        assertEquals(listOf(CostCategory.Fuel, CostCategory.Tax), o.year(2025).categories.map { it.category })
    }

    @Test
    fun `costs are split by calendar year`() {
        val o =
            overview(
                expenses =
                    listOf(
                        expense("2024-12-31", ExpenseCategory.Tax, 100),
                        expense("2025-01-01", ExpenseCategory.Tax, 200),
                    ),
            )
        assertEquals(100L, o.year(2024).totalCents)
        assertEquals(200L, o.year(2025).totalCents)
        assertEquals(300L, o.overall.totalCents)
    }

    @Test
    fun `year distance runs from the last reading of the previous year`() {
        val o =
            overview(
                readings =
                    listOf(
                        reading("2024-05-01", 11_000),
                        reading("2024-11-01", 12_000),
                        reading("2025-03-01", 12_500),
                        reading("2025-10-01", 15_000),
                    ),
            )
        // 2024 counts from the starting odometer
        assertEquals(2_000, o.year(2024).distanceKm)
        // 12,000 at the end of 2024 to 15,000; no estimate at the year boundary
        assertEquals(3_000, o.year(2025).distanceKm)
        assertEquals(5_000, o.overall.distanceKm)
    }

    @Test
    fun `a year without readings has no distance and the next one takes it all`() {
        val o =
            overview(
                expenses = listOf(expense("2025-02-01", ExpenseCategory.Insurance, 10_000)),
                readings = listOf(reading("2024-06-01", 11_000), reading("2026-06-01", 14_000)),
            )
        assertEquals(listOf(2024, 2025, 2026), o.years.map { it.year })
        assertEquals(0, o.year(2025).distanceKm)
        assertNull(o.year(2025).costPerKmCents)
        assertEquals(3_000, o.year(2026).distanceKm)
        assertEquals(o.overall.distanceKm, o.years.sumOf { it.summary.distanceKm })
    }

    @Test
    fun `readings are taken by date not by input order`() {
        val o = overview(readings = listOf(reading("2025-06-01", 13_000), reading("2024-06-01", 11_000)))
        assertEquals(1_000, o.year(2024).distanceKm)
        assertEquals(2_000, o.year(2025).distanceKm)
        assertEquals(3_000, o.overall.distanceKm)
    }

    @Test
    fun `on the same date the reading with the higher id counts`() {
        val o =
            overview(
                readings =
                    listOf(
                        reading("2025-06-01", 12_000, id = 7),
                        reading("2025-06-01", 11_500, id = 3),
                    ),
            )
        assertEquals(2_000, o.year(2025).distanceKm)
        assertEquals(2_000, o.overall.distanceKm)
    }

    @Test
    fun `readings that go down give a negative year and the years still add up`() {
        val o =
            overview(
                expenses = listOf(expense("2025-02-01", ExpenseCategory.Tax, 10_000)),
                readings =
                    listOf(
                        reading("2024-06-01", 12_000),
                        reading("2025-06-01", 500),
                        reading("2026-06-01", 13_000),
                    ),
            )
        assertEquals(listOf(2_000, -11_500, 12_500), o.years.map { it.summary.distanceKm })
        assertNull(o.year(2025).costPerKmCents)
        assertEquals(3_000, o.overall.distanceKm)
        assertEquals(o.overall.distanceKm, o.years.sumOf { it.summary.distanceKm })
    }

    @Test
    fun `newest reading below the start gives a negative overall without cost per km`() {
        val o =
            overview(
                fuel = listOf(FuelCost(date("2025-01-01"), 1_000)),
                readings = listOf(reading("2025-06-01", 9_000)),
            )
        assertEquals(-1_000, o.overall.distanceKm)
        assertNull(o.overall.costPerKmCents)
        assertEquals(o.overall.distanceKm, o.years.sumOf { it.summary.distanceKm })
    }

    @Test
    fun `cost per km is all costs over the distance`() {
        val o =
            overview(
                expenses = listOf(expense("2025-01-10", ExpenseCategory.Insurance, 40_000)),
                fuel = listOf(FuelCost(date("2025-05-01"), 10_000)),
                readings = listOf(reading("2025-12-31", 12_000)),
            )
        assertEquals(25.0, o.year(2025).costPerKmCents!!, 1e-9)
        assertEquals(25.0, o.overall.costPerKmCents!!, 1e-9)
    }

    @Test
    fun `years run without gaps from first to last data`() {
        val o =
            overview(
                expenses = listOf(expense("2022-01-01", ExpenseCategory.Gear, 100)),
                fuel = listOf(FuelCost(date("2025-01-01"), 100)),
            )
        assertEquals(listOf(2022, 2023, 2024, 2025), o.years.map { it.year })
        assertEquals(CostSummary(emptyList(), 0, 0), o.year(2023))
    }

    @Test
    fun `no data gives an empty overview`() {
        val o = overview()
        assertEquals(emptyList<YearCosts>(), o.years)
        assertEquals(CostSummary(emptyList(), 0, 0), o.overall)
        assertEquals(CostSummary(emptyList(), 0, 0), o.year(2025))
        assertEquals(0L, o.totalCostOfOwnershipCents)
    }

    @Test
    fun `total cost of ownership without purchase price is the sum of all costs`() {
        val o =
            overview(
                expenses = listOf(expense("2025-01-01", ExpenseCategory.Tax, 10_000)),
                services = listOf(ServiceCost(date("2025-02-01"), 20_000)),
                ownership = Ownership(startKm = 10_000, salePriceCents = 500_000),
            )
        assertEquals(30_000L, o.totalCostOfOwnershipCents)
    }

    @Test
    fun `total cost of ownership with purchase price subtracts the sale price`() {
        val costs = listOf(expense("2025-01-01", ExpenseCategory.Tax, 10_000))
        val sold = overview(expenses = costs, ownership = Ownership(10_000, 800_000, 500_000))
        assertEquals(310_000L, sold.totalCostOfOwnershipCents)
        val kept = overview(expenses = costs, ownership = Ownership(10_000, 800_000, null))
        assertEquals(810_000L, kept.totalCostOfOwnershipCents)
    }

    @Test
    fun `cost per km starts at the tracking start while totals count everything`() {
        val tracked =
            start.copy(
                purchasePriceCents = 500_000,
                trackingStart = TrackingStart(date("2025-07-01"), 12_000),
            )
        val o =
            overview(
                expenses =
                    listOf(
                        // Before the start: in the totals, not in cost per km
                        expense("2024-05-01", ExpenseCategory.Insurance, 30_000),
                        expense("2025-03-01", ExpenseCategory.Tax, 10_000),
                        // On the start date and after: both
                        expense("2025-07-01", ExpenseCategory.Parts, 6_000),
                        expense("2026-02-01", ExpenseCategory.Insurance, 20_000),
                    ),
                fuel = listOf(FuelCost(date("2025-06-30"), 4_000), FuelCost(date("2025-09-01"), 4_000)),
                readings =
                    listOf(
                        reading("2024-06-01", 11_000),
                        reading("2025-06-30", 11_800),
                        reading("2025-09-01", 13_000),
                        reading("2026-03-01", 14_000),
                    ),
                ownership = tracked,
            )
        // Totals, distances and total cost of ownership are untouched
        assertEquals(74_000L, o.overall.totalCents)
        assertEquals(4_000, o.overall.distanceKm)
        assertEquals(574_000L, o.totalCostOfOwnershipCents)
        assertEquals(24_000L, o.year(2025).totalCents)
        assertEquals(2_000, o.year(2025).distanceKm)
        // Overall: 30,000 cents dated from 1 Jul 2025 over 14,000 - 12,000 km
        assertEquals(30_000L, o.overall.trackedCents)
        assertEquals(2_000, o.overall.trackedDistanceKm)
        assertEquals(15.0, o.overall.costPerKmCents!!, 1e-9)
        // A year before the start has none; the start year counts from the start; years add up
        assertNull(o.year(2024).costPerKmCents)
        assertEquals(10_000L, o.year(2025).trackedCents)
        assertEquals(1_000, o.year(2025).trackedDistanceKm)
        assertEquals(20_000L, o.year(2026).trackedCents)
        assertEquals(1_000, o.year(2026).trackedDistanceKm)
        assertEquals(20.0, o.year(2026).costPerKmCents!!, 1e-9)
    }

    @Test
    fun `without a reading after the tracking start there is no cost per km`() {
        val o =
            overview(
                expenses = listOf(expense("2026-02-01", ExpenseCategory.Tax, 5_000)),
                readings = listOf(reading("2025-06-01", 15_000)),
                ownership = start.copy(trackingStart = TrackingStart(date("2026-01-01"), 15_000)),
            )
        assertEquals(5_000, o.overall.distanceKm)
        assertNull(o.overall.costPerKmCents)
        assertNull(o.year(2026).costPerKmCents)
    }

    @Test
    fun `a tracking start at the first record changes nothing`() {
        val expenses = listOf(expense("2025-03-01", ExpenseCategory.Tax, 5_000))
        val readings = listOf(reading("2025-03-01", 11_000, id = 1), reading("2026-01-05", 12_000, id = 2))
        val plain = overview(expenses = expenses, readings = readings)
        val tracked =
            overview(
                expenses = expenses,
                readings = readings,
                ownership = start.copy(trackingStart = TrackingStart(date("2025-03-01"), 10_000)),
            )
        assertEquals(plain, tracked)
    }
}
