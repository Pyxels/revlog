package de.revlog.app.ride

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.cos

class TrackProjectionTest {
    private val t0 = Instant.parse("2026-06-01T10:00:00Z")
    private val metresPerDegree = Math.toRadians(1.0) * 6_371_000.0

    /** A point [x] metres east and [y] metres north of 60° N, where a degree of longitude is half as long. */
    private fun point(
        x: Double,
        y: Double,
    ) = GpsPoint(t0, 60.0 + y / metresPerDegree, 10.0 + x / (metresPerDegree * cos(Math.toRadians(60.0))))

    @Test
    fun `a track fits the area aspect-correct, centred and north up`() {
        // 2 km east, 1 km north: on a 300 by 300 area with 50 padding, 200 units take the 2 km width
        val projected = projectTrack(listOf(listOf(point(0.0, 0.0), point(2000.0, 1000.0))), 300f, 300f, 50f)!!
        assertEquals(10.0, projected.metresPerUnit, 0.01)
        val xy = projected.segments.single()
        // West end at the left padding, east end at the right; the 100 unit tall track sits centred vertically
        assertEquals(50f, xy[0], 0.1f)
        assertEquals(200f, xy[1], 0.1f)
        assertEquals(250f, xy[2], 0.1f)
        assertEquals(100f, xy[3], 0.1f)
    }

    @Test
    fun `the taller side decides the scale`() {
        val projected = projectTrack(listOf(listOf(point(0.0, 0.0), point(100.0, 1000.0))), 400f, 200f, 0f)!!
        assertEquals(5.0, projected.metresPerUnit, 0.01)
        val xy = projected.segments.single()
        assertEquals(190f, xy[0], 0.1f)
        assertEquals(210f, xy[2], 0.1f)
        assertEquals(200f, xy[1], 0.1f)
        assertEquals(0f, xy[3], 0.1f)
    }

    @Test
    fun `segments keep their own lists, a single spot sits in the middle`() {
        val projected =
            projectTrack(listOf(listOf(point(0.0, 0.0)), emptyList(), listOf(point(0.0, 0.0))), 100f, 60f, 10f)!!
        assertEquals(2, projected.segments.size)
        assertEquals(50f, projected.segments[0][0], 0.001f)
        assertEquals(30f, projected.segments[0][1], 0.001f)
        assertNull(projectTrack(listOf(emptyList()), 100f, 60f, 10f))
    }

    @Test
    fun `the scale bar is the longest round length that fits`() {
        assertEquals(ScaleBar(10_000.0, 50f), scaleBar(metresPerUnit = 200.0, maxLength = 60f))
        assertEquals(ScaleBar(5_000.0, 50f), scaleBar(metresPerUnit = 100.0, maxLength = 60f))
        assertEquals(ScaleBar(2_000.0, 40f), scaleBar(metresPerUnit = 50.0, maxLength = 60f))
        assertEquals(ScaleBar(1.0, 1f), scaleBar(metresPerUnit = 1.0, maxLength = 1.5f))
        assertNull(scaleBar(metresPerUnit = 0.01, maxLength = 60f))
    }

    @Test
    fun `an outline fills the unit square, thinned, with the ends kept`() {
        // 1 km east in 1 m steps: about every 20th point survives at a 0.02 step, plus the last
        val line = (0..1000).map { point(it.toDouble(), 0.0) }
        val xy = trackOutline(listOf(line))!!.single()
        assertEquals(0f, xy[0], 0.001f)
        assertEquals(0.5f, xy[1], 0.001f)
        assertEquals(1f, xy[xy.size - 2], 0.001f)
        assertTrue(xy.size / 2 in 40..52)
        for (i in 2 until xy.size - 2 step 2) assertTrue(xy[i] - xy[i - 2] >= 0.02f)
        assertTrue(xy.all { it in -0.001f..1.001f })
    }

    @Test
    fun `an outline keeps a single point and both ends of a standing still segment`() {
        val still = List(5) { point(0.0, 0.0) }
        val outline = trackOutline(listOf(listOf(point(0.0, 0.0)), still))!!
        assertEquals(listOf(2, 4), outline.map { it.size })
        assertNull(trackOutline(emptyList()))
    }
}
