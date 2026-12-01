package de.revlog.app.format

import android.text.format.DateFormat
import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// Display formats follow the device locale at format time. Anything parsed back or stored stays locale-independent.

private fun formatLocale(): Locale = Locale.getDefault(Locale.Category.FORMAT)

/** The date formatters of one locale, built from its best patterns so month names and order follow the locale. */
private class DateFormats(
    val locale: Locale,
) {
    val date = formatter("dMMMy")
    val dayMonth = formatter("dMMM")
    val weekdayDate = formatter("EEEdMMMy")
    val monthYear = formatter("MMMMy")

    private fun formatter(skeleton: String) =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

@Volatile
private var cachedDateFormats: DateFormats? = null

private fun dateFormats(): DateFormats {
    val locale = formatLocale()
    return cachedDateFormats?.takeIf { it.locale == locale } ?: DateFormats(locale).also { cachedDateFormats = it }
}

/** "24,318" in English, "24.318" in German */
fun formatKm(km: Int): String = NumberFormat.getIntegerInstance(formatLocale()).format(km)

/** "1 Dec 2026" in British English, "1. Dez. 2026" in German */
fun formatDate(date: LocalDate): String = dateFormats().date.format(date)

/** "1 Dec", for rows under a month heading */
fun formatDayMonth(date: LocalDate): String = dateFormats().dayMonth.format(date)

/** "Tue 1 Dec 2026" */
fun formatWeekdayDate(date: LocalDate): String = dateFormats().weekdayDate.format(date)

/** "December 2026" */
fun formatMonthYear(month: YearMonth): String = dateFormats().monthYear.format(month)

/** "1,234.50" in English, "1.234,50" in German */
fun formatCents(
    cents: Long,
    locale: Locale = formatLocale(),
): String =
    NumberFormat
        .getNumberInstance(locale)
        .apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }.format(BigDecimal.valueOf(cents, 2))

/** The grouping separator of the device locale, for digit inputs that show thousands grouped. */
fun groupingSeparator(): Char = DecimalFormatSymbols.getInstance(formatLocale()).groupingSeparator

/**
 * Cents as they are typed back into a money field, without grouping and with the locale's decimal separator ("148,50"
 * in German, "148.50" in English); whole euros drop the decimals. Always parses back with [parseCents].
 */
fun centsInputText(
    cents: Long,
    locale: Locale = formatLocale(),
): String {
    if (cents % 100 == 0L) return (cents / 100).toString()
    val separator = DecimalFormatSymbols.getInstance(locale).decimalSeparator.takeIf { it == ',' } ?: '.'
    return String.format(Locale.ROOT, "%d%c%02d", cents / 100, separator, cents % 100)
}

/**
 * Parses an amount typed as euros ("12", "12.5", "12,50") into cents, with either '.' or ',' as the decimal
 * separator whatever the locale. Returns null for anything else, including grouping separators ("1.234,50") and more
 * than two decimals, so "1.234" never silently becomes 1.23.
 */
fun parseCents(text: String): Long? {
    val match = MoneyPattern.matchEntire(text.trim()) ?: return null
    val euros = match.groupValues[1].toLongOrNull() ?: return null
    val fraction = match.groupValues[2].padEnd(2, '0')
    return euros * 100 + fraction.toLong()
}

private val MoneyPattern = Regex("""(\d{1,9})(?:[.,](\d{0,2}))?""")
