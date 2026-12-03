package de.revlog.app.ui.ride

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.revlog.app.R
import de.revlog.app.data.Ride
import de.revlog.app.format.formatDayMonth
import de.revlog.app.format.formatRideKmWhole
import java.time.Instant
import java.time.ZoneId

/** Hours of the day from which a ride counts as a morning, afternoon or evening ride; the rest is night. */
private const val MORNING_FROM = 5
private const val AFTERNOON_FROM = 12
private const val EVENING_FROM = 17
private const val NIGHT_FROM = 21

/** The title a finished ride starts with: time of day and date of its start, "Morning ride, 21 Nov". */
@Composable
fun defaultRideTitle(start: Instant): String {
    val local = start.atZone(ZoneId.systemDefault())
    return stringResource(defaultTitleOf(local.hour), formatDayMonth(local.toLocalDate()))
}

/** [defaultRideTitle] outside of a composable, e.g. for a ride saved without the finish form. */
fun Resources.defaultRideTitle(start: Instant): String {
    val local = start.atZone(ZoneId.systemDefault())
    return getString(defaultTitleOf(local.hour), formatDayMonth(local.toLocalDate()))
}

@StringRes
private fun defaultTitleOf(hour: Int): Int =
    when (hour) {
        in MORNING_FROM until AFTERNOON_FROM -> R.string.ride_title_morning
        in AFTERNOON_FROM until EVENING_FROM -> R.string.ride_title_afternoon
        in EVENING_FROM until NIGHT_FROM -> R.string.ride_title_evening
        else -> R.string.ride_title_night
    }

/** The ride's title, or "Ride" / "Manual ride" without one. */
@Composable
fun rideTitle(ride: Ride): String =
    ride.title ?: stringResource(if (ride.manual) R.string.ride_manual else R.string.ride_untitled)

/** A duration in whole minutes, "3 h 48 min" or "48 min". */
@Composable
fun durationText(seconds: Long): String {
    val minutes = seconds.coerceAtLeast(0) / 60
    return if (minutes >= 60) {
        stringResource(R.string.duration_h_min, (minutes / 60).toInt(), (minutes % 60).toInt())
    } else {
        stringResource(R.string.duration_min, minutes.toInt())
    }
}

/**
 * The facts of a ride row: "212 km · 3 h 48 min", only the distance for a manual ride, with "Auto" after them for an
 * automatic ride.
 */
@Composable
fun rideFacts(ride: Ride): String {
    val km = stringResource(R.string.km_value, formatRideKmWhole(ride.distanceMetres.toDouble()))
    val moving = ride.movingSeconds
    val facts = if (moving == null) km else stringResource(R.string.joined_pair, km, durationText(moving))
    return if (ride.automatic) {
        stringResource(
            R.string.joined_pair,
            facts,
            stringResource(R.string.ride_auto),
        )
    } else {
        facts
    }
}

/** "18 km new" for a ride row's title line, when [newMetres] round to at least a whole km; else null. */
@Composable
fun newRoadNote(newMetres: Double?): String? =
    if (newMetres != null && newMetres > MAX_NEW_ROAD_LEFT_OUT_METRES) {
        stringResource(R.string.ride_new_road_row, formatRideKmWhole(newMetres))
    } else {
        null
    }

/** New road up to this, which rounds (half to even) to "0 km new", is left out of a ride row. */
private const val MAX_NEW_ROAD_LEFT_OUT_METRES = 500.0
