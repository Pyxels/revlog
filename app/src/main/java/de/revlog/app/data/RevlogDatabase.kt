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
    ],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2, spec = StarterTasksMigration::class)],
)
@TypeConverters(Converters::class)
abstract class RevlogDatabase : RoomDatabase() {
    abstract fun vehicleDao(): VehicleDao

    abstract fun odometerReadingDao(): OdometerReadingDao

    abstract fun serviceDao(): ServiceDao

    abstract fun transferDao(): TransferDao

    companion object {
        fun create(context: Context): RevlogDatabase =
            Room
                .databaseBuilder(context, RevlogDatabase::class.java, "revlog.db")
                .addAutoMigrationSpec(StarterTasksMigration(context::getString))
                .build()
    }
}
