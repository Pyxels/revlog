package de.revlog.app.ui.ride

import android.location.LocationManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.data.Vehicle
import de.revlog.app.format.formatElapsed
import de.revlog.app.format.formatRideKm
import de.revlog.app.format.formatSpeed
import de.revlog.app.format.formatTimeOfDay
import de.revlog.app.recording.AUTO_SAVE_DELAY
import de.revlog.app.recording.LiveRide
import de.revlog.app.recording.RideRecordingService
import de.revlog.app.recording.RideStatus
import de.revlog.app.ride.MAX_ACCURACY_METRES
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.OutlineButton
import de.revlog.app.ui.components.PanelMenu
import de.revlog.app.ui.components.RevlogIconButton
import de.revlog.app.ui.feedback.FeedbackButton
import de.revlog.app.ui.feedback.feedbackButtonShown
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/** A fix older than this means the receiver has lost the satellites. */
private val FixMaxAge: Duration = Duration.ofSeconds(5)

/** How long stop has to be held. */
private const val STOP_HOLD_MILLIS = 2_000

/**
 * The live ride: state and GPS, the trip distance as the dominant readout, speed, elapsed time, average and max
 * speed, the track so far, and pause or resume beside a stop that has to be held for 2 seconds. Leaving (the chevron
 * or back, [onHide]) keeps recording. [onFinish] follows once the ride is stopped; [onHide] also follows when the
 * recording is gone (discarded elsewhere).
 */
@Composable
fun RideLiveScreen(
    viewModel: RideLiveViewModel,
    onHide: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ride by viewModel.ride.collectAsStateWithLifecycle()
    val vehicleName by viewModel.vehicleName.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val currentOnHide by rememberUpdatedState(onHide)
    val currentOnFinish by rememberUpdatedState(onFinish)
    val status = ride?.status
    val restored by viewModel.restored.collectAsStateWithLifecycle()
    LaunchedEffect(ride == null, status, restored) {
        when {
            ride == null -> if (restored) currentOnHide()
            status == RideStatus.Stopped -> currentOnFinish()
        }
    }
    val context = LocalContext.current
    val gate = rememberLocationGate()
    // Elapsed time and the GPS state change with the clock, not only with new fixes
    val now by produceState(Instant.now()) {
        while (true) {
            value = Instant.now()
            delay(1_000)
        }
    }
    val locationOn =
        remember(
            now,
        ) { context.getSystemService(LocationManager::class.java).isProviderEnabled(LocationManager.GPS_PROVIDER) }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        val current = ride ?: return@Column
        LiveHeader(
            vehicleName = vehicleName,
            automatic = current.automatic,
            startedAt = current.startedAt,
            // Another vehicle to move to; not once stopped, when the finish form takes over
            vehicles =
                vehicles
                    .filter { it.id != current.vehicleId }
                    .takeIf { current.status != RideStatus.Stopped }
                    .orEmpty(),
            onChangeVehicle = viewModel::changeVehicle,
            onHide = onHide,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusBadge(current.status, deviceLeft = current.disconnectedAt != null)
                if (current.status == RideStatus.Recording || current.status == RideStatus.AutoPaused) {
                    GpsState(gpsText(current, now, locationOn))
                }
            }
            // Gone while the ride saves by itself: neither keeping nor saving it again applies
            current.disconnectedAt?.takeUnless { current.saving }?.let { at ->
                DeviceLeftPanel(
                    savesAt = at.plus(AUTO_SAVE_DELAY),
                    onKeep = viewModel::keepRecording,
                    onSaveNow = viewModel::saveNow,
                )
            }
            DistancePanel(current.distanceMetres)
            ReadoutsPanel(current, now)
            TrackPanel(current)
            if (current.status != RideStatus.Stopped) BatteryNotice()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val paused = current.status == RideStatus.Paused
                PauseButton(
                    paused = paused,
                    onClick = {
                        if (paused) {
                            gate.withLocation {
                                viewModel.resume()
                                RideRecordingService.start(context)
                            }
                        } else {
                            viewModel.pause()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                HoldToStopButton(onStop = viewModel::stop, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LiveHeader(
    vehicleName: String?,
    automatic: Boolean,
    startedAt: Instant,
    vehicles: List<Vehicle>,
    onChangeVehicle: (Long) -> Unit,
    onHide: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 4.dp, end = if (feedbackButtonShown()) 4.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RevlogIconButton(RevlogIcons.ChevronDown, stringResource(R.string.ride_hide), onHide)
        VehiclePicker(vehicleName, vehicles, onChangeVehicle, Modifier.weight(1f, fill = false))
        Text(
            text = stringResource(if (automatic) R.string.ride_live_automatic else R.string.ride_live).uppercase(),
            style = RevlogTheme.typography.labelWide,
            color = RevlogTheme.colors.muted,
            modifier = Modifier.weight(1f).padding(start = 6.dp),
        )
        Text(
            text = stringResource(R.string.ride_started_at, formatTimeOfDay(startedAt)).uppercase(),
            style = RevlogTheme.typography.labelWide,
            color = RevlogTheme.colors.muted,
        )
        FeedbackButton()
    }
}

/**
 * The vehicle's name; with other [vehicles] in the garage a tap opens a menu that moves the recording to one of
 * them.
 */
@Composable
private fun VehiclePicker(
    vehicleName: String?,
    vehicles: List<Vehicle>,
    onChangeVehicle: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        val label = stringResource(R.string.ride_change_vehicle)
        Row(
            modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(RevlogTheme.shapes.button)
                    .then(
                        if (vehicles.isEmpty()) {
                            Modifier
                        } else {
                            Modifier.clickable(onClickLabel = label, role = Role.Button) { open = true }
                        },
                    ).padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = vehicleName.orEmpty(),
                style = RevlogTheme.typography.cardTitle,
                color = RevlogTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (vehicles.isNotEmpty()) {
                Icon(
                    RevlogIcons.ChevronDown,
                    contentDescription = null,
                    tint = RevlogTheme.colors.muted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        PanelMenu(
            expanded = open && vehicles.isNotEmpty(),
            onDismiss = { open = false },
            actions = vehicles.map { MenuAction(RevlogIcons.Rides, it.name) { onChangeVehicle(it.id) } },
        )
    }
}

/**
 * The device of an automatic ride left: the recording listens to nothing and saves at [savesAt] unless the device
 * comes back; "Keep recording" goes on without it, "Save now" saves at once.
 */
@Composable
private fun DeviceLeftPanel(
    savesAt: Instant,
    onKeep: () -> Unit,
    onSaveNow: () -> Unit,
) {
    LivePanel(Modifier.padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                RevlogIcons.Bluetooth,
                contentDescription = null,
                tint = RevlogTheme.colors.accent,
                modifier = Modifier.size(22.dp),
            )
            // The status badge above already says the device left
            Text(
                stringResource(R.string.auto_saves_at_live, formatTimeOfDay(savesAt)),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.text,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlineButton(
                text = stringResource(R.string.auto_keep_recording),
                icon = RevlogIcons.Play,
                onClick = onKeep,
                modifier = Modifier.weight(1f),
            )
            OutlineButton(
                text = stringResource(R.string.auto_save_now),
                icon = RevlogIcons.Check,
                onClick = onSaveNow,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The state as a labelled badge; the label carries it, the colour only repeats it. */
@Composable
private fun StatusBadge(
    status: RideStatus,
    deviceLeft: Boolean = false,
) {
    val color =
        when (status) {
            RideStatus.Recording -> RevlogTheme.colors.overdue
            RideStatus.Paused -> RevlogTheme.colors.accent
            RideStatus.AutoPaused, RideStatus.Stopped -> RevlogTheme.colors.muted
        }
    val shape = RevlogTheme.shapes.button
    Row(
        modifier =
            Modifier
                .height(40.dp)
                .border(RevlogTheme.shapes.hairline, color, shape)
                .padding(horizontal = 12.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (status == RideStatus.Recording) {
            Box(Modifier.size(12.dp).clip(RevlogTheme.shapes.bar).background(color))
        } else {
            Icon(RevlogIcons.Pause, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        }
        val text = if (deviceLeft) stringResource(R.string.auto_device_left) else statusText(status)
        Text(text.uppercase(), style = RevlogTheme.typography.buttonLarge, color = color)
    }
}

@Composable
fun statusText(status: RideStatus): String =
    stringResource(
        when (status) {
            RideStatus.Recording -> R.string.ride_status_recording
            RideStatus.Paused -> R.string.ride_status_paused
            RideStatus.AutoPaused -> R.string.ride_status_auto_paused
            RideStatus.Stopped -> R.string.ride_status_stopped
        },
    )

@Composable
private fun gpsText(
    ride: LiveRide,
    now: Instant,
    locationOn: Boolean,
): String {
    val fixAt = ride.lastFixAt
    return stringResource(
        when {
            !locationOn -> R.string.ride_gps_off
            fixAt == null || Duration.between(fixAt, now) > FixMaxAge -> R.string.ride_gps_searching
            (ride.lastAccuracyMetres ?: 0.0) > MAX_ACCURACY_METRES -> R.string.ride_gps_weak
            else -> R.string.ride_gps_good
        },
    )
}

@Composable
private fun GpsState(text: String) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            RevlogIcons.Signal,
            contentDescription = null,
            tint = RevlogTheme.colors.text,
            modifier = Modifier.size(22.dp),
        )
        Text(text.uppercase(), style = RevlogTheme.typography.button, color = RevlogTheme.colors.text)
    }
}

/** At least three digits before the decimal; leading zeros dimmed, the tenths in the accent colour. */
private const val MIN_KM_DIGITS = 3

@Composable
private fun DistancePanel(metres: Double) {
    val tenths = (metres / 100).toLong().coerceAtLeast(0)
    val whole = (tenths / 10).toString()
    val padded = whole.padStart(MIN_KM_DIGITS, '0')
    val leadingZeros = padded.length - whole.length
    val description = stringResource(R.string.odometer_description, formatRideKm(metres))
    LivePanel(Modifier.padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.ride_distance).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.muted,
            )
            Text(
                stringResource(R.string.unit_km).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.muted,
            )
        }
        BoxWithConstraints(
            Modifier.padding(top = 12.dp).fillMaxWidth().clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            },
        ) {
            val gap = 6.dp
            val separator = 14.dp
            val cells = padded.length + 1
            val cellWidth = minOf(70.dp, (maxWidth - separator - gap * cells) / cells)
            val cellHeight = cellWidth * 108 / 70
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
                padded.forEachIndexed { index, digit ->
                    DigitCell(
                        digit,
                        cellWidth,
                        cellHeight,
                        if (index <
                            leadingZeros
                        ) {
                            RevlogTheme.colors.dim
                        } else {
                            RevlogTheme.colors.text
                        },
                        RevlogTheme.colors.line,
                    )
                }
                Box(Modifier.width(separator).height(cellHeight), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .padding(bottom = cellHeight / 5)
                            .size(10.dp)
                            .background(RevlogTheme.colors.text, RevlogTheme.shapes.bar),
                    )
                }
                DigitCell(
                    (tenths % 10).toString().single(),
                    cellWidth,
                    cellHeight,
                    RevlogTheme.colors.accent,
                    RevlogTheme.colors.accent,
                )
            }
        }
    }
}

@Composable
private fun DigitCell(
    digit: Char,
    width: Dp,
    height: Dp,
    color: Color,
    border: Color,
) {
    // The readout scales with the cell, not with the font size setting, so the digits always fit their cells
    val fontSize = with(LocalDensity.current) { (height * 0.74f).toSp() }
    Box(
        modifier =
            Modifier
                .width(width)
                .height(height)
                .background(RevlogTheme.colors.ground, RevlogTheme.shapes.well)
                .border(RevlogTheme.shapes.hairline, border, RevlogTheme.shapes.well),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            digit.toString(),
            style = RevlogTheme.typography.readout.copy(fontSize = fontSize, lineHeight = fontSize),
            color = color,
        )
    }
}

@Composable
private fun LivePanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RevlogTheme.shapes.panel
    Column(
        Modifier
            .fillMaxWidth()
            .background(RevlogTheme.colors.panel, shape)
            .border(RevlogTheme.shapes.hairline, RevlogTheme.colors.line, shape)
            .then(modifier),
    ) { content() }
}

@Composable
private fun ReadoutsPanel(
    ride: LiveRide,
    now: Instant,
) {
    val none = stringResource(R.string.figure_none)
    val stopped = ride.stoppedAt
    val elapsed = Duration.between(ride.startedAt, stopped ?: now).seconds
    LivePanel {
        Row(Modifier.fillMaxWidth()) {
            Readout(
                ride.speedMps?.let {
                    formatSpeed(it, 0)
                } ?: none,
                stringResource(R.string.ride_speed_kmh),
                large = true,
                Modifier.weight(1f),
            )
            Readout(
                formatElapsed(elapsed),
                stringResource(R.string.ride_elapsed),
                large = true,
                Modifier.weight(1f),
                divider = true,
            )
        }
        Spacer(Modifier.fillMaxWidth().height(RevlogTheme.shapes.hairline).background(RevlogTheme.colors.line))
        Row(Modifier.fillMaxWidth()) {
            Readout(
                ride.averageSpeedMps?.let {
                    formatSpeed(it, 1)
                } ?: none,
                stringResource(R.string.ride_avg_kmh),
                large = false,
                Modifier.weight(1f),
            )
            Readout(
                ride.maxSpeedMps?.let {
                    formatSpeed(it, 0)
                } ?: none,
                stringResource(R.string.ride_max_kmh),
                large = false,
                Modifier.weight(1f),
                divider = true,
            )
        }
    }
}

@Composable
private fun Readout(
    value: String,
    label: String,
    large: Boolean,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
) {
    Row(modifier.height(if (large) 82.dp else 70.dp)) {
        if (divider) {
            Spacer(
                Modifier.width(RevlogTheme.shapes.hairline).fillMaxHeight().background(RevlogTheme.colors.line),
            )
        }
        Column(
            Modifier
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .clearAndSetSemantics { contentDescription = "$label: $value" },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                value,
                style = if (large) RevlogTheme.typography.numberLarge else RevlogTheme.typography.numberMedium,
                color = RevlogTheme.colors.text,
                maxLines = 1,
            )
            Text(
                label.uppercase(),
                style = RevlogTheme.typography.label,
                color = RevlogTheme.colors.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TrackPanel(ride: LiveRide) {
    LivePanel(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.ride_track_so_far).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.muted,
            )
            Text(
                stringResource(R.string.ride_north_up).uppercase(),
                style = RevlogTheme.typography.section,
                color = RevlogTheme.colors.muted,
            )
        }
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
            if (ride.preview.all { it.isEmpty() }) {
                Text(
                    stringResource(R.string.ride_track_none),
                    style = RevlogTheme.typography.bodySmall,
                    color = RevlogTheme.colors.muted,
                )
            } else {
                TrackDrawing(
                    track = ride.preview,
                    live = true,
                    description =
                        stringResource(
                            R.string.ride_track_live_description,
                            formatRideKm(ride.distanceMetres),
                        ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun PauseButton(
    paused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .height(76.dp)
                .clip(RevlogTheme.shapes.tile)
                .background(RevlogTheme.colors.accent)
                .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (paused) RevlogIcons.Play else RevlogIcons.Pause,
            contentDescription = null,
            tint = RevlogTheme.colors.onAccent,
            modifier = Modifier.size(26.dp),
        )
        Text(
            stringResource(if (paused) R.string.ride_resume else R.string.ride_pause).uppercase(),
            style = RevlogTheme.typography.buttonLarge,
            color = RevlogTheme.colors.onAccent,
        )
    }
}

/**
 * Stop, outlined in the overdue colour: it acts only after being held for [STOP_HOLD_MILLIS], while a bar along its
 * bottom fills; letting go earlier cancels. Screen readers get it as a long press.
 */
@Composable
private fun HoldToStopButton(
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnStop by rememberUpdatedState(onStop)
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val color = RevlogTheme.colors.overdue
    val shape = RevlogTheme.shapes.tile
    val description = stringResource(R.string.ride_stop_description)
    Box(
        modifier =
            modifier
                .height(76.dp)
                .clip(shape)
                .border(RevlogTheme.shapes.hairline, color, shape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            val hold =
                                scope.launch {
                                    progress.snapTo(0f)
                                    progress.animateTo(1f, tween(STOP_HOLD_MILLIS, easing = LinearEasing))
                                    currentOnStop()
                                }
                            tryAwaitRelease()
                            if (progress.value < 1f) {
                                hold.cancel()
                                scope.launch { progress.snapTo(0f) }
                            }
                        },
                    )
                }.semantics {
                    contentDescription = description
                    role = Role.Button
                    // A screen reader holds through its long press (double tap and hold)
                    onLongClick(label = description) {
                        currentOnStop()
                        true
                    }
                },
    ) {
        Column(
            Modifier.fillMaxSize().padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(RevlogIcons.Stop, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                Text(
                    stringResource(R.string.ride_stop).uppercase(),
                    style = RevlogTheme.typography.buttonLarge,
                    color = color,
                )
            }
            Text(
                stringResource(R.string.ride_stop_hold).uppercase(),
                style = RevlogTheme.typography.label,
                color = color,
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(progress.value)
                .height(4.dp)
                .background(color),
        )
    }
}
