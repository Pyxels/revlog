package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

/** Reads and replaces all data at once, for export and import. */
@Dao
abstract class TransferDao {
    @Query("SELECT * FROM vehicle ORDER BY id")
    protected abstract suspend fun vehicles(): List<Vehicle>

    @Query("SELECT * FROM odometer_reading ORDER BY id")
    protected abstract suspend fun odometerReadings(): List<OdometerReading>

    @Query("SELECT * FROM service_task ORDER BY id")
    protected abstract suspend fun serviceTasks(): List<ServiceTask>

    @Query("SELECT * FROM service_entry ORDER BY id")
    protected abstract suspend fun serviceEntries(): List<ServiceEntry>

    @Query("SELECT * FROM service_entry_task ORDER BY entryId, taskId")
    protected abstract suspend fun serviceEntryTasks(): List<ServiceEntryTask>

    @Query("SELECT * FROM fuel_entry ORDER BY id")
    protected abstract suspend fun fuelEntries(): List<FuelEntry>

    @Query("SELECT * FROM expense ORDER BY id")
    protected abstract suspend fun expenses(): List<Expense>

    @Query("SELECT * FROM attachment ORDER BY id")
    protected abstract suspend fun attachments(): List<Attachment>

    @Query("SELECT * FROM ride ORDER BY id")
    protected abstract suspend fun rides(): List<Ride>

    @Query("SELECT * FROM parked_spot ORDER BY vehicleId")
    protected abstract suspend fun parkedSpots(): List<ParkedSpot>

    @Query("SELECT * FROM ride_trigger ORDER BY id")
    protected abstract suspend fun rideTriggers(): List<RideTrigger>

    /** The stored track of one ride, blocking: the export writes it straight into the zip. */
    @Query("SELECT * FROM track_point WHERE rideId = :rideId ORDER BY id")
    abstract fun trackPointsBlocking(rideId: Long): List<TrackPoint>

    @Query("DELETE FROM task_reminder")
    protected abstract suspend fun deleteTaskReminders()

    @Query("DELETE FROM parked_spot")
    protected abstract suspend fun deleteParkedSpots()

    @Query("DELETE FROM ride_trigger")
    protected abstract suspend fun deleteRideTriggers()

    @Query("DELETE FROM track_point")
    protected abstract suspend fun deleteTrackPoints()

    @Query("DELETE FROM ride")
    protected abstract suspend fun deleteRides()

    @Query("DELETE FROM attachment")
    protected abstract suspend fun deleteAttachments()

    @Query("DELETE FROM expense")
    protected abstract suspend fun deleteExpenses()

    @Query("DELETE FROM fuel_entry")
    protected abstract suspend fun deleteFuelEntries()

    @Query("DELETE FROM service_entry_task")
    protected abstract suspend fun deleteServiceEntryTasks()

    @Query("DELETE FROM service_entry")
    protected abstract suspend fun deleteServiceEntries()

    @Query("DELETE FROM service_task")
    protected abstract suspend fun deleteServiceTasks()

    @Query("DELETE FROM odometer_reading")
    protected abstract suspend fun deleteOdometerReadings()

    @Query("DELETE FROM vehicle")
    protected abstract suspend fun deleteVehicles()

    @Insert
    protected abstract suspend fun insertVehicles(vehicles: List<Vehicle>)

    @Insert
    protected abstract suspend fun insertOdometerReadings(readings: List<OdometerReading>)

    @Insert
    protected abstract suspend fun insertServiceTasks(tasks: List<ServiceTask>)

    @Insert
    protected abstract suspend fun insertServiceEntries(entries: List<ServiceEntry>)

    @Insert
    protected abstract suspend fun insertServiceEntryTasks(links: List<ServiceEntryTask>)

    @Insert
    protected abstract suspend fun insertFuelEntries(entries: List<FuelEntry>)

    @Insert
    protected abstract suspend fun insertExpenses(expenses: List<Expense>)

    @Insert
    protected abstract suspend fun insertAttachments(attachments: List<Attachment>)

    @Insert
    protected abstract suspend fun insertRides(rides: List<Ride>)

    @Insert
    protected abstract suspend fun insertParkedSpots(spots: List<ParkedSpot>)

    @Insert
    protected abstract suspend fun insertRideTriggers(triggers: List<RideTrigger>)

    @Insert
    abstract suspend fun insertTrackPoints(points: List<TrackPoint>)

    /** A consistent snapshot of every table. */
    @Transaction
    open suspend fun readAll(): AllData =
        AllData(
            vehicles = vehicles(),
            odometerReadings = odometerReadings(),
            serviceTasks = serviceTasks(),
            serviceEntries = serviceEntries(),
            serviceEntryTasks = serviceEntryTasks(),
            fuelEntries = fuelEntries(),
            expenses = expenses(),
            attachments = attachments(),
            rides = rides(),
            parkedSpots = parkedSpots(),
            rideTriggers = rideTriggers(),
        )

    /**
     * Deletes everything and inserts [data] with its ids, parents before children, then runs [insertTracks] (which
     * adds the rides' track points); all or nothing. Reminder states are not part of an export: they go too, so the
     * next reminder check seeds the imported tasks silently.
     */
    @Transaction
    open suspend fun replaceAll(
        data: AllData,
        insertTracks: suspend () -> Unit,
    ) {
        deleteTaskReminders()
        deleteRideTriggers()
        deleteParkedSpots()
        deleteTrackPoints()
        deleteRides()
        deleteAttachments()
        deleteExpenses()
        deleteFuelEntries()
        deleteServiceEntryTasks()
        deleteServiceEntries()
        deleteServiceTasks()
        deleteOdometerReadings()
        deleteVehicles()
        insertVehicles(data.vehicles)
        insertOdometerReadings(data.odometerReadings)
        insertServiceTasks(data.serviceTasks)
        insertServiceEntries(data.serviceEntries)
        insertServiceEntryTasks(data.serviceEntryTasks)
        insertFuelEntries(data.fuelEntries)
        insertExpenses(data.expenses)
        insertAttachments(data.attachments)
        insertRides(data.rides)
        insertParkedSpots(data.parkedSpots)
        insertRideTriggers(data.rideTriggers)
        insertTracks()
    }
}
