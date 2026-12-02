package de.revlog.app.ride

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.cos

class NewRoadTest {
    private val metresPerDegree = Math.toRadians(1.0) * 6_371_000.0

    /** Latitude and longitude of the point [x] metres east and [y] metres north of 48° N, 11° E. */
    private fun latLon(
        x: Double,
        y: Double,
    ) = doubleArrayOf(48.0 + y / metresPerDegree, 11.0 + x / (metresPerDegree * cos(Math.toRadians(48.0))))

    private fun segment(vararg points: Pair<Double, Double>): DoubleArray =
        points.map { (x, y) -> latLon(x, y) }.fold(DoubleArray(0)) { all, p -> all + p }

    private fun ride(
        id: Long,
        minute: Long,
        vararg segments: DoubleArray,
    ) = RoadRide(id, Instant.ofEpochSecond(1_800_000_000L + 60 * minute), segments.toList())

    private fun km(metres: Double) = metres / 1000

    @Test
    fun `a first ride is all new road`() {
        val result = newRoads(listOf(ride(1, 0, segment(0.0 to 0.0, 5000.0 to 0.0))))
        val road = result.getValue(1)
        assertEquals(5.0, km(road.newMetres), 0.01)
        assertEquals(listOf(TrackStretch(0, 0.0, 1.0)), road.stretches)
    }

    @Test
    fun `the same road again a few metres off is not new`() {
        val result =
            newRoads(
                listOf(
                    ride(1, 0, segment(0.0 to 0.0, 5000.0 to 0.0)),
                    // GPS offset of 8 m sideways, points in other places along the road
                    ride(2, 60, segment(-30.0 to 8.0, 1234.0 to 6.0, 3000.0 to 9.0, 5010.0 to 7.0)),
                ),
            )
        assertEquals(0.0, result.getValue(2).newMetres, 0.0)
        assertTrue(result.getValue(2).stretches.isEmpty())
    }

    @Test
    fun `an out-and-back is new only on the way out`() {
        val road = newRoads(listOf(ride(1, 0, segment(0.0 to 0.0, 4000.0 to 0.0, 0.0 to 5.0)))).getValue(1)
        // The turn adds no more than the lag of the ride's own cells
        assertEquals(4.0, km(road.newMetres), 0.2)
        assertEquals(1, road.stretches.size)
        assertEquals(0.0, road.stretches.single().from, 0.0)
    }

    @Test
    fun `a short detour is not new, a new branch is`() {
        val result =
            newRoads(
                listOf(
                    ride(1, 0, segment(0.0 to 0.0, 5000.0 to 0.0)),
                    // Along the known road with a 100 m detour north and back at 2 km
                    ride(2, 60, segment(0.0 to 0.0, 2000.0 to 0.0, 2000.0 to 100.0, 2050.0 to 100.0, 2050.0 to 0.0)),
                    // A branch 3 km north from 1 km
                    ride(3, 120, segment(0.0 to 0.0, 1000.0 to 0.0, 1000.0 to 3000.0)),
                ),
            )
        assertEquals(0.0, result.getValue(2).newMetres, 0.0)
        val branch = result.getValue(3)
        // The first 25 to 50 m off the known road are still beside it
        assertEquals(3.0, km(branch.newMetres), 0.06)
        val stretch = branch.stretches.single()
        assertEquals(0, stretch.segment)
        assertTrue(stretch.from in 1.0..1.03)
        assertEquals(2.0, stretch.to, 0.0)
    }

    @Test
    fun `pauses do not join stretches`() {
        // Two 150 m pieces of new road on either side of a pause: each alone is too short
        val road =
            newRoads(
                listOf(ride(1, 0, segment(0.0 to 0.0, 150.0 to 0.0), segment(150.0 to 0.0, 300.0 to 0.0))),
            ).getValue(1)
        assertEquals(0.0, road.newMetres, 0.0)
        // The same 300 m without the pause is new
        val whole = newRoads(listOf(ride(1, 0, segment(0.0 to 0.0, 300.0 to 0.0)))).getValue(1)
        assertEquals(300.0, whole.newMetres, 1.0)
    }

    @Test
    fun `rides count in order of their start, not their id`() {
        val result =
            newRoads(
                listOf(
                    ride(1, 60, segment(0.0 to 0.0, 3000.0 to 0.0)),
                    ride(2, 0, segment(0.0 to 0.0, 3000.0 to 0.0)),
                ),
            )
        assertEquals(3000.0, result.getValue(2).newMetres, 1.0)
        assertEquals(0.0, result.getValue(1).newMetres, 0.0)
    }

    @Test
    fun `rides without a line are left out`() {
        val result = newRoads(listOf(ride(1, 0), ride(2, 1, segment(0.0 to 0.0)), ride(3, 2, DoubleArray(0))))
        assertTrue(result.isEmpty())
    }

    @Test
    fun `stretches count non-empty segments and mark where along the track they are`() {
        val road =
            newRoads(
                listOf(
                    ride(1, 0, segment(0.0 to 0.0, 1000.0 to 0.0)),
                    // Empty segment, then known 1 km, then 1 km new east of it
                    ride(2, 60, DoubleArray(0), segment(0.0 to 0.0, 1000.0 to 0.0, 2000.0 to 0.0)),
                ),
            ).getValue(2)
        val stretch = road.stretches.single()
        assertEquals(0, stretch.segment)
        // New from a little past point 1, where the old road's cells end, to the end
        assertTrue(stretch.from in 1.0..1.06)
        assertEquals(2.0, stretch.to, 1e-9)
        assertEquals(road.newMetres, (2.0 - stretch.from) * 1000, 1.0)
    }

    @Test
    fun `roads ridden counts every road once`() {
        val rides =
            listOf(
                ride(1, 0, segment(0.0 to 0.0, 5000.0 to 0.0)),
                ride(2, 60, segment(0.0 to 3.0, 5000.0 to 3.0, 5000.0 to 2000.0)),
            )
        assertEquals(7.0, km(roadsRiddenMetres(rides)), 0.06)
    }

    @Test
    fun `a new street crossing known roads counts without the crossings`() {
        val result =
            newRoads(
                listOf(
                    // Two known roads running north, 180 m apart
                    ride(1, 0, segment(0.0 to -1000.0, 0.0 to 1000.0), segment(180.0 to -1000.0, 180.0 to 1000.0)),
                    // A new street east from 150 m before the first to 150 m past the second
                    ride(2, 60, segment(-150.0 to 0.0, 330.0 to 0.0)),
                ),
            )
        val road = result.getValue(2)
        // 480 m less two crossings of 50 to 100 m each
        assertTrue(road.newMetres in 280.0..380.0)
        // Drawn without the crossings: three pieces
        assertEquals(3, road.stretches.size)
    }

    @Test
    fun `of two rides starting at once the lower id gets the road`() {
        val result =
            newRoads(
                listOf(
                    ride(7, 0, segment(0.0 to 0.0, 3000.0 to 0.0)),
                    ride(3, 0, segment(0.0 to 0.0, 3000.0 to 0.0)),
                ),
            )
        assertEquals(3000.0, result.getValue(3).newMetres, 1.0)
        assertEquals(0.0, result.getValue(7).newMetres, 0.0)
    }

    @Test
    fun `a ride across the 180th meridian goes the short way`() {
        val west = 179.99
        val east = -179.99
        // About 1.5 km at 48 degrees north between the two longitudes; straight through the grid, not round the world
        val road = newRoads(listOf(ride(1, 0, doubleArrayOf(48.0, west, 48.0, east)))).getValue(1)
        assertEquals(1490.0, road.newMetres, 20.0)
    }

    @Test
    fun `a stretch is cut out of the drawn segment`() {
        val xy = floatArrayOf(0f, 0f, 10f, 0f, 10f, 10f, 20f, 10f)
        assertTrue(floatArrayOf(5f, 0f, 10f, 0f, 10f, 10f, 15f, 10f).contentEquals(stretchOf(xy, 0.5, 2.5)))
        assertTrue(floatArrayOf(10f, 2f, 10f, 8f).contentEquals(stretchOf(xy, 1.2, 1.8)))
        assertTrue(floatArrayOf(0f, 0f, 10f, 0f, 10f, 10f, 20f, 10f).contentEquals(stretchOf(xy, 0.0, 3.0)))
    }
}
