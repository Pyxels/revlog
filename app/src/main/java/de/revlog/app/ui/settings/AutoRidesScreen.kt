package de.revlog.app.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.BuildConfig
import de.revlog.app.R
import de.revlog.app.data.Vehicle
import de.revlog.app.recording.AutoRideChecklist
import de.revlog.app.recording.stopsBackgroundApps
import de.revlog.app.ui.components.MenuAction
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PanelDivider
import de.revlog.app.ui.components.PanelMenu
import de.revlog.app.ui.components.PanelSwitchRow
import de.revlog.app.ui.components.ScreenHeader
import de.revlog.app.ui.components.SwitchRow
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.ride.openSystemSettings
import de.revlog.app.ui.ride.requestNoBatteryOptimization
import de.revlog.app.ui.theme.RevlogTheme

/**
 * Settings, Automatic rides: the switch, the checklist of what they need with a button that fixes each missing
 * item (checked again on every resume), a hint for phone makers that stop background apps, and the paired devices,
 * each switched on or off with its vehicle. Debug builds add buttons that act as a device connecting or leaving.
 */
@Composable
fun AutoRidesScreen(
    viewModel: AutoRidesViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        viewModel.refresh(context)
        onPauseOrDispose {}
    }
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val archived by viewModel.archived.collectAsStateWithLifecycle()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.auto_title),
            navigationIcon = RevlogIcons.Back,
            navigationLabel = stringResource(R.string.navigate_back),
            onNavigate = onBack,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val on = enabled == true
            Panel {
                PanelSwitchRow(
                    icon = RevlogIcons.Bluetooth,
                    title = stringResource(R.string.auto_title),
                    summary = stringResource(if (on) R.string.auto_switch_on else R.string.auto_switch_off),
                    checked = on,
                    onCheckedChange = viewModel::setEnabled,
                )
            }
            Text(
                stringResource(R.string.auto_explanation),
                style = RevlogTheme.typography.bodySmall,
                color = RevlogTheme.colors.muted,
            )
            viewModel.checklist?.let { Checklist(it, onRecheck = { viewModel.refresh(context) }) }
            if (stopsBackgroundApps(Build.MANUFACTURER)) MakerHint()
            SectionLabel(stringResource(R.string.auto_devices))
            val list = devices
            val nearby = viewModel.checklist?.nearbyDevices != false
            if (!nearby) NoteText(stringResource(R.string.auto_devices_need_nearby))
            when {
                list == null -> {
                    Unit
                }

                list.isEmpty() -> {
                    if (nearby) NoteText(stringResource(R.string.auto_devices_none))
                }

                else -> {
                    Panel {
                        list.forEachIndexed { index, device ->
                            if (index > 0) PanelDivider()
                            DeviceRow(
                                device = device,
                                vehicles = vehicles,
                                archived = archived,
                                onSwitch = { viewModel.setOn(device, it) },
                                onVehicle = { viewModel.setVehicle(device, it) },
                            )
                        }
                    }
                }
            }
            if (BuildConfig.DEBUG && !list.isNullOrEmpty()) Simulate(list, onSimulate = viewModel::simulate)
        }
    }
}

/** The checklist; [onRecheck] checks again after a permission dialog. */
@Composable
private fun Checklist(
    checklist: AutoRideChecklist,
    onRecheck: () -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val appSettings = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
    val notificationSettings =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    // A refusal the system no longer asks about (denied for good) leads to the app's settings instead
    fun afterRequest(
        granted: Boolean,
        permission: String,
        fallback: Intent,
    ) {
        onRecheck()
        if (!granted && activity?.shouldShowRequestPermissionRationale(permission) == false) {
            context.openSystemSettings(fallback)
        }
    }
    val nearby =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            afterRequest(granted, Manifest.permission.BLUETOOTH_CONNECT, appSettings)
        }
    val location =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            afterRequest(
                granted[Manifest.permission.ACCESS_FINE_LOCATION] == true,
                Manifest.permission.ACCESS_FINE_LOCATION,
                appSettings,
            )
        }
    val background =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            afterRequest(granted, Manifest.permission.ACCESS_BACKGROUND_LOCATION, appSettings)
        }
    val notifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            afterRequest(granted, Manifest.permission.POST_NOTIFICATIONS, notificationSettings)
        }
    SectionLabel(stringResource(R.string.auto_checklist))
    Panel {
        ChecklistRow(
            title = stringResource(R.string.auto_check_nearby),
            ok = checklist.nearbyDevices,
            missing = stringResource(R.string.auto_check_nearby_missing),
            fix = stringResource(R.string.auto_fix_allow),
            onFix = { nearby.launch(Manifest.permission.BLUETOOTH_CONNECT) },
        )
        PanelDivider()
        ChecklistRow(
            title = stringResource(R.string.auto_check_location),
            ok = checklist.preciseLocation,
            missing = stringResource(R.string.auto_check_location_missing),
            fix = stringResource(R.string.auto_fix_allow),
            onFix = {
                location.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                )
            },
        )
        PanelDivider()
        // Android asks for location all the time only once location while in use is allowed
        ChecklistRow(
            title = stringResource(R.string.auto_check_background),
            ok = checklist.backgroundLocation,
            missing =
                stringResource(
                    if (checklist.preciseLocation) {
                        R.string.auto_check_background_missing
                    } else {
                        R.string.auto_check_background_first
                    },
                ),
            fix = stringResource(R.string.auto_fix_allow),
            fixEnabled = checklist.preciseLocation,
            onFix = { background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) },
        )
        PanelDivider()
        ChecklistRow(
            title = stringResource(R.string.auto_check_notifications),
            ok = checklist.notifications,
            missing = stringResource(R.string.auto_check_notifications_missing),
            fix = stringResource(R.string.auto_fix_allow),
            onFix = {
                val permission = Manifest.permission.POST_NOTIFICATIONS
                if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
                    // Allowed, but switched off in the system settings
                    context.openSystemSettings(notificationSettings)
                } else {
                    notifications.launch(permission)
                }
            },
        )
        PanelDivider()
        ChecklistRow(
            title = stringResource(R.string.auto_check_battery),
            ok = checklist.batteryUnrestricted,
            missing = stringResource(R.string.auto_check_battery_missing),
            fix = stringResource(R.string.auto_fix_turn_off),
            onFix = { context.requestNoBatteryOptimization() },
        )
    }
}

/** One item of the checklist: its state in words ("OK" or what is missing) and, while missing, the fix. */
@Composable
private fun ChecklistRow(
    title: String,
    ok: Boolean,
    missing: String,
    fix: String,
    onFix: () -> Unit,
    fixEnabled: Boolean = true,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(start = 16.dp, top = 10.dp, end = 12.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (ok) RevlogIcons.Check else RevlogIcons.Close,
            contentDescription = null,
            tint = if (ok) RevlogTheme.colors.text else RevlogTheme.colors.overdue,
            modifier = Modifier.size(20.dp),
        )
        Column(
            Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = RevlogTheme.typography.body, color = RevlogTheme.colors.text)
            Text(
                if (ok) stringResource(R.string.auto_check_ok) else missing,
                style = RevlogTheme.typography.bodySmall,
                color = if (ok) RevlogTheme.colors.muted else RevlogTheme.colors.overdue,
            )
        }
        if (!ok) PanelButton(text = fix, icon = null, onClick = onFix, enabled = fixEnabled)
    }
}

/** For phone makers that stop background apps on their own: where to allow the app to run. */
@Composable
private fun MakerHint() {
    Panel {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                RevlogIcons.Info,
                contentDescription = null,
                tint = RevlogTheme.colors.accent,
                modifier = Modifier.size(22.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.auto_maker_label).uppercase(),
                    style = RevlogTheme.typography.label,
                    color = RevlogTheme.colors.accent,
                )
                Text(
                    stringResource(R.string.auto_maker_text, Build.MANUFACTURER.replaceFirstChar { it.uppercase() }),
                    style = RevlogTheme.typography.bodySmall,
                    color = RevlogTheme.colors.text,
                )
            }
        }
    }
}

/** A device: its switch and, while on, the vehicle it records for. */
@Composable
private fun DeviceRow(
    device: AutoRideDevice,
    vehicles: List<Vehicle>,
    archived: List<Vehicle>,
    onSwitch: (Boolean) -> Unit,
    onVehicle: (Long?) -> Unit,
) {
    val trigger = device.trigger
    SwitchRow(
        title = device.name,
        help = if (device.paired) device.address else stringResource(R.string.auto_device_unpaired, device.address),
        checked = trigger != null,
        onCheckedChange = onSwitch,
    )
    if (trigger == null) return
    var open by rememberSaveable(device.address) { mutableStateOf(false) }
    val lastUsed = stringResource(R.string.auto_vehicle_last_used)
    val vehicleId = trigger.vehicleId
    // An archived vehicle records nothing: the last used vehicle stands in until it is restored
    val archivedName = archived.firstOrNull { it.id == vehicleId }?.name
    val current =
        vehicles.firstOrNull { it.id == vehicleId }?.name
            ?: archivedName?.let { stringResource(R.string.auto_vehicle_archived, it) }
            ?: lastUsed
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.auto_vehicle).uppercase(),
            style = RevlogTheme.typography.label,
            color = RevlogTheme.colors.muted,
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            PanelButton(text = current, icon = RevlogIcons.ChevronDown, onClick = { open = true })
            PanelMenu(
                expanded = open,
                onDismiss = { open = false },
                actions =
                    listOf(MenuAction(RevlogIcons.Rides, lastUsed) { onVehicle(null) }) +
                        vehicles.map { vehicle ->
                            MenuAction(RevlogIcons.Rides, vehicle.name) { onVehicle(vehicle.id) }
                        },
            )
        }
    }
}

/** Debug builds only: buttons that act as a device connecting or leaving, for a phone or emulator without one. */
@Composable
private fun Simulate(
    devices: List<AutoRideDevice>,
    onSimulate: (AutoRideDevice, connected: Boolean) -> Unit,
) {
    SectionLabel(stringResource(R.string.auto_simulate))
    Panel {
        devices.forEachIndexed { index, device ->
            if (index > 0) PanelDivider()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    device.name,
                    style = RevlogTheme.typography.body,
                    color = RevlogTheme.colors.text,
                    modifier = Modifier.weight(1f),
                )
                PanelButton(stringResource(R.string.auto_simulate_connect), null, { onSimulate(device, true) })
                PanelButton(
                    stringResource(R.string.auto_simulate_disconnect),
                    null,
                    { onSimulate(device, false) },
                )
            }
        }
    }
}

@Composable
private fun NoteText(text: String) {
    Text(text, style = RevlogTheme.typography.bodySmall, color = RevlogTheme.colors.muted)
}
