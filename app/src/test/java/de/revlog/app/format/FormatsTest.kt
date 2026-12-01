package de.revlog.app.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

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
    fun `amounts typed with a German decimal comma parse into cents`() {
        assertEquals(2205L, parseCents("22,05"))
        assertEquals(2250L, parseCents("22,5"))
        assertEquals(123450L, parseCents("1234,50"))
    }

    @Test
    fun `malformed amounts do not parse`() {
        assertNull(parseCents(""))
        assertNull(parseCents("12.345"))
        assertNull(parseCents("1,200.50"))
        assertNull(parseCents("-3"))
        assertNull(parseCents(".5"))
    }

    @Test
    fun `grouped amounts do not parse in any locale`() {
        assertNull(parseCents("1.234,50"))
        assertNull(parseCents("1.234"))
        assertNull(parseCents("1,234"))
    }

    @Test
    fun `input text uses the locale decimal separator without grouping`() {
        assertEquals("22,05", centsInputText(2205, Locale.GERMANY))
        assertEquals("1234,50", centsInputText(123450, Locale.GERMANY))
        assertEquals("22.05", centsInputText(2205, Locale.UK))
        assertEquals("1234.50", centsInputText(123450, Locale.US))
        assertEquals("1500", centsInputText(150000, Locale.GERMANY))
    }

    @Test
    fun `input text parses back in every locale`() {
        val locales = listOf(Locale.GERMANY, Locale.UK, Locale.US, Locale.FRANCE, Locale.forLanguageTag("de-CH"))
        for (locale in locales) {
            for (cents in listOf(0L, 5L, 2205L, 123450L, 99_999_999_99L)) {
                assertEquals("$locale $cents", cents, parseCents(centsInputText(cents, locale)))
            }
        }
    }

    @Test
    fun `money displays in the locale format`() {
        assertEquals("1.234,50", formatCents(123450, Locale.GERMANY))
        assertEquals("1,234.50", formatCents(123450, Locale.US))
        assertEquals("0,00", formatCents(0, Locale.GERMANY))
    }

    @Test
    fun `litres parse into millilitres with either decimal separator`() {
        assertEquals(12_000, parseMillilitres("12"))
        assertEquals(12_600, parseMillilitres("12.6"))
        assertEquals(12_600, parseMillilitres("12,6"))
        assertEquals(12_634, parseMillilitres("12,634"))
        assertEquals(5, parseMillilitres("0.005"))
        assertEquals(12_000, parseMillilitres("12."))
    }

    @Test
    fun `malformed or grouped litres do not parse`() {
        assertNull(parseMillilitres(""))
        assertNull(parseMillilitres("12.6345"))
        assertNull(parseMillilitres("1.234,5"))
        assertNull(parseMillilitres("-3"))
        assertNull(parseMillilitres(",5"))
        assertNull(parseMillilitres("\u0661\u0662"))
    }

    @Test
    fun `litres input text drops trailing zeros and parses back in every locale`() {
        assertEquals("12,6", millilitresInputText(12_600, Locale.GERMANY))
        assertEquals("12.6", millilitresInputText(12_600, Locale.UK))
        assertEquals("40", millilitresInputText(40_000, Locale.GERMANY))
        assertEquals("0.005", millilitresInputText(5, Locale.US))
        val locales = listOf(Locale.GERMANY, Locale.UK, Locale.US, Locale.FRANCE, Locale.forLanguageTag("de-CH"))
        for (locale in locales) {
            for (ml in listOf(0, 5, 12_600, 12_634, 99_999_999)) {
                assertEquals("$locale $ml", ml, parseMillilitres(millilitresInputText(ml, locale)))
            }
        }
    }

    @Test
    fun `fuel figures follow the locale`() {
        assertEquals("12,6", formatLitres(12_600, Locale.GERMANY))
        assertEquals("12.634", formatLitres(12_634, Locale.UK))
        assertEquals("40.0", formatLitres(40_000, Locale.UK))
        assertEquals("4,6", formatConsumption(4.57, Locale.GERMANY))
        assertEquals("1.750", formatPricePerLitre(175.0, Locale.UK))
        assertEquals("0,21", formatCostPerKm(20.8, Locale.GERMANY))
    }
}
