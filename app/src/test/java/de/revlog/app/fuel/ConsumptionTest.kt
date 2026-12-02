package de.revlog.app.fuel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ConsumptionTest {
    private fun fill(
        id: Long,
        date: String,
        km: Int,
        litres: Double,
        priceCents: Long = (litres * 180).toLong(),
        full: Boolean = true,
        missed: Boolean = false,
    ) = FillUp(id, LocalDate.parse(date), km, litres, priceCents, full, missed)

    private val first = fill(1, "2026-01-01", 10_000, 40.0)
    private val second = fill(2, "2026-01-10", 10_500, 30.0, priceCents = 5_400)
    private val third = fill(3, "2026-01-20", 11_000, 35.0, priceCents = 6_300)

    @Test
    fun `consumption from one full tank to the next`() {
        val stats = fuelStats(listOf(first, second))
        assertEquals(1, stats.segments.size)
        assertEquals(6.0, stats.segments.single().consumption, 1e-9)
        assertEquals(6.0, stats.consumptionOf(second.id)!!, 1e-9)
        assertNull(stats.consumptionOf(first.id))
        assertEquals(6.0, stats.lastConsumption!!, 1e-9)
    }

    @Test
    fun `partial fill-ups count into the next full tank`() {
        val partial = fill(2, "2026-01-05", 10_300, 10.0, priceCents = 1_900, full = false)
        val full = fill(3, "2026-01-10", 10_800, 26.0, priceCents = 4_800)
        val segment = fuelSegments(listOf(first, partial, full)).single()
        assertEquals(first, segment.opening)
        assertEquals(full, segment.closing)
        assertEquals(36.0, segment.litres, 1e-9)
        assertEquals(6_700L, segment.costCents)
        assertEquals(800, segment.distanceKm)
        assertEquals(4.5, segment.consumption, 1e-9)
    }

    @Test
    fun `fill-ups before the first full tank are ignored`() {
        val before = fill(0, "2025-12-20", 9_700, 15.0, full = false)
        val segments = fuelSegments(listOf(before, first, second))
        assertEquals(30.0, segments.single().litres, 1e-9)
        assertEquals(first, segments.single().opening)
    }

    @Test
    fun `a missed fill-up on the closing fill-up excludes its segment only`() {
        val missedClose = second.copy(missedPrevious = true)
        val stats = fuelStats(listOf(first, missedClose, third))
        assertEquals(listOf(third), stats.segments.map { it.closing })
        assertNull(stats.consumptionOf(missedClose.id))
        assertEquals(7.0, stats.lastConsumption!!, 1e-9)
    }

    @Test
    fun `a missed fill-up on a partial excludes the segment it falls into`() {
        val partial = fill(4, "2026-01-15", 10_700, 10.0, full = false, missed = true)
        val segments = fuelSegments(listOf(first, second, partial, third))
        assertEquals(listOf(second), segments.map { it.closing })
    }

    @Test
    fun `a missed fill-up on the opening fill-up does not exclude the segment after it`() {
        val missedOpen = first.copy(missedPrevious = true)
        assertEquals(1, fuelSegments(listOf(missedOpen, second)).size)
    }

    @Test
    fun `input order does not matter`() {
        val inOrder = fuelSegments(listOf(first, second, third))
        assertEquals(inOrder, fuelSegments(listOf(third, first, second)))
        assertEquals(listOf(second, third), inOrder.map { it.closing })
    }

    @Test
    fun `on the same date the lower km comes first`() {
        val a = fill(5, "2026-01-01", 10_200, 10.0)
        val b = fill(4, "2026-01-01", 10_000, 40.0)
        val segment = fuelSegments(listOf(a, b)).single()
        assertEquals(b, segment.opening)
        assertEquals(a, segment.closing)
    }

    @Test
    fun `average is total litres over total distance, not an average of averages`() {
        // 30 l over 500 km (6.0) and 35 l over 1000 km (3.5): 65 l / 1500 km
        val far = fill(3, "2026-01-20", 11_500, 35.0, priceCents = 6_300)
        val stats = fuelStats(listOf(first, second, far))
        assertEquals(65.0 / 15, stats.averageConsumption!!, 1e-9)
        assertEquals(3.5, stats.lastConsumption!!, 1e-9)
    }

    @Test
    fun `excluded segments leave the average`() {
        val stats = fuelStats(listOf(first, second.copy(missedPrevious = true), third))
        assertEquals(7.0, stats.averageConsumption!!, 1e-9)
    }

    @Test
    fun `zero or negative distance excludes the segment without crashing`() {
        val sameKm = fill(2, "2026-01-02", 10_000, 5.0)
        val lower = fill(3, "2026-01-03", 9_900, 5.0)
        val stats = fuelStats(listOf(first, sameKm, lower))
        assertTrue(stats.segments.isEmpty())
        assertNull(stats.averageConsumption)
        assertNull(stats.lastConsumption)
    }

    @Test
    fun `a segment after a degenerate one still counts from the latest full tank`() {
        val sameKm = fill(2, "2026-01-02", 10_000, 5.0)
        val next = fill(3, "2026-01-10", 10_500, 30.0)
        val segment = fuelSegments(listOf(first, sameKm, next)).single()
        assertEquals(sameKm, segment.opening)
        assertEquals(6.0, segment.consumption, 1e-9)
    }

    @Test
    fun `zero litres excludes the segment`() {
        assertTrue(fuelSegments(listOf(first, second.copy(litres = 0.0))).isEmpty())
    }

    @Test
    fun `a single fill-up or none gives no figures`() {
        assertTrue(fuelStats(listOf(first)).segments.isEmpty())
        val empty = fuelStats(emptyList())
        assertNull(empty.averageConsumption)
        assertNull(empty.lastConsumption)
    }

    @Test
    fun `only partial fill-ups give no segment`() {
        val partials = listOf(first.copy(fullTank = false), second.copy(fullTank = false), third.copy(fullTank = false))
        assertTrue(fuelSegments(partials).isEmpty())
    }

    @Test
    fun `price per litre`() {
        assertEquals(180.0, pricePerLitreCents(second)!!, 1e-9)
        assertEquals(181.5, pricePerLitreCents(fill(9, "2026-01-01", 0, 20.0, priceCents = 3_630))!!, 1e-9)
        assertNull(pricePerLitreCents(second.copy(litres = 0.0)))
    }

    @Test
    fun `only fill-ups from the tracking start count, so the stretch across it is left out`() {
        val before = fill(4, "2025-12-01", 9_500, 30.0)
        val all = listOf(before, first, second, third)
        // first opens a stretch before the start that second closes after it; second opens the first counted one
        val tracked = trackedFillUps(all, LocalDate.parse("2026-01-05"))
        assertEquals(listOf(second, third), tracked)
        val stats = fuelStats(tracked)
        assertEquals(listOf(second.id to third.id), stats.segments.map { it.opening.id to it.closing.id })
        assertEquals(7.0, stats.averageConsumption!!, 1e-9)
        // Each fill-up's own consumption still uses all of them
        assertEquals(6.0, fuelStats(all).consumptionOf(second.id)!!, 1e-9)
        // A fill-up on the start date opens the first stretch
        assertEquals(listOf(first, second, third), trackedFillUps(all, LocalDate.parse("2026-01-01")))
    }
}
