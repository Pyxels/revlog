package de.revlog.app.format

import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// The UI is English with fixed metric units and EUR, so numbers and dates use English formats on every device

private val DateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val DayMonthFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val WeekdayDateFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
private val MonthYearFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/** "24,318" */
fun formatKm(km: Int): String = NumberFormat.getIntegerInstance(Locale.ENGLISH).format(km)

/** "1 Dec 2026" */
fun formatDate(date: LocalDate): String = DateFormat.format(date)

/** "1 Dec", for rows under a month heading */
fun formatDayMonth(date: LocalDate): String = DayMonthFormat.format(date)

/** "Tue 1 Dec 2026" */
fun formatWeekdayDate(date: LocalDate): String = WeekdayDateFormat.format(date)

/** "December 2026" */
fun formatMonthYear(month: YearMonth): String = MonthYearFormat.format(month)

/** "1,234.50" */
fun formatCents(cents: Long): String =
    NumberFormat.getNumberInstance(Locale.ENGLISH).apply { minimumFractionDigits = 2 }.format(cents / 100.0)

/**
 * Parses an amount typed as euros ("12", "12.5", "12,50") into cents. Returns null for anything else, including
 * more than two decimals.
 */
fun parseCents(text: String): Long? {
    val match = MoneyPattern.matchEntire(text.trim()) ?: return null
    val euros = match.groupValues[1].toLongOrNull() ?: return null
    val fraction = match.groupValues[2].padEnd(2, '0')
    return euros * 100 + fraction.toLong()
}

private val MoneyPattern = Regex("""(\d{1,9})(?:[.,](\d{0,2}))?""")
