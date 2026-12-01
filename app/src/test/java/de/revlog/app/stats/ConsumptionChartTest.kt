package de.revlog.app.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsumptionChartTest {
    private val delta = 1e-6f

    @Test
    fun `no values give no chart`() {
        assertNull(consumptionChart(emptyList(), null))
    }

    @Test
    fun `points are spaced evenly and span the values and the average`() {
        val chart = consumptionChart(listOf(4.9, 4.3, 4.6), 4.5)!!
        assertEquals(listOf(0f, 0.5f, 1f), chart.xs)
        assertEquals(4.3, chart.low, 1e-9)
        assertEquals(4.9, chart.high, 1e-9)
        assertEquals(1f, chart.ys[0], delta)
        assertEquals(0f, chart.ys[1], delta)
        assertEquals(0.5f, chart.ys[2], delta)
        assertEquals(1f / 3, chart.averageY!!, delta)
        assertEquals(1, chart.minIndex)
        assertEquals(0, chart.maxIndex)
    }

    @Test
    fun `an average outside the values widens the range`() {
        val chart = consumptionChart(listOf(5.0, 6.0), 7.0)!!
        assertEquals(5.0, chart.low, 1e-9)
        assertEquals(7.0, chart.high, 1e-9)
        assertEquals(1f, chart.averageY!!, delta)
    }

    @Test
    fun `a narrow range widens around its middle`() {
        val chart = consumptionChart(listOf(4.5, 4.6), 4.55)!!
        assertEquals(4.3, chart.low, 1e-9)
        assertEquals(4.8, chart.high, 1e-9)
        assertEquals(0.4f, chart.ys[0], delta)
        assertEquals(0.6f, chart.ys[1], delta)
    }

    @Test
    fun `the range never goes below zero`() {
        val chart = consumptionChart(listOf(0.1), null)!!
        assertEquals(0.0, chart.low, 1e-9)
        assertEquals(MIN_CHART_SPAN, chart.high, 1e-9)
    }

    @Test
    fun `a single value sits in the middle without min and max labels`() {
        val chart = consumptionChart(listOf(4.6), 4.6)!!
        assertEquals(listOf(0.5f), chart.xs)
        assertEquals(0.5f, chart.ys[0], delta)
        assertNull(chart.minIndex)
        assertNull(chart.maxIndex)
    }

    @Test
    fun `equal values label nothing, ties label the first`() {
        assertNull(consumptionChart(listOf(5.0, 5.0, 5.0), 5.0)!!.maxIndex)
        val chart = consumptionChart(listOf(5.0, 6.0, 4.0, 6.0, 4.0), null)!!
        assertEquals(2, chart.minIndex)
        assertEquals(1, chart.maxIndex)
    }
}
