package de.revlog.app.ride

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Locale

class GpxTest {
    private val t0 = Instant.parse("2026-06-01T10:00:00Z")

    @Test
    fun `golden ride with two segments`() {
        val track =
            listOf(
                listOf(
                    GpsPoint(t0, 48.1, 11.5, elevation = 520.04),
                    GpsPoint(t0.plusMillis(1_700), 48.10000004, -11.50000006, elevation = null),
                ),
                emptyList(),
                listOf(GpsPoint(t0.plusSeconds(60), -0.5, 0.0, elevation = -3.25)),
            )
        val expected =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="revlog" xmlns="http://www.topografix.com/GPX/1/1" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd">
              <metadata>
                <name>Alps &amp; back</name>
                <time>2026-06-01T09:59:30Z</time>
              </metadata>
              <trk>
                <name>Alps &amp; back</name>
                <trkseg>
                  <trkpt lat="48.1000000" lon="11.5000000">
                    <ele>520.0</ele>
                    <time>2026-06-01T10:00:00Z</time>
                  </trkpt>
                  <trkpt lat="48.1000000" lon="-11.5000001">
                    <time>2026-06-01T10:00:01Z</time>
                  </trkpt>
                </trkseg>
                <trkseg>
                  <trkpt lat="-0.5000000" lon="0.0000000">
                    <ele>-3.3</ele>
                    <time>2026-06-01T10:01:00Z</time>
                  </trkpt>
                </trkseg>
              </trk>
            </gpx>

            """.trimIndent()
        assertEquals(expected, gpx("Alps & back", t0.minusSeconds(30), track))
    }

    @Test
    fun `one trkseg per non-empty segment`() {
        val segment = listOf(GpsPoint(t0, 1.0, 2.0), GpsPoint(t0.plusSeconds(1), 1.0, 2.0))
        val text = gpx("x", t0, listOf(segment, segment, emptyList(), segment))
        assertEquals(3, Regex("<trkseg>").findAll(text).count())
        assertEquals(3, Regex("</trkseg>").findAll(text).count())
        assertEquals(6, Regex("<trkpt ").findAll(text).count())
    }

    @Test
    fun `a ride without points has an empty trk`() {
        val text = gpx("x", t0, emptyList())
        assertTrue(text.contains("  <trk>\n    <name>x</name>\n  </trk>\n"))
        assertFalse(text.contains("trkseg"))
    }

    @Test
    fun `a blank title leaves out the names`() {
        assertFalse(gpx(" ", t0, emptyList()).contains("<name>"))
    }

    @Test
    fun `numbers ignore the default locale`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val text = gpx("x", t0, listOf(listOf(GpsPoint(t0, 48.25, 11.75, elevation = 1_234.5))))
            assertTrue(text.contains("lat=\"48.2500000\" lon=\"11.7500000\""))
            assertTrue(text.contains("<ele>1234.5</ele>"))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `escapes markup and quotes`() {
        assertEquals("a &amp; b &lt;c&gt; &quot;d&quot; &apos;e&apos;", escapeXml("a & b <c> \"d\" 'e'"))
        assertEquals("&amp;amp;", escapeXml("&amp;"))
    }

    @Test
    fun `keeps whitespace and non-ASCII but drops characters XML does not allow`() {
        assertEquals("a\tb\nc\rd", escapeXml("a\tb\nc\rd"))
        assertEquals("Großglockner 🏍", escapeXml("Großglockner 🏍"))
        assertEquals("ab", escapeXml("a\u0000\u0007\u001Fb"))
        assertEquals("ab", escapeXml("a\uFFFE\uFFFFb"))
        assertEquals("ab", escapeXml("a\uD83Cb"))
        assertEquals("ab", escapeXml("a\uDFCDb"))
    }

    @Test
    fun `title is escaped in the output`() {
        val text = gpx("<Ride> & \"more\"\u0001", t0, emptyList())
        assertTrue(text.contains("<name>&lt;Ride&gt; &amp; &quot;more&quot;</name>"))
    }
}
