package de.revlog.app.ui.overview

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.data.ParkedSpot
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatTimeOfDay
import de.revlog.app.format.formatWeekday
import de.revlog.app.parking.FIX_LISTEN_LIMIT
import de.revlog.app.parking.ParkedAge
import de.revlog.app.parking.ShareDay
import de.revlog.app.parking.formatCoordinates
import de.revlog.app.parking.parkedAge
import de.revlog.app.parking.shareAccuracy
import de.revlog.app.parking.shareDay
import de.revlog.app.parking.shareMapsLink
import de.revlog.app.ui.components.ConfirmDeleteDialog
import de.revlog.app.ui.components.ConfirmDialog
import de.revlog.app.ui.components.OutlineButton
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.RevlogIconButton
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.ride.rememberLocationGate
import de.revlog.app.ui.theme.RevlogTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

private const val AGE_TICK_MILLIS = 60_000L

/**
 * Where the vehicle is parked: without a spot an "I parked here" button; with one a panel with its age, the
 * coordinates, "Open in maps" (a geo: link for another app), "I parked here" to replace it after a confirmation, a
 * share button that hands a message with a maps link to the share sheet and a trash button to clear it. Progress
 * and failures show as a line below, never as a toast; while locating, the best accuracy so far with cancel and save.
 * Leaving the overview or the app stops locating.
 */
@Composable
fun ParkingSection(
    vehicleName: String,
    viewModel: ParkingViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.spot.collectAsStateWithLifecycle()
    // Leaving stops locating; a rotation (the activity recreated) keeps it, as the view model survives
    val activity = LocalActivity.current
    val leave = { if (activity?.isChangingConfigurations != true) viewModel.cancelFix() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { leave() }
    DisposableEffect(viewModel) { onDispose { leave() } }
    val loaded = state ?: return
    val context = LocalContext.current
    val gate = rememberLocationGate(R.string.parking_location_text, withNotifications = false)
    val locating = (viewModel.status as? ParkingStatus.Locating)?.listening == true
    val parkHere = { gate.withLocation(viewModel::parkHere) }
    val parkLabel = stringResource(if (locating) R.string.parking_locating else R.string.parking_park_here)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val spot = loaded.spot
        if (spot == null) {
            PanelButton(
                text = parkLabel,
                icon = RevlogIcons.Pin,
                onClick = parkHere,
                enabled = !locating,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            SpotPanel(
                spot = spot,
                parkLabel = parkLabel,
                locating = locating,
                onOpenMaps = { if (!context.openInMaps(spot, vehicleName)) viewModel.noMapsApp() },
                onParkHere = { viewModel.confirmReplace = true },
                onShare = { context.shareSpot(spot, vehicleName) },
                onClear = { viewModel.confirmClear = true },
            )
        }
        val status = viewModel.status
        if (status is ParkingStatus.Locating) {
            LocatingControls(status, onCancel = viewModel::cancelFix, onSave = viewModel::saveFix)
        } else {
            StatusLine(status)
        }
    }
    if (viewModel.confirmClear) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.parking_clear),
            text = stringResource(R.string.parking_clear_text),
            onConfirm = viewModel::clear,
            onDismiss = { viewModel.confirmClear = false },
        )
    }
    if (viewModel.confirmReplace) {
        ConfirmDialog(
            title = stringResource(R.string.parking_replace),
            text = stringResource(R.string.parking_replace_text),
            confirmLabel = stringResource(R.string.parking_replace_confirm),
            onConfirm = {
                viewModel.confirmReplace = false
                parkHere()
            },
            onDismiss = { viewModel.confirmReplace = false },
        )
    }
}

@Composable
private fun SpotPanel(
    spot: ParkedSpot,
    parkLabel: String,
    locating: Boolean,
    onOpenMaps: () -> Unit,
    onParkHere: () -> Unit,
    onShare: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Panel(modifier) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.parking_title).uppercase(),
                    style = RevlogTheme.typography.section,
                    color = RevlogTheme.colors.muted,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = parkedAgeText(spot.parkedAt).uppercase(),
                    style = RevlogTheme.typography.section,
                    color = RevlogTheme.colors.text,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                RevlogIconButton(
                    icon = RevlogIcons.Share,
                    contentDescription = stringResource(R.string.parking_share),
                    onClick = onShare,
                )
                RevlogIconButton(
                    icon = RevlogIcons.Trash,
                    contentDescription = stringResource(R.string.parking_clear),
                    onClick = onClear,
                )
            }
            Text(
                text = coordinatesText(spot),
                style = RevlogTheme.typography.numberSmall,
                color = RevlogTheme.colors.muted,
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp, end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlineButton(
                    text = stringResource(R.string.parking_open_maps),
                    icon = RevlogIcons.OpenExternal,
                    onClick = onOpenMaps,
                    modifier = Modifier.weight(1f),
                )
                OutlineButton(
                    text = parkLabel,
                    icon = RevlogIcons.Pin,
                    onClick = onParkHere,
                    modifier = Modifier.weight(1f),
                    enabled = !locating,
                )
            }
        }
    }
}

/** The best accuracy so far while locating, with cancel and save (once there is a fix). */
@Composable
private fun LocatingControls(
    status: ParkingStatus.Locating,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val best = status.best
    val text =
        when {
            best == null -> {
                stringResource(R.string.parking_locating_text)
            }

            status.listening -> {
                stringResource(R.string.parking_fix_best, best.accuracyMetres.roundToInt())
            }

            else -> {
                stringResource(
                    R.string.parking_fix_stopped,
                    FIX_LISTEN_LIMIT.toMinutes(),
                    best.accuracyMetres.roundToInt(),
                )
            }
        }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = text, style = RevlogTheme.typography.bodySmall, color = RevlogTheme.colors.muted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PanelButton(
                text = stringResource(R.string.cancel),
                icon = RevlogIcons.Close,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            )
            OutlineButton(
                text = stringResource(R.string.parking_save_fix),
                icon = RevlogIcons.Check,
                onClick = onSave,
                modifier = Modifier.weight(1f),
                enabled = best != null,
            )
        }
    }
}

@Composable
private fun StatusLine(status: ParkingStatus) {
    val (text, failed) =
        when (status) {
            ParkingStatus.Idle, is ParkingStatus.Locating -> {
                return
            }

            ParkingStatus.NoMapsApp -> {
                stringResource(R.string.parking_no_maps_app) to true
            }

            is ParkingStatus.Failed -> {
                when (status.reason) {
                    FixFailure.NotAllowed -> stringResource(R.string.parking_not_allowed)
                    FixFailure.Off -> stringResource(R.string.parking_location_off)
                    FixFailure.TimedOut -> stringResource(R.string.parking_timed_out, FIX_LISTEN_LIMIT.toMinutes())
                } to true
            }
        }
    Text(
        text = text,
        style = RevlogTheme.typography.bodySmall,
        color = if (failed) RevlogTheme.colors.overdue else RevlogTheme.colors.muted,
    )
}

/** "2 h ago", refreshed every minute while shown. */
@Composable
private fun parkedAgeText(at: Instant): String {
    val now by produceState(Instant.now()) {
        while (true) {
            delay(AGE_TICK_MILLIS)
            value = Instant.now()
        }
    }
    return when (val age = parkedAge(at, now)) {
        ParkedAge.JustNow -> stringResource(R.string.parking_just_now)
        is ParkedAge.Minutes -> stringResource(R.string.parking_minutes_ago, age.minutes)
        is ParkedAge.Hours -> stringResource(R.string.parking_hours_ago, age.hours)
        is ParkedAge.Days -> pluralStringResource(R.plurals.parking_days_ago, age.days.toInt(), age.days)
    }
}

/** "51.80035, 10.61574 · ±8 m": coordinates always with a point, so they read the same in every locale. */
@Composable
private fun coordinatesText(spot: ParkedSpot): String {
    val coordinates = formatCoordinates(spot.lat, spot.lon)
    val accuracy = spot.accuracyMetres ?: return coordinates
    return stringResource(R.string.parking_coordinates_accuracy, coordinates, accuracy.roundToInt())
}

/**
 * Hands the spot to a maps app as `geo:lat,lon?q=lat,lon(label)`; false when no app takes it. The label is the
 * vehicle name without parentheses, which would end it early.
 */
private fun Context.openInMaps(
    spot: ParkedSpot,
    vehicleName: String,
): Boolean {
    val label = Uri.encode(vehicleName.replace('(', ' ').replace(')', ' ').trim())
    val point = String.format(Locale.ROOT, "%.6f,%.6f", spot.lat, spot.lon)
    return try {
        startActivity(Intent(Intent.ACTION_VIEW, "geo:$point?q=$point($label)".toUri()))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/**
 * Hands the spot to the share sheet as a message for people: "My <vehicle> is parked here (since 14:32)", a maps
 * link anyone can tap and the coordinates. The day joins the time when the spot is not from today; a poor accuracy
 * is named as a hint to look around.
 */
private fun Context.shareSpot(
    spot: ParkedSpot,
    vehicleName: String,
) {
    val zone = ZoneId.systemDefault()
    val time = formatTimeOfDay(spot.parkedAt)
    val date = spot.parkedAt.atZone(zone).toLocalDate()
    val since =
        when (shareDay(spot.parkedAt, Instant.now(), zone)) {
            ShareDay.Today -> time
            ShareDay.Weekday -> getString(R.string.parking_share_since, formatWeekday(date), time)
            ShareDay.Date -> getString(R.string.parking_share_since, formatDate(date), time)
        }
    val link = shareMapsLink(spot.lat, spot.lon)
    val coordinates = formatCoordinates(spot.lat, spot.lon)
    val accuracy = shareAccuracy(spot.accuracyMetres)
    val text =
        if (accuracy == null) {
            getString(R.string.parking_share_text, vehicleName, since, link, coordinates)
        } else {
            getString(R.string.parking_share_text_accuracy, vehicleName, since, accuracy, link, coordinates)
        }
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, getString(R.string.parking_share)))
}
