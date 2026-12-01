package de.revlog.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [Vehicle::class, OdometerReading::class], version = 1)
@TypeConverters(Converters::class)
abstract class RevlogDatabase : RoomDatabase() {
    abstract fun vehicleDao(): VehicleDao

    abstract fun odometerReadingDao(): OdometerReadingDao

    companion object {
        fun create(context: Context): RevlogDatabase =
            Room.databaseBuilder(context, RevlogDatabase::class.java, "revlog.db").build()
    }
}
