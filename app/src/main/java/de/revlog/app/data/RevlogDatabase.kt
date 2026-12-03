package de.revlog.app.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        Vehicle::class,
        OdometerReading::class,
        ServiceTask::class,
        ServiceEntry::class,
        ServiceEntryTask::class,
        TaskReminder::class,
        FuelEntry::class,
        Expense::class,
        Attachment::class,
        Ride::class,
        TrackPoint::class,
        ParkedSpot::class,
        RideTrigger::class,
    ],
    version = 10,
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = StarterTasksMigration::class),
        // Adds task_reminder; empty, so the first check seeds every task silently
        AutoMigration(from = 2, to = 3),
        // Adds fuel_entry
        AutoMigration(from = 3, to = 4),
        // Adds expense and vehicle.purchasePriceCents
        AutoMigration(from = 4, to = 5),
        // Adds attachment and vehicle.photoFile
        AutoMigration(from = 5, to = 6),
        // Adds ride and track_point
        AutoMigration(from = 6, to = 7),
        // Adds parked_spot
        AutoMigration(from = 8, to = 9),
        // Adds ride.automatic, the parked spot's ride and previous spot, and ride_trigger
        AutoMigration(from = 9, to = 10),
    ],
)
@TypeConverters(Converters::class)
abstract class RevlogDatabase : RoomDatabase() {
    abstract fun vehicleDao(): VehicleDao

    abstract fun odometerReadingDao(): OdometerReadingDao

    abstract fun serviceDao(): ServiceDao

    abstract fun transferDao(): TransferDao

    abstract fun reminderDao(): ReminderDao

    abstract fun fuelDao(): FuelDao

    abstract fun expenseDao(): ExpenseDao

    abstract fun attachmentDao(): AttachmentDao

    abstract fun rideDao(): RideDao

    abstract fun parkedSpotDao(): ParkedSpotDao

    abstract fun rideTriggerDao(): RideTriggerDao

    companion object {
        fun create(context: Context): RevlogDatabase =
            Room
                .databaseBuilder(context, RevlogDatabase::class.java, "revlog.db")
                .addAutoMigrationSpec(StarterTasksMigration(context::getString))
                .addMigrations(TrackingStartMigration())
                .build()
    }
}
