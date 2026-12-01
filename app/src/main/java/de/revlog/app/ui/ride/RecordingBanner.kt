package de.revlog.app.ui.ride

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.RevlogApplication
import de.revlog.app.format.formatRideKm
import de.revlog.app.recording.RideStatus
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/**
 * While a ride records (of any vehicle) or waits to be saved: a banner with its state, vehicle and distance that
 * leads back to it, [onOpenLive] or, once stopped, [onOpenFinish]. Nothing otherwise.
 */
@Composable
fun RecordingBanner(
    onOpenLive: () -> Unit,
    onOpenFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = (LocalContext.current.applicationContext as RevlogApplication).container
    val ride by container.rideRecorder.state.collectAsStateWithLifecycle()
    val current = ride ?: return
    val vehicleName by produceState<String?>(null, current.vehicleId) {
        value = container.vehicles.get(current.vehicleId)?.name
    }
    val status = statusText(current.status)
    val km = formatRideKm(current.distanceMetres)
    val color =
        when (current.status) {
            RideStatus.Recording -> RevlogTheme.colors.overdue
            RideStatus.Paused -> RevlogTheme.colors.accent
            RideStatus.AutoPaused, RideStatus.Stopped -> RevlogTheme.colors.muted
        }
    val description = stringResource(R.string.ride_banner_open, status, vehicleName.orEmpty(), km)
    val shape = RevlogTheme.shapes.panel
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(shape)
                .background(RevlogTheme.colors.panel)
                .border(RevlogTheme.shapes.hairline, color, shape)
                .clickable(role = Role.Button) {
                    if (current.status == RideStatus.Stopped) onOpenFinish() else onOpenLive()
                }.clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                }.padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (current.status == RideStatus.Recording) {
            Box(Modifier.size(10.dp).clip(RevlogTheme.shapes.bar).background(color))
        } else {
            Icon(RevlogIcons.Pause, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        }
        Text(status.uppercase(), style = RevlogTheme.typography.button, color = color)
        Text(
            text = vehicleName.orEmpty(),
            style = RevlogTheme.typography.body,
            color = RevlogTheme.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        Text(
            stringResource(R.string.km_value, km),
            style = RevlogTheme.typography.numberSmall,
            color = RevlogTheme.colors.text,
        )
        Icon(
            RevlogIcons.ChevronRight,
            contentDescription = null,
            tint = RevlogTheme.colors.muted,
            modifier = Modifier.size(20.dp),
        )
    }
}
