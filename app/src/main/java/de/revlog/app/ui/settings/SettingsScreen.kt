package de.revlog.app.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.attachment.MAX_FILE_BYTES
import de.revlog.app.export.ImportError
import de.revlog.app.export.ImportPreview
import de.revlog.app.export.MAX_DATA_BYTES
import de.revlog.app.export.MAX_STAGED_BYTES
import de.revlog.app.export.MAX_STAGED_FILES
import de.revlog.app.export.Section
import de.revlog.app.export.exportFileName
import de.revlog.app.format.formatDate
import de.revlog.app.notification.REMINDER_CHANNEL_ID
import de.revlog.app.recording.autoRideChecklist
import de.revlog.app.ui.components.FactPanel
import de.revlog.app.ui.components.FactRow
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PanelDivider
import de.revlog.app.ui.components.PanelRow
import de.revlog.app.ui.components.PanelSwitchRow
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.ScreenHeader
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.ride.rememberBatteryOptimized
import de.revlog.app.ui.ride.requestNoBatteryOptimization
import de.revlog.app.ui.theme.RevlogTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** Accepted when picking an export; providers label zips differently, and the content is checked anyway. */
private val ZipTypes = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

/** Reminder notifications, and export and import through the system file picker with progress and result. */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenAutoRides: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) viewModel.export(uri)
        }
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.read(uri)
        }
    val state = viewModel.state
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val remindersEnabled by viewModel.remindersEnabled.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshCanNotify()
        onPauseOrDispose {}
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            viewModel.refreshCanNotify()
            if (granted) viewModel.setRemindersEnabled(true)
        }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.settings_title),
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
            RemindersSection(
                enabled = remindersEnabled,
                canNotify = viewModel.canNotify,
                onToggle = { checked ->
                    if (viewModel.canNotify) {
                        viewModel.setRemindersEnabled(checked)
                    } else {
                        // Not allowed: ask while the system still shows its dialog, else open the app's settings
                        scope.launch {
                            val permission = Manifest.permission.POST_NOTIFICATIONS
                            val dialogShows =
                                !viewModel.permissionAsked() ||
                                    activity?.shouldShowRequestPermissionRationale(permission) == true
                            val granted =
                                context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
                            if (!granted && dialogShows) {
                                viewModel.markPermissionAsked()
                                permissionLauncher.launch(permission)
                            } else {
                                viewModel.setRemindersEnabled(true)
                                context.openSettings(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                )
                            }
                        }
                    }
                },
                onOpenChannel = {
                    context.openSettings(
                        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .putExtra(Settings.EXTRA_CHANNEL_ID, REMINDER_CHANNEL_ID),
                    )
                },
            )
            RidesSection(
                autoRidesEnabled = viewModel.autoRidesEnabled.collectAsStateWithLifecycle().value,
                onOpenAutoRides = onOpenAutoRides,
            )
            SectionLabel(stringResource(R.string.settings_data))
            Panel {
                PanelRow(
                    icon = RevlogIcons.Export,
                    title = stringResource(R.string.settings_export),
                    summary = stringResource(R.string.settings_export_summary),
                    enabled = !viewModel.busy,
                    onClick = {
                        try {
                            exportLauncher.launch(exportFileName(LocalDate.now()))
                        } catch (_: ActivityNotFoundException) {
                            viewModel.pickerUnavailable(export = true)
                        }
                    },
                )
                PanelDivider()
                PanelRow(
                    icon = RevlogIcons.Import,
                    title = stringResource(R.string.settings_import),
                    summary = stringResource(R.string.settings_import_summary),
                    enabled = !viewModel.busy,
                    onClick = {
                        try {
                            importLauncher.launch(ZipTypes)
                        } catch (_: ActivityNotFoundException) {
                            viewModel.pickerUnavailable(export = false)
                        }
                    },
                )
            }
            TransferStatus(
                state = state,
                onConfirm = viewModel::confirmImport,
                onCancel = viewModel::cancelImport,
            )
            FeedbackSection(
                enabled = viewModel.feedbackMode.collectAsStateWithLifecycle().value,
                reportCount = viewModel.reportCount.collectAsStateWithLifecycle().value,
                onToggle = viewModel::setFeedbackMode,
                onOpenReports = onOpenReports,
            )
            SectionLabel(stringResource(R.string.settings_about))
            Panel {
                PanelRow(
                    icon = RevlogIcons.Info,
                    title = stringResource(R.string.settings_about_row),
                    summary = stringResource(R.string.settings_about_summary, viewModel.appVersion),
                    onClick = onOpenAbout,
                )
            }
        }
    }
}

/** The reminder notification switch and a shortcut to the system settings of the reminder channel. */
@Composable
private fun RemindersSection(
    enabled: Boolean?,
    canNotify: Boolean,
    onToggle: (Boolean) -> Unit,
    onOpenChannel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(stringResource(R.string.settings_reminders))
        Panel {
            PanelSwitchRow(
                icon = RevlogIcons.Bell,
                title = stringResource(R.string.settings_notifications),
                summary =
                    stringResource(
                        when {
                            !canNotify -> R.string.settings_notifications_blocked
                            enabled == false -> R.string.settings_notifications_off
                            else -> R.string.settings_notifications_on
                        },
                    ),
                checked = canNotify && enabled == true,
                onCheckedChange = onToggle,
            )
            PanelDivider()
            PanelRow(
                icon = RevlogIcons.Settings,
                title = stringResource(R.string.settings_notification_channel),
                summary = stringResource(R.string.settings_notification_channel_summary),
                onClick = onOpenChannel,
            )
        }
    }
}

/**
 * Battery optimization of the app, checked again on every resume: while it is on, tapping asks to turn it off
 * (it can stop a ride recording in the background); while off, tapping opens the system list to change it back.
 * Then the row to automatic rides, which says whether they are on and complete.
 */
@Composable
private fun RidesSection(
    autoRidesEnabled: Boolean?,
    onOpenAutoRides: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val optimized = rememberBatteryOptimized()
    var autoComplete by remember { mutableStateOf(context.autoRideChecklist().complete) }
    LifecycleResumeEffect(context) {
        autoComplete = context.autoRideChecklist().complete
        onPauseOrDispose {}
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(stringResource(R.string.settings_rides))
        Panel {
            PanelRow(
                icon = RevlogIcons.Battery,
                title = stringResource(R.string.settings_battery),
                summary =
                    stringResource(
                        if (optimized) R.string.settings_battery_on else R.string.settings_battery_off,
                    ),
                onClick = {
                    if (optimized) {
                        context.requestNoBatteryOptimization()
                    } else {
                        context.openSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                },
            )
            PanelDivider()
            PanelRow(
                icon = RevlogIcons.Bluetooth,
                title = stringResource(R.string.auto_title),
                summary =
                    stringResource(
                        when {
                            autoRidesEnabled != true -> R.string.auto_row_off
                            autoComplete -> R.string.auto_row_on
                            else -> R.string.auto_row_missing
                        },
                    ),
                onClick = onOpenAutoRides,
            )
        }
    }
}

/**
 * Feedback mode (a Feedback button on every screen, off by default) and, while it is on or reports are stored, the
 * Reports row with their count.
 */
@Composable
private fun FeedbackSection(
    enabled: Boolean?,
    reportCount: Int?,
    onToggle: (Boolean) -> Unit,
    onOpenReports: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val on = enabled == true
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(stringResource(R.string.settings_feedback))
        Panel {
            PanelSwitchRow(
                icon = RevlogIcons.Feedback,
                title = stringResource(R.string.settings_feedback_mode),
                summary =
                    stringResource(if (on) R.string.settings_feedback_mode_on else R.string.settings_feedback_mode_off),
                checked = on,
                onCheckedChange = onToggle,
            )
            if (on || (reportCount ?: 0) > 0) {
                PanelDivider()
                PanelRow(
                    icon = RevlogIcons.Document,
                    title = stringResource(R.string.feedback_reports),
                    summary = stringResource(R.string.settings_feedback_reports_summary),
                    count = reportCount,
                    onClick = onOpenReports,
                )
            }
        }
    }
}

/** Opens a system settings screen; does nothing where the device has none for it. */
private fun Context.openSettings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No such settings screen on this device
    }
}

@Composable
internal fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = RevlogTheme.typography.section,
        color = RevlogTheme.colors.muted,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun TransferStatus(
    state: TransferState,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unchanged = stringResource(R.string.transfer_unchanged)
    when (state) {
        TransferState.Idle -> {
            Unit
        }

        TransferState.Exporting -> {
            StatusPanel(title = stringResource(R.string.transfer_exporting), text = null, modifier = modifier)
        }

        TransferState.Reading -> {
            StatusPanel(title = stringResource(R.string.transfer_reading), text = null, modifier = modifier)
        }

        TransferState.Importing -> {
            StatusPanel(title = stringResource(R.string.transfer_importing), text = null, modifier = modifier)
        }

        is TransferState.Confirm -> {
            ConfirmImport(state.preview, onConfirm, onCancel, modifier)
        }

        is TransferState.Exported -> {
            StatusPanel(stringResource(R.string.transfer_exported), countsText(state.counts), modifier)
        }

        is TransferState.Imported -> {
            StatusPanel(stringResource(R.string.transfer_imported), countsText(state.counts), modifier)
        }

        TransferState.ExportFailed -> {
            StatusPanel(
                title = stringResource(R.string.transfer_export_failed),
                text = stringResource(R.string.transfer_export_failed_text),
                titleColor = RevlogTheme.colors.overdue,
                modifier = modifier,
            )
        }

        TransferState.RecordingBlocksImport -> {
            StatusPanel(
                title = stringResource(R.string.transfer_import_failed),
                text = "${stringResource(R.string.import_error_recording)} $unchanged",
                titleColor = RevlogTheme.colors.overdue,
                modifier = modifier,
            )
        }

        is TransferState.ImportRejected -> {
            StatusPanel(
                title = stringResource(R.string.transfer_import_failed),
                text = "${importErrorText(state.error)} $unchanged",
                titleColor = RevlogTheme.colors.overdue,
                modifier = modifier,
            )
        }

        TransferState.ImportFailed -> {
            StatusPanel(
                title = stringResource(R.string.transfer_import_failed),
                text = "${stringResource(R.string.import_error_write)} $unchanged",
                titleColor = RevlogTheme.colors.overdue,
                modifier = modifier,
            )
        }
    }
}

/** A progress or result message; the title is the status label, so it never relies on colour alone. */
@Composable
private fun StatusPanel(
    title: String,
    text: String?,
    modifier: Modifier = Modifier,
    titleColor: Color = RevlogTheme.colors.muted,
) {
    Panel(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = title.uppercase(), style = RevlogTheme.typography.section, color = titleColor)
            if (text != null) {
                Text(text = text, style = RevlogTheme.typography.bodyLong, color = RevlogTheme.colors.text)
            }
        }
    }
}

/** What the picked export holds, and the explicit choice to replace everything with it. */
@Composable
private fun ConfirmImport(
    preview: ImportPreview,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val counts = preview.data.counts()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(stringResource(R.string.import_confirm_title))
        FactPanel {
            FactRow(
                label = stringResource(R.string.import_exported_on),
                value = formatDate(preview.exportedAt.atZone(ZoneId.systemDefault()).toLocalDate()),
            )
            FactRow(stringResource(R.string.import_app_version), preview.appVersion.ifBlank { null })
            FactRow(stringResource(R.string.import_vehicles), counts.vehicles.toString(), numeric = true)
            FactRow(stringResource(R.string.import_readings), counts.odometerReadings.toString(), numeric = true)
            FactRow(stringResource(R.string.import_tasks), counts.serviceTasks.toString(), numeric = true)
            FactRow(stringResource(R.string.import_entries), counts.serviceEntries.toString(), numeric = true)
            FactRow(stringResource(R.string.import_fuel_entries), counts.fuelEntries.toString(), numeric = true)
            FactRow(stringResource(R.string.import_expenses), counts.expenses.toString(), numeric = true)
            FactRow(stringResource(R.string.import_rides), counts.rides.toString(), numeric = true)
            FactRow(stringResource(R.string.import_attachments), counts.attachments.toString(), numeric = true)
            Text(
                text = stringResource(R.string.import_confirm_text),
                style = RevlogTheme.typography.bodyLong,
                color = RevlogTheme.colors.text,
                modifier = Modifier.padding(vertical = 14.dp),
            )
        }
        PrimaryButton(text = stringResource(R.string.import_confirm), icon = RevlogIcons.Import, onClick = onConfirm)
        PanelButton(
            text = stringResource(R.string.cancel),
            icon = null,
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun countsText(counts: TransferCounts): String =
    listOf(
        pluralStringResource(R.plurals.transfer_count_vehicles, counts.vehicles, counts.vehicles),
        pluralStringResource(R.plurals.transfer_count_readings, counts.odometerReadings, counts.odometerReadings),
        pluralStringResource(R.plurals.transfer_count_tasks, counts.serviceTasks, counts.serviceTasks),
        pluralStringResource(R.plurals.transfer_count_entries, counts.serviceEntries, counts.serviceEntries),
        pluralStringResource(R.plurals.transfer_count_fuel_entries, counts.fuelEntries, counts.fuelEntries),
        pluralStringResource(R.plurals.transfer_count_expenses, counts.expenses, counts.expenses),
        pluralStringResource(R.plurals.transfer_count_rides, counts.rides, counts.rides),
        pluralStringResource(R.plurals.transfer_count_attachments, counts.attachments, counts.attachments),
    ).joinToString(", ")

@Composable
private fun importErrorText(error: ImportError?): String =
    when (error) {
        null -> {
            stringResource(R.string.import_error_read)
        }

        ImportError.NotAnExport -> {
            stringResource(R.string.import_error_not_export)
        }

        ImportError.TooLarge -> {
            stringResource(R.string.import_error_too_large, "${MAX_DATA_BYTES / (1024 * 1024)} MB")
        }

        is ImportError.BadValue -> {
            stringResource(R.string.import_error_bad_value, sectionName(error.section), error.id)
        }

        is ImportError.Malformed -> {
            stringResource(R.string.import_error_malformed, error.detail)
        }

        is ImportError.NewerVersion -> {
            stringResource(R.string.import_error_newer, error.version)
        }

        ImportError.UnknownVersion -> {
            stringResource(R.string.import_error_unknown_version)
        }

        is ImportError.BadId -> {
            stringResource(R.string.import_error_bad_id, sectionName(error.section), error.id)
        }

        is ImportError.MissingReference -> {
            stringResource(
                R.string.import_error_missing,
                sectionName(error.section),
                error.id,
                sectionName(error.target),
                error.targetId,
            )
        }

        is ImportError.Inconsistent -> {
            stringResource(R.string.import_error_inconsistent, sectionName(error.section), error.id)
        }

        is ImportError.MissingFile -> {
            stringResource(R.string.import_error_missing_file, sectionName(error.section), error.id, error.file)
        }

        is ImportError.BadFile -> {
            stringResource(R.string.import_error_bad_file, error.file, "${MAX_FILE_BYTES / (1024 * 1024)} MB")
        }

        ImportError.FilesBeforeData -> {
            stringResource(R.string.import_error_files_before_data)
        }

        ImportError.TooManyFiles -> {
            stringResource(R.string.import_error_too_many_files, MAX_STAGED_FILES)
        }

        ImportError.FilesTooLarge -> {
            stringResource(R.string.import_error_files_too_large, "${MAX_STAGED_BYTES / (1024 * 1024 * 1024)} GB")
        }
    }

@Composable
private fun sectionName(section: Section): String =
    stringResource(
        when (section) {
            Section.Vehicle -> R.string.section_vehicle
            Section.OdometerReading -> R.string.section_odometer_reading
            Section.ServiceTask -> R.string.section_service_task
            Section.ServiceEntry -> R.string.section_service_entry
            Section.FuelEntry -> R.string.section_fuel_entry
            Section.Expense -> R.string.section_expense
            Section.Attachment -> R.string.section_attachment
            Section.Ride -> R.string.section_ride
            Section.ParkedSpot -> R.string.section_parked_spot
            Section.RideTrigger -> R.string.section_ride_trigger
        },
    )
