package de.revlog.app.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatsTest {
    @Test
    fun `amounts parse into cents`() {
        assertEquals(1200L, parseCents("12"))
        assertEquals(1250L, parseCents("12.5"))
        assertEquals(1250L, parseCents("12,50"))
        assertEquals(1205L, parseCents("12.05"))
        assertEquals(1200L, parseCents("12."))
        assertEquals(0L, parseCents("0"))
    }

    @Test
    fun `malformed amounts do not parse`() {
        assertNull(parseCents(""))
        assertNull(parseCents("12.345"))
        assertNull(parseCents("1,200.50"))
        assertNull(parseCents("-3"))
        assertNull(parseCents(".5"))
    }
}
