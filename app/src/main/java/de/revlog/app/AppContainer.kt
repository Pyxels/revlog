package de.revlog.app

import android.content.ContentResolver
import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import de.revlog.app.attachment.AttachmentStore
import de.revlog.app.data.AppPreferences
import de.revlog.app.data.AttachmentRepository
import de.revlog.app.data.ExpenseRepository
import de.revlog.app.data.FuelRepository
import de.revlog.app.data.NewRoads
import de.revlog.app.data.OdometerRepository
import de.revlog.app.data.ParkingRepository
import de.revlog.app.data.RevlogDatabase
import de.revlog.app.data.RideRepository
import de.revlog.app.data.ServiceRepository
import de.revlog.app.data.TransferRepository
import de.revlog.app.data.VehicleRepository
import de.revlog.app.feedback.FeedbackStore
import de.revlog.app.feedback.FeedbackTrail
import de.revlog.app.feedback.ReportContext
import de.revlog.app.feedback.Stroke
import de.revlog.app.feedback.markPng
import de.revlog.app.notification.ReminderChecker
import de.revlog.app.notification.ReminderNotifier
import de.revlog.app.parking.LocationFixer
import de.revlog.app.recording.AutoRideNotifier
import de.revlog.app.recording.AutoRides
import de.revlog.app.recording.RideRecorder
import de.revlog.app.ui.theme.InstrumentColors
import de.revlog.app.whatsnew.WhatsNewRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File

/** App-wide dependencies, wired by hand (no DI framework). Created once in [RevlogApplication]. */
class AppContainer(
    private val appContext: Context,
) {
    private val database = RevlogDatabase.create(appContext)

    val odometer = OdometerRepository(database.odometerReadingDao())
    val attachments = AttachmentRepository(database, database.attachmentDao(), AttachmentStore(appContext))
    val vehicles = VehicleRepository(database.vehicleDao(), appContext::getString, attachments.files::delete)
    val service = ServiceRepository(database.serviceDao(), attachments)
    val fuel = FuelRepository(database.fuelDao(), attachments)
    val expenses = ExpenseRepository(database.expenseDao(), attachments)
    val rides = RideRepository(database.rideDao(), appContext.contentResolver)
    val parking = ParkingRepository(database.parkedSpotDao())

    /** New road per recorded ride, derived from the tracks while a screen shows it. */
    val newRoads by lazy { NewRoads(rides, appScope) }

    /** One location fix at a time, for "I parked here". */
    val locationFixer = LocationFixer(appContext)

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

    /** Feedback mode: the last screens and actions, and the reports in `files/feedback/`, apart from the data. */
    val feedbackTrail = FeedbackTrail()
    val feedbackReports =
        FeedbackStore(File(appContext.filesDir, "feedback")) { png, strokes ->
            markPng(png, strokes, InstrumentColors.markup.toArgb())
        }

    val contentResolver: ContentResolver = appContext.contentResolver

    /** Saves a report's changed words; outlives the report's page, which saves them as it closes. */
    fun saveReportWords(
        id: String,
        words: String,
    ) {
        appScope.launch { feedbackReports.updateWords(id, words) }
    }

    /** Replaces a report's marks; outlives the report's page, which may close right after Done. True when stored. */
    fun saveReportMarks(
        id: String,
        strokes: List<Stroke>,
    ): Deferred<Boolean> = appScope.async { feedbackReports.updateMarks(id, strokes) }

    /** Where the app is now, for a feedback report: screen, trail, versions, device and screen size. */
    fun reportContext(): ReportContext {
        val metrics = appContext.resources.displayMetrics
        val fontScale = appContext.resources.configuration.fontScale
        return ReportContext(
            screen = feedbackTrail.screen(),
            trail = feedbackTrail.snapshot(),
            appVersion = appVersion,
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            screenSize =
                "${metrics.widthPixels} x ${metrics.heightPixels} px, density ${metrics.density}, " +
                    "font scale $fontScale",
        )
    }

    /** Rides a paired Bluetooth device starts and saves. */
    val rideTriggers = database.rideTriggerDao()
    val autoRideNotifier = AutoRideNotifier(appContext)
    val autoRides by lazy {
        AutoRides(appContext, rideRecorder, rides, vehicles, rideTriggers, preferences, autoRideNotifier, appScope)
    }

    /** Runs a Bluetooth event of [AutoRides] outside of any screen, then [done]. */
    fun handleAutoRide(
        event: suspend AutoRides.() -> Unit,
        done: () -> Unit,
    ) {
        appScope.launch {
            try {
                autoRides.event()
            } finally {
                done()
            }
        }
    }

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

    /** Feeds the feedback trail while feedback mode is on: every data change, by table. */
    fun watchFeedback() {
        appScope.launch { preferences.feedbackMode.distinctUntilChanged().collect(feedbackTrail::on) }
        appScope.launch {
            database.invalidationTracker
                .createFlow(*DATA_TABLES, emitInitialState = false)
                .collect { tables -> feedbackTrail.record("data changed: ${tables.sorted().joinToString()}") }
        }
    }

    /** Checks reminders now and after every change to the data a task status depends on. */
    fun watchReminders() {
        val tables =
            arrayOf("vehicle", "odometer_reading", "service_task", "service_entry", "service_entry_task", "fuel_entry")
        reminders.watch(appScope, database.invalidationTracker.createFlow(*tables))
    }
}

/** The tables of the user's data, whose changes the feedback trail names. */
private val DATA_TABLES =
    arrayOf(
        "vehicle",
        "odometer_reading",
        "service_task",
        "service_entry",
        "service_entry_task",
        "fuel_entry",
        "expense",
        "attachment",
        "ride",
        "track_point",
        "parked_spot",
        "ride_trigger",
    )
