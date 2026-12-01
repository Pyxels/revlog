package de.revlog.app

import android.content.Context
import de.revlog.app.data.AppPreferences
import de.revlog.app.data.OdometerRepository
import de.revlog.app.data.RevlogDatabase
import de.revlog.app.data.ServiceRepository
import de.revlog.app.data.TransferRepository
import de.revlog.app.data.VehicleRepository
import de.revlog.app.notification.ReminderChecker
import de.revlog.app.notification.ReminderNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** App-wide dependencies, wired by hand (no DI framework). Created once in [RevlogApplication]. */
class AppContainer(
    appContext: Context,
) {
    private val database = RevlogDatabase.create(appContext)

    val vehicles = VehicleRepository(database.vehicleDao(), appContext::getString)
    val odometer = OdometerRepository(database.odometerReadingDao())
    val service = ServiceRepository(database.serviceDao())
    val preferences = AppPreferences(appContext)
    val transfer =
        TransferRepository(
            database.transferDao(),
            preferences,
            appContext.contentResolver,
            appVersion =
                appContext.packageManager
                    .getPackageInfo(appContext.packageName, 0)
                    .versionName
                    .orEmpty(),
        )
    val notifier = ReminderNotifier(appContext)
    val reminders = ReminderChecker(database.reminderDao(), notifier, preferences)

    /** Work that outlives every screen, such as the reminder check after a save. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Checks reminders now and after every change to the data a task status depends on. */
    fun watchReminders() {
        val tables = arrayOf("vehicle", "odometer_reading", "service_task", "service_entry", "service_entry_task")
        reminders.watch(appScope, database.invalidationTracker.createFlow(*tables))
    }
}
