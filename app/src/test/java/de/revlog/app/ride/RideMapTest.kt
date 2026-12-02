package de.revlog.app.ride

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos

class RideMapTest {
    private val metresPerDegree = Math.toRadians(1.0) * 6_371_000.0

    /** Latitude and longitude of the point [x] metres east and [y] metres north of 60° N, 10° E. */
    private fun latLon(
        x: Double,
        y: Double,
    ) = doubleArrayOf(60.0 + y / metresPerDegree, 10.0 + x / (metresPerDegree * cos(Math.toRadians(60.0))))

    private fun segment(vararg points: Pair<Double, Double>): DoubleArray =
        points.map { (x, y) -> latLon(x, y) }.fold(DoubleArray(0)) { all, p -> all + p }

    @Test
    fun `rides share one frame around the centre of all of them, north up`() {
        // One ride from the origin 2 km east, another from 2 km east to 2 km east and 1 km north
        val map =
            projectRides(
                listOf(
                    MapSource(1, listOf(segment(0.0 to 0.0, 2000.0 to 0.0))),
                    MapSource(2, listOf(segment(2000.0 to 0.0, 2000.0 to 1000.0))),
                ),
            )!!
        assertEquals(listOf(1L, 2L), map.rides.map { it.rideId })
        // The centre of everything is 1 km east, 500 m north; y grows southwards
        val first = map.rides[0].levels[0].single()
        assertEquals(-1000f, first[0], 1f)
        assertEquals(500f, first[1], 1f)
        assertEquals(1000f, first[2], 1f)
        assertEquals(500f, first[3], 1f)
        val second = map.rides[1].levels[0].single()
        // The rides meet where the first ends and the second starts
        assertEquals(first[2], second[0], 0.01f)
        assertEquals(first[3], second[1], 0.01f)
        assertEquals(-500f, second[3], 1f)
        assertEquals(-1000f, map.bounds.left, 1f)
        assertEquals(-500f, map.bounds.top, 1f)
        assertEquals(1000f, map.bounds.right, 1f)
        assertEquals(500f, map.bounds.bottom, 1f)
        assertEquals(1000f, map.rides[1].bounds.left, 1f)
    }

    @Test
    fun `segments stay apart and rides without points are left out`() {
        val map =
            projectRides(
                listOf(
                    MapSource(1, emptyList()),
                    MapSource(2, listOf(segment(0.0 to 0.0, 100.0 to 0.0), DoubleArray(0), segment(200.0 to 0.0))),
                ),
            )!!
        val ride = map.rides.single()
        assertEquals(2L, ride.rideId)
        assertEquals(listOf(4, 2), ride.levels[0].map { it.size })
        assertNull(projectRides(listOf(MapSource(1, emptyList()))))
        assertNull(projectRides(emptyList()))
    }

    @Test
    fun `coarser levels drop more points but keep the ends`() {
        // A zigzag of 10 m teeth over 2 km: kept at the stored level, flattened from 16 m on
        val points = (0..200).map { (it * 10.0) to (if (it % 2 == 0) 0.0 else 10.0) }.toTypedArray()
        val ride = projectRides(listOf(MapSource(1, listOf(segment(*points)))))!!.rides.single()
        assertEquals(MAP_LEVELS, ride.levels.size)
        val sizes = ride.levels.map { it.single().size / 2 }
        assertEquals(201, sizes[0])
        assertTrue(sizes[1] > 150)
        assertEquals(2, sizes[2])
        for (level in 1 until MAP_LEVELS) assertTrue(sizes[level] <= sizes[level - 1])
        val coarse = ride.levels.last().single()
        val full = ride.levels[0].single()
        assertEquals(full[0], coarse[0])
        assertEquals(full[full.size - 2], coarse[coarse.size - 2])
    }

    @Test
    fun `the level is the coarsest within a pixel`() {
        assertEquals(0, mapLevel(5.0))
        assertEquals(1, mapLevel(8.0))
        assertEquals(2, mapLevel(20.0))
        assertEquals(MAP_LEVELS - 1, mapLevel(100_000.0))
        assertEquals(0.0, mapTolerance(0), 0.0)
        assertEquals(16.0, mapTolerance(2), 0.0)
    }
}
