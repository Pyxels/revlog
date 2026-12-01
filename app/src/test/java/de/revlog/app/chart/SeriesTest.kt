package de.revlog.app.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesTest {
    @Test
    fun `nearest index snaps to the closer neighbour`() {
        val xs = doubleArrayOf(0.0, 10.0, 20.0, 40.0)
        assertEquals(0, nearestIndex(xs, -5.0))
        assertEquals(0, nearestIndex(xs, 4.9))
        assertEquals(1, nearestIndex(xs, 5.1))
        assertEquals(2, nearestIndex(xs, 29.0))
        assertEquals(3, nearestIndex(xs, 31.0))
        assertEquals(3, nearestIndex(xs, 100.0))
    }

    @Test
    fun `nearest index takes the lower index on a tie and the first of repeated values`() {
        assertEquals(0, nearestIndex(doubleArrayOf(0.0, 10.0), 5.0))
        val paused = doubleArrayOf(0.0, 10.0, 10.0, 10.0, 20.0)
        assertEquals(1, nearestIndex(paused, 10.0))
        assertEquals(1, nearestIndex(paused, 11.0))
        assertEquals(4, nearestIndex(paused, 16.0))
        assertEquals(2, nearestIndex(doubleArrayOf(0.0, 5.0, 7.0, 7.0), 9.0))
    }

    @Test
    fun `nearest index of nothing is -1`() {
        assertEquals(-1, nearestIndex(DoubleArray(0), 1.0))
    }

    @Test
    fun `value range spans the finite values`() {
        val range = valueRange(doubleArrayOf(Double.NaN, 300.0, 520.0, 410.0), minSpan = 20.0)!!
        assertEquals(300.0, range.low, 1e-9)
        assertEquals(520.0, range.high, 1e-9)
        assertEquals(0.5, range.fraction(410.0), 1e-9)
    }

    @Test
    fun `a narrow value range widens around its middle but not below 0`() {
        val range = valueRange(doubleArrayOf(100.0, 104.0), minSpan = 20.0)!!
        assertEquals(92.0, range.low, 1e-9)
        assertEquals(112.0, range.high, 1e-9)
        val low = valueRange(doubleArrayOf(2.0, 4.0), minSpan = 20.0)!!
        assertEquals(0.0, low.low, 1e-9)
        assertEquals(20.0, low.high, 1e-9)
        val below = valueRange(doubleArrayOf(-3.0, -1.0), minSpan = 20.0)!!
        assertEquals(-12.0, below.low, 1e-9)
    }

    @Test
    fun `a range from zero starts at 0 and spans at least the minimum`() {
        val range = valueRange(doubleArrayOf(12.0, 30.0), minSpan = 5.0, fromZero = true)!!
        assertEquals(0.0, range.low, 1e-9)
        assertEquals(30.0, range.high, 1e-9)
        val slow = valueRange(doubleArrayOf(0.0, 1.0), minSpan = 5.0, fromZero = true)!!
        assertEquals(5.0, slow.high, 1e-9)
    }

    @Test
    fun `no finite value gives no range`() {
        assertNull(valueRange(doubleArrayOf(Double.NaN), minSpan = 1.0))
        assertNull(valueRange(DoubleArray(0), minSpan = 1.0))
    }
}
