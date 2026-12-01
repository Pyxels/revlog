package de.revlog.app

import android.content.Context
import de.revlog.app.data.AppPreferences
import de.revlog.app.data.OdometerRepository
import de.revlog.app.data.RevlogDatabase
import de.revlog.app.data.ServiceRepository
import de.revlog.app.data.TransferRepository
import de.revlog.app.data.VehicleRepository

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
}
