package de.revlog.app.parking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ParkedShareTest {
    private val zone = ZoneId.of("Europe/Berlin")

    @Test
    fun `the day is named only when the spot is not from today`() {
        val now = Instant.parse("2026-12-02T10:00:00Z")
        assertEquals(ShareDay.Today, shareDay(Instant.parse("2026-12-01T23:30:00Z"), now, zone))
        assertEquals(ShareDay.Weekday, shareDay(Instant.parse("2026-12-01T22:30:00Z"), now, zone))
        assertEquals(ShareDay.Weekday, shareDay(Instant.parse("2026-11-26T10:00:00Z"), now, zone))
        assertEquals(ShareDay.Date, shareDay(Instant.parse("2026-11-25T10:00:00Z"), now, zone))
        assertEquals(ShareDay.Today, shareDay(Instant.parse("2026-12-02T12:00:00Z"), now, zone))
    }

    @Test
    fun `accuracy is named only when poor`() {
        assertNull(shareAccuracy(null))
        assertNull(shareAccuracy(8.0))
        assertNull(shareAccuracy(15.4))
        assertEquals(16, shareAccuracy(15.6))
        assertEquals(40, shareAccuracy(40.0))
    }

    @Test
    fun `link and coordinates use a point in every locale`() {
        assertEquals("https://maps.google.com/?q=51.800354,-10.615740", shareMapsLink(51.8003541, -10.61574))
        assertEquals("51.80035, -10.61574", formatCoordinates(51.8003541, -10.61574))
    }
}
