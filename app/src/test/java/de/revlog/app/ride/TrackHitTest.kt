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
    fun `at the turnaround points within the tie distance keep the leg the scrub is on`() {
        // Index 10 (100, 0) ends the way out, 11 (100, 4) starts the way back; 11 is a little nearer
        assertEquals(11, trackHit(outAndBack, 100f, 2.1f, tolerance = 24f, previous = 9))
        assertEquals(10, trackHit(outAndBack, 100f, 2.1f, tolerance = 24f, previous = 9, tie = 1f))
        assertEquals(11, trackHit(outAndBack, 100f, 1.9f, tolerance = 24f, previous = 12, tie = 1f))
        // Beyond the tie distance the nearer point wins
        assertEquals(11, trackHit(outAndBack, 100f, 3.5f, tolerance = 24f, previous = 9, tie = 1f))
    }

    @Test
    fun `a run goes on across a segment boundary`() {
        // Two segments of a ride paused in place: points 0..4 and 5..9 along y = 0, the pause between 4 and 5
        val paused = FloatArray(20).also { xy -> for (i in 0..9) xy[2 * i] = (if (i < 5) i else i - 1) * 10f }
        assertEquals(6, trackHit(paused, 51f, 0f, tolerance = 24f, previous = 4, tie = 1f))
        assertEquals(4, trackHit(paused, 40f, 0f, tolerance = 24f, previous = 3, tie = 1f))
    }

    @Test
    fun `an unknown previous index counts as none`() {
        assertEquals(18, trackHit(outAndBack, 31f, 3.5f, tolerance = 24f, previous = 99))
    }
}
