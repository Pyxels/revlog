package de.revlog.app.ride

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackHitTest {
    /** Out along y = 0 from x = 0 to 100 (indices 0..10), back along y = 4 (indices 11..21). */
    private val outAndBack =
        FloatArray(44).also { xy ->
            for (i in 0..10) {
                xy[2 * i] = i * 10f
                xy[2 * i + 1] = 0f
            }
            for (i in 0..10) {
                xy[2 * (11 + i)] = 100f - i * 10f
                xy[2 * (11 + i) + 1] = 4f
            }
        }

    @Test
    fun `without a previous index the nearest point wins`() {
        assertEquals(3, trackHit(outAndBack, 31f, 1f, tolerance = 24f))
        assertEquals(18, trackHit(outAndBack, 31f, 3.5f, tolerance = 24f))
    }

    @Test
    fun `nothing to hit gives -1`() {
        assertEquals(-1, trackHit(FloatArray(0), 0f, 0f, tolerance = 24f, previous = 2))
    }

    @Test
    fun `a scrub stays on its stretch where the ride passes twice`() {
        // Finger on the way back, but the scrub is on the way out: it stays out and follows the finger
        assertEquals(3, trackHit(outAndBack, 31f, 3.5f, tolerance = 24f, previous = 2))
        assertEquals(7, trackHit(outAndBack, 69f, 4f, tolerance = 24f, previous = 6))
        // On the way back it stays back
        assertEquals(18, trackHit(outAndBack, 31f, 1f, tolerance = 24f, previous = 19))
    }

    @Test
    fun `the scrub moves on along its stretch instead of sticking to the previous point`() {
        assertEquals(6, trackHit(outAndBack, 60f, 0f, tolerance = 24f, previous = 4))
    }

    @Test
    fun `a stretch out of reach of the finger is left`() {
        // A crossing: points 0..4 along y = 0, points 5..9 along x = 20 from y = -40 to 40
        val crossing =
            floatArrayOf(0f, 0f, 10f, 0f, 20f, 0f, 30f, 0f, 40f, 0f) +
                floatArrayOf(20f, -40f, 20f, -20f, 20f, 0f, 20f, 20f, 20f, 40f)
        // Near the crossing the scrub keeps its stretch
        assertEquals(2, trackHit(crossing, 21f, 1f, tolerance = 24f, previous = 1))
        assertEquals(7, trackHit(crossing, 21f, 1f, tolerance = 24f, previous = 8))
        // Far up the other road it jumps there
        assertEquals(9, trackHit(crossing, 20f, 40f, tolerance = 24f, previous = 1))
    }

    @Test
    fun `an unknown previous index counts as none`() {
        assertEquals(18, trackHit(outAndBack, 31f, 3.5f, tolerance = 24f, previous = 99))
    }
}
