package de.revlog.app.parking

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/** An accuracy worse than this is named in a shared spot, as a hint to look around. */
const val SHARE_ACCURACY_LIMIT_METRES = 15

/** Which day a shared spot names besides its time: none for today, the weekday within a week, else the date. */
enum class ShareDay { Today, Weekday, Date }

/** The day part of "since …" for a spot parked [at], seen [now] in [zone]. A time after now counts as today. */
fun shareDay(
    at: Instant,
    now: Instant,
    zone: ZoneId,
): ShareDay {
    val days = ChronoUnit.DAYS.between(at.atZone(zone).toLocalDate(), now.atZone(zone).toLocalDate())
    return when {
        days <= 0 -> ShareDay.Today
        days < 7 -> ShareDay.Weekday
        else -> ShareDay.Date
    }
}

/** The accuracy to name in a shared spot, in whole metres, or null when it is unknown or good enough. */
fun shareAccuracy(accuracyMetres: Double?): Int? =
    accuracyMetres?.roundToInt()?.takeIf { it > SHARE_ACCURACY_LIMIT_METRES }

/** "51.80035, 10.61574": the coordinates of a spot, on screen and shared, always with a point. */
fun formatCoordinates(
    lat: Double,
    lon: Double,
): String = String.format(Locale.ROOT, "%.5f, %.5f", lat, lon)

/** A maps link anyone can tap in a messenger; the app itself never opens it. */
fun shareMapsLink(
    lat: Double,
    lon: Double,
): String = String.format(Locale.ROOT, "https://maps.google.com/?q=%.6f,%.6f", lat, lon)
