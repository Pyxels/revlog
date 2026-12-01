package de.revlog.app.ride

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.cos

class RideProfileTest {
    private val t0 = Instant.parse("2026-06-01T10:00:00Z")
    private val metresPerDegree = Math.toRadians(1.0) * 6_371_000.0

    /** A point [y] metres north of a fixed origin, [second] seconds after the start. */
    private fun point(
        second: Long,
        y: Double,
        x: Double = 0.0,
        speed: Double? = null,
        elevation: Double? = null,
    ) = GpsPoint(
        time = t0.plusSeconds(second),
        lat = 48.0 + y / metresPerDegree,
        lon = 11.0 + x / (metresPerDegree * cos(Math.toRadians(48.0))),
        elevation = elevation,
        speed = speed,
    )

    @Test
    fun `no points or no distance give no profile`() {
        assertNull(rideProfile(emptyList()))
        assertNull(rideProfile(listOf(emptyList())))
        assertNull(rideProfile(listOf(listOf(point(0, 0.0), point(5, 0.0)))))
    }

    @Test
    fun `distance runs along the segments and straight across a pause`() {
        val profile =
            rideProfile(
                listOf(
                    listOf(point(0, 0.0), point(5, 100.0)),
                    emptyList(),
                    listOf(point(60, 130.0), point(65, 230.0)),
                ),
            )!!
        assertArrayEquals(doubleArrayOf(0.0, 100.0, 130.0, 230.0), profile.distance, 0.01)
        assertArrayEquals(intArrayOf(0, 2), profile.segmentStarts)
        assertEquals(230.0, profile.totalMetres, 0.01)
        assertTrue(profile.connects(1))
        assertFalse(profile.connects(2))
        assertTrue(profile.connects(3))
        assertFalse(profile.connects(0))
    }

    @Test
    fun `stored speed wins and a missing one comes from the step`() {
        val profile =
            rideProfile(
                listOf(
                    listOf(point(0, 0.0), point(5, 100.0, speed = 25.0), point(10, 150.0)),
                    listOf(point(20, 160.0), point(30, 260.0)),
                    listOf(point(40, 300.0)),
                ),
            )!!
        val speed = profile.speed!!.values
        // First point takes its first step, the third the step ending at it
        assertEquals(20.0, speed[0], 0.01)
        assertEquals(25.0, speed[1], 0.01)
        assertEquals(10.0, speed[2], 0.01)
        assertEquals(10.0, speed[3], 0.01)
        assertEquals(10.0, speed[4], 0.01)
        // A lone point without a stored speed has none
        assertTrue(speed[5].isNaN())
        assertEquals(10.0, profile.speed!!.lowest, 0.01)
        assertEquals(25.0, profile.speed!!.highest, 0.01)
        assertEquals(0.0, profile.speed!!.range.low, 0.0)
        assertEquals(25.0, profile.speed!!.range.high, 0.01)
    }

    @Test
    fun `a step without elapsed time leaves the speed unknown`() {
        val profile = rideProfile(listOf(listOf(point(0, 0.0), point(0, 50.0))))!!
        assertNull(profile.speed)
    }

    @Test
    fun `elevation is smoothed within a segment and unknown values stay unknown`() {
        val profile =
            rideProfile(
                listOf(
                    listOf(
                        point(0, 0.0, elevation = 100.0),
                        point(5, 50.0, elevation = 110.0),
                        point(10, 100.0),
                        point(15, 150.0, elevation = 130.0),
                        point(20, 200.0, elevation = 140.0),
                    ),
                    listOf(point(30, 250.0, elevation = 500.0), point(35, 300.0, elevation = 510.0)),
                ),
            )!!
        val elevation = profile.elevation!!.values
        // Window of two on either side, known values only, never across the pause
        assertEquals(105.0, elevation[0], 1e-9)
        assertEquals((100.0 + 110.0 + 130.0) / 3, elevation[1], 1e-9)
        assertTrue(elevation[2].isNaN())
        assertEquals((110.0 + 130.0 + 140.0) / 3, elevation[3], 1e-9)
        assertEquals(135.0, elevation[4], 1e-9)
        assertEquals(505.0, elevation[5], 1e-9)
        assertEquals(505.0, elevation[6], 1e-9)
        assertEquals(105.0, profile.elevation!!.range.low, 1e-9)
        assertEquals(505.0, profile.elevation!!.range.high, 1e-9)
        assertEquals(105.0, profile.elevation!!.lowest, 1e-9)
        assertEquals(505.0, profile.elevation!!.highest, 1e-9)
    }

    @Test
    fun `fewer than two known values hide a graph`() {
        val profile = rideProfile(listOf(listOf(point(0, 0.0, elevation = 100.0), point(5, 50.0))))!!
        assertNull(profile.elevation)
        assertEquals(2, profile.size)
    }

    @Test
    fun `a flat ride gets the minimum elevation span`() {
        val profile =
            rideProfile(listOf(listOf(point(0, 0.0, elevation = 200.0), point(5, 50.0, elevation = 202.0))))!!
        assertEquals(ELEVATION_GRAPH_MIN_SPAN, profile.elevation!!.range.span, 1e-9)
    }
}
