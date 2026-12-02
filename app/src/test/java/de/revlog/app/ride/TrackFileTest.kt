package de.revlog.app.ride

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.math.cos

class TrackFileTest {
    private val t0 = Instant.parse("2026-06-01T10:00:00Z")
    private val metresPerDegree = Math.toRadians(1.0) * 6_371_000.0

    private fun point(
        second: Long,
        x: Double,
        y: Double,
        speed: Double? = 10.0,
        elevation: Double? = null,
    ) = GpsPoint(
        time = t0.plusSeconds(second),
        lat = 48.0 + y / metresPerDegree,
        lon = 11.0 + x / (metresPerDegree * cos(Math.toRadians(48.0))),
        elevation = elevation,
        speed = speed,
    )

    private fun read(text: String) = readTrack(text.reader().buffered())

    @Test
    fun `a track reads back as written, rounded to the file's precision`() {
        val track =
            listOf(
                listOf(
                    GpsPoint(Instant.parse("2026-11-21T09:12:00.250Z"), 51.80123456789, 10.6, 512.34, 12.346),
                    GpsPoint(Instant.parse("2026-11-21T09:12:01Z"), -33.9, -70.5),
                ),
                emptyList(),
                listOf(GpsPoint(Instant.parse("2026-11-21T10:00:00Z"), 0.0, 179.9999999, -12.0, 0.0)),
            )
        val text = trackText(track)
        assertEquals(
            """
            segment,time,lat,lon,elevation,speed
            0,2026-11-21T09:12:00.250Z,51.8012346,10.6000000,512.3,12.35
            0,2026-11-21T09:12:01Z,-33.9000000,-70.5000000,,
            1,2026-11-21T10:00:00Z,0.0000000,179.9999999,-12.0,0.00

            """.trimIndent(),
            text,
        )
        val read = read(text)!!
        assertEquals(2, read.size)
        assertEquals(51.8012346, read[0][0].lat, 1e-12)
        assertEquals(512.3, read[0][0].elevation!!, 1e-12)
        assertEquals(12.35, read[0][0].speed!!, 1e-12)
        assertNull(read[0][1].elevation)
        assertNull(read[0][1].speed)
        assertEquals(Instant.parse("2026-11-21T09:12:00.250Z"), read[0][0].time)
        // What was read writes the same file again
        assertEquals(text, trackText(read))
    }

    @Test
    fun `a file without points is an empty track`() {
        assertEquals(emptyList<List<GpsPoint>>(), read(TRACK_HEADER + "\n"))
        assertEquals(emptyList<List<GpsPoint>>(), read(trackText(emptyList())))
    }

    @Test
    fun `files the app would not write are refused`() {
        val good = "0,2026-11-21T09:12:00Z,51.8000000,10.6000000,512.3,12.35"
        val bad =
            listOf(
                "segment,time,lat,lon,elevation\n$good",
                "",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,51.8,10.6,512.3",
                "$TRACK_HEADER\n1,2026-11-21T09:12:00Z,51.8,10.6,,",
                "$TRACK_HEADER\n$good\n2,2026-11-21T09:12:00Z,51.8,10.6,,",
                "$TRACK_HEADER\n$good\n-1,2026-11-21T09:12:00Z,51.8,10.6,,",
                "$TRACK_HEADER\n0,yesterday,51.8,10.6,,",
                "$TRACK_HEADER\n0,1899-12-31T23:59:59Z,51.8,10.6,,",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,91.0,10.6,,",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,51.8,-180.5,,",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,5e1,10.6,,",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,NaN,10.6,,",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,51.8,10.6,10001.0,",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,51.8,10.6,,-1.0",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,51.8,10.6,,1000.01",
                "$TRACK_HEADER\n0,2026-11-21T09:12:00Z,51.8,10.6,,,",
            )
        bad.forEachIndexed { i, text -> assertNull("case $i", read(text)) }
        assertEquals(1, read("$TRACK_HEADER\n$good")!!.size)
    }

    @Test
    fun `more points than allowed are refused`() {
        val text = trackText(listOf(List(11) { point(it.toLong(), 0.0, it * 10.0) }))
        assertNull(readTrack(text.reader().buffered(), maxPoints = 10))
        assertEquals(11, readTrack(text.reader().buffered(), maxPoints = 11)!!.pointCount)
    }

    @Test
    fun `the stored track keeps a point every 5 seconds on a straight`() {
        // 60 s straight north at 10 m/s: shape alone keeps only the ends
        val straight = List(61) { point(it.toLong(), 0.0, it * 10.0) }
        assertEquals(2, simplifyTrack(listOf(straight)).pointCount)
        val stored = storedTrack(listOf(straight))
        assertEquals((0..60 step 5).map { t0.plusSeconds(it.toLong()) }, stored.single().map { it.time })
    }

    @Test
    fun `the time floor counts from each segment's start and keeps corners too`() {
        val first = List(8) { point(it.toLong(), 0.0, it * 10.0) }
        // A right-angle corner at second 12 of the second segment, starting at second 100
        val second =
            List(13) { point(100L + it, 0.0, 1000.0 + it * 10.0) } +
                List(6) { point(113L + it, (it + 1) * 10.0, 1120.0) }
        val keep = BooleanArray(second.size)
        keepTimeFloor(second, TRACK_TIME_FLOOR, keep)
        assertEquals(listOf(0, 5, 10, 15), keep.indices.filter { keep[it] })
        val stored = storedTrack(listOf(first, second))
        assertEquals(listOf(0L, 5, 7), stored[0].map { Duration.between(t0, it.time).seconds })
        // Every 5 s from 100, the corner at 112 and the last point at 118
        assertEquals(listOf(100L, 105, 110, 112, 115, 118), stored[1].map { Duration.between(t0, it.time).seconds })
    }

    @Test
    fun `the stored track holds only values the file takes`() {
        val track =
            listOf(
                listOf(
                    point(0, 0.0, 0.0, speed = 1_200.0, elevation = 12_000.0),
                    GpsPoint(t0.plusSeconds(1), 95.0, 11.0),
                    point(2, 0.0, 20.0, speed = 20.0, elevation = 300.0),
                ),
            )
        val stored = storedTrack(track).single()
        assertEquals(2, stored.size)
        assertNull(stored[0].speed)
        // The off-range elevation is left out; the smoothed one comes from its neighbour
        assertEquals(300.0, stored[0].elevation!!, 0.0)
        assertEquals(20.0, stored[1].speed!!, 0.0)
        // So writing and reading it never fails
        assertTrue(read(trackText(storedTrack(track))) != null)
    }

    @Test
    fun `a track above the point limit is thinned until it fits`() {
        // A zigzag keeps every point by shape; 2,000 points over 2,000 s
        val zigzag = List(2_000) { point(it.toLong(), if (it % 2 == 0) 0.0 else 50.0, it * 10.0) }
        val limited = storedTrackWithin(listOf(zigzag), maxPoints = 300)
        assertTrue(limited.pointCount <= 300)
        assertEquals(zigzag.first().time, limited.first().first().time)
        assertEquals(zigzag.last().time, limited.last().last().time)
    }
}
