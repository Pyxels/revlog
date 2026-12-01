package de.revlog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

/** Everything the reminder check reads about the vehicles of the garage (archived ones left out). */
class GarageSnapshot(
    val vehicles: List<Vehicle>,
    val tasks: List<ServiceTask>,
    val entries: List<ServiceEntryDetails>,
    val readings: List<OdometerReading>,
    val reminders: List<TaskReminder>,
)

@Dao
abstract class ReminderDao {
    @Query("SELECT * FROM vehicle WHERE archivedAt IS NULL ORDER BY id")
    protected abstract suspend fun activeVehicles(): List<Vehicle>

    @Query(
        "SELECT service_task.* FROM service_task JOIN vehicle ON vehicle.id = service_task.vehicleId " +
            "WHERE vehicle.archivedAt IS NULL ORDER BY service_task.id",
    )
    protected abstract suspend fun activeTasks(): List<ServiceTask>

    @Transaction
    @Query(
        "SELECT service_entry.* FROM service_entry JOIN vehicle ON vehicle.id = service_entry.vehicleId " +
            "WHERE vehicle.archivedAt IS NULL",
    )
    protected abstract suspend fun activeEntries(): List<ServiceEntryDetails>

    @Query(
        "SELECT odometer_reading.* FROM odometer_reading JOIN vehicle ON vehicle.id = odometer_reading.vehicleId " +
            "WHERE vehicle.archivedAt IS NULL",
    )
    protected abstract suspend fun activeReadings(): List<OdometerReading>

    @Query("SELECT * FROM task_reminder")
    protected abstract suspend fun reminders(): List<TaskReminder>

    @Query("DELETE FROM task_reminder")
    protected abstract suspend fun deleteReminders()

    @Insert
    protected abstract suspend fun insertReminders(reminders: List<TaskReminder>)

    /**
     * Reads the garage, lets [update] work out the reminder states to keep, and stores exactly those, all in one
     * transaction, so an edit cannot slip in between reading and writing.
     */
    @Transaction
    open suspend fun update(update: (GarageSnapshot) -> List<TaskReminder>) {
        val snapshot =
            GarageSnapshot(activeVehicles(), activeTasks(), activeEntries(), activeReadings(), reminders())
        val keep = update(snapshot)
        deleteReminders()
        insertReminders(keep)
    }
}
