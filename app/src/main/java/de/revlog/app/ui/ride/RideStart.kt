package de.revlog.app.ui.ride

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.revlog.app.R
import de.revlog.app.RevlogApplication
import de.revlog.app.recording.RideRecordingService
import de.revlog.app.recording.StartResult
import de.revlog.app.ui.components.OutlineButton
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** Whether the app may record a ride: precise location while in use. */
fun Context.canRecordRides(): Boolean =
    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

/**
 * Runs an action that needs precise location ([withLocation]): at once when allowed, else after asking for it
 * (for rides with the notification permission, so the recording notification shows). A refusal shows a dialog that
 * explains it and leads to the app settings; nothing else is blocked.
 */
class LocationGate(
    val withLocation: (() -> Unit) -> Unit,
)

@Composable
fun rememberLocationGate(
    @StringRes explanation: Int = R.string.ride_location_text,
    withNotifications: Boolean = true,
): LocationGate {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var explain by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            val action = pending
            pending = null
            if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true) action?.invoke() else explain = true
        }
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            shape = RevlogTheme.shapes.panel,
            containerColor = RevlogTheme.colors.panel,
            tonalElevation = 0.dp,
            title = {
                Text(
                    stringResource(R.string.ride_location_title).uppercase(),
                    style = RevlogTheme.typography.formTitle,
                    color = RevlogTheme.colors.text,
                )
            },
            text = {
                Text(
                    stringResource(explanation),
                    style = RevlogTheme.typography.bodyLong,
                    color = RevlogTheme.colors.muted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    explain = false
                    context.openSystemSettings(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            "package:${context.packageName}".toUri(),
                        ),
                    )
                }) {
                    Text(
                        stringResource(R.string.ride_open_settings).uppercase(),
                        style = RevlogTheme.typography.button,
                        color = RevlogTheme.colors.accent,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { explain = false }) {
                    Text(
                        stringResource(R.string.cancel).uppercase(),
                        style = RevlogTheme.typography.button,
                        color = RevlogTheme.colors.accent,
                    )
                }
            },
        )
    }
    return remember(context, launcher, withNotifications) {
        LocationGate { action ->
            if (context.canRecordRides()) {
                action()
            } else {
                pending = action
                val notifications =
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
                val permissions =
                    listOfNotNull(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.POST_NOTIFICATIONS.takeUnless { notifications || !withNotifications },
                    )
                launcher.launch(permissions.toTypedArray())
            }
        }
    }
}

/**
 * Starting a ride for a vehicle: while a recording exists, [onOpenLive] leads back to it instead; otherwise the
 * location permission is checked or asked for, the recording starts with its service and [onOpenLive] follows.
 */
@Composable
fun rememberRideStarter(onOpenLive: () -> Unit): (vehicleId: Long) -> Unit {
    val context = LocalContext.current
    val gate = rememberLocationGate()
    var importRunning by rememberSaveable { mutableStateOf(false) }
    if (importRunning) {
        AlertDialog(
            onDismissRequest = { importRunning = false },
            shape = RevlogTheme.shapes.panel,
            containerColor = RevlogTheme.colors.panel,
            tonalElevation = 0.dp,
            text = {
                Text(
                    stringResource(R.string.ride_import_running),
                    style = RevlogTheme.typography.bodyLong,
                    color = RevlogTheme.colors.text,
                )
            },
            confirmButton = {
                TextButton(onClick = { importRunning = false }) {
                    Text(
                        stringResource(R.string.form_date_ok).uppercase(),
                        style = RevlogTheme.typography.button,
                        color = RevlogTheme.colors.accent,
                    )
                }
            },
        )
    }
    return remember(context, gate, onOpenLive) {
        { vehicleId ->
            val recorder = (context.applicationContext as RevlogApplication).container.rideRecorder
            if (recorder.state.value != null) {
                onOpenLive()
            } else {
                gate.withLocation {
                    when (recorder.start(vehicleId)) {
                        StartResult.Started -> {
                            RideRecordingService.start(context)
                            onOpenLive()
                        }

                        StartResult.Exists -> {
                            onOpenLive()
                        }

                        StartResult.ImportRunning -> {
                            importRunning = true
                        }

                        StartResult.Failed -> {
                            Unit
                        }
                    }
                }
            }
        }
    }
}

/** Opens a system settings screen; does nothing where the device has none for it. */
fun Context.openSystemSettings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No such settings screen on this device
    }
}

/** Whether Android's battery optimization applies to the app, which can stop a recording in the background. */
fun Context.batteryOptimized(): Boolean =
    !getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

/**
 * Asks to leave the app out of battery optimization: the system's one-tap dialog, or its list of apps where that
 * dialog is not available.
 */
@SuppressLint("BatteryLife")
fun Context.requestNoBatteryOptimization() {
    val direct =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:$packageName".toUri())
    try {
        startActivity(direct)
    } catch (_: ActivityNotFoundException) {
        openSystemSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

/** Whether battery optimization applies, checked again whenever the screen resumes. */
@Composable
fun rememberBatteryOptimized(): Boolean {
    val context = LocalContext.current
    var optimized by remember { mutableStateOf(context.batteryOptimized()) }
    LifecycleResumeEffect(context) {
        optimized = context.batteryOptimized()
        onPauseOrDispose {}
    }
    return optimized
}

/**
 * A panel saying that battery optimization can stop a recording, with a button that asks to turn it off for the
 * app. Shows only while it is on; never blocks anything.
 */
@Composable
fun BatteryNotice(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (!rememberBatteryOptimized()) return
    Panel(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    RevlogIcons.Battery,
                    contentDescription = null,
                    tint = RevlogTheme.colors.accent,
                    modifier = Modifier.size(22.dp),
                )
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.ride_battery_label).uppercase(),
                        style = RevlogTheme.typography.label,
                        color = RevlogTheme.colors.accent,
                    )
                    Text(
                        stringResource(R.string.ride_battery_text),
                        style = RevlogTheme.typography.bodySmall,
                        color = RevlogTheme.colors.text,
                    )
                }
            }
            OutlineButton(
                text = stringResource(R.string.ride_battery_action),
                icon = RevlogIcons.Battery,
                onClick = { context.requestNoBatteryOptimization() },
            )
        }
    }
}
