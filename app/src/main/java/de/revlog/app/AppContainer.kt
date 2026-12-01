package de.revlog.app

import android.content.Context
import de.revlog.app.attachment.AttachmentStore
import de.revlog.app.data.AppPreferences
import de.revlog.app.data.AttachmentRepository
import de.revlog.app.data.ExpenseRepository
import de.revlog.app.data.FuelRepository
import de.revlog.app.data.OdometerRepository
import de.revlog.app.data.RevlogDatabase
import de.revlog.app.data.RideRepository
import de.revlog.app.data.ServiceRepository
import de.revlog.app.data.TransferRepository
import de.revlog.app.data.VehicleRepository
import de.revlog.app.notification.ReminderChecker
import de.revlog.app.notification.ReminderNotifier
import de.revlog.app.recording.RideRecorder
import de.revlog.app.whatsnew.WhatsNewRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** App-wide dependencies, wired by hand (no DI framework). Created once in [RevlogApplication]. */
class AppContainer(
    appContext: Context,
) {
    private val database = RevlogDatabase.create(appContext)

    val odometer = OdometerRepository(database.odometerReadingDao())
    val attachments = AttachmentRepository(database, database.attachmentDao(), AttachmentStore(appContext))
    val vehicles = VehicleRepository(database.vehicleDao(), appContext::getString, attachments.files::delete)
    val service = ServiceRepository(database.serviceDao(), attachments)
    val fuel = FuelRepository(database.fuelDao(), attachments)
    val expenses = ExpenseRepository(database.expenseDao(), attachments)
    val rides = RideRepository(database.rideDao(), appContext.contentResolver)

    /** The ride being recorded; its log lives in `files/recording/`. */
    val rideRecorder = RideRecorder(File(appContext.filesDir, "recording"))
    val preferences = AppPreferences(appContext)

    /** The app's version name, from version.txt. */
    val appVersion: String =
        appContext.packageManager
            .getPackageInfo(appContext.packageName, 0)
            .versionName
            .orEmpty()
    val whatsNew = WhatsNewRepository(appContext, preferences, appVersion)
    val transfer =
        TransferRepository(
            database.transferDao(),
            attachments,
            preferences,
            appContext.contentResolver,
            appVersion = appVersion,
        )
    val notifier = ReminderNotifier(appContext)
    val reminders = ReminderChecker(database.reminderDao(), notifier, preferences)

    /** Work that outlives every screen, such as the reminder check after a save. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Deletes what a crash or a closed form left in the attachment directory: files written before
     * [startedAtMillis] that no record points to, unfinished camera captures and an abandoned import.
     */
    fun sweepAttachments(startedAtMillis: Long) {
        appScope.launch { runCatching { attachments.sweep(startedAtMillis) } }
    }

    /** Stores the version a fresh install starts from, so its notes do not show as new. */
    fun startWhatsNew() {
        appScope.launch { runCatching { whatsNew.start() } }
    }

    /** Brings back a ride recording an earlier process left, paused. */
    fun restoreRecording() {
        appScope.launch(Dispatchers.IO) { rideRecorder.restore() }
    }

    /** Drops the staged files of an export that was read but not imported; outlives the settings screen. */
    fun discardStagedImport() {
        appScope.launch { runCatching { transfer.discardStaged() } }
    }

    /** Checks reminders now and after every change to the data a task status depends on. */
    fun watchReminders() {
        val tables =
            arrayOf("vehicle", "odometer_reading", "service_task", "service_entry", "service_entry_task", "fuel_entry")
        reminders.watch(appScope, database.invalidationTracker.createFlow(*tables))
    }
}
