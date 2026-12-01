package de.revlog.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.LocalDate

/**
 * A logged service. Its date and odometer value live in its [OdometerReading] (source service, [readingId]),
 * so the entry and the reading can never disagree; saving, editing and deleting the entry does the same to the
 * reading.
 */
@Entity(
    tableName = "service_entry",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = OdometerReading::class,
            parentColumns = ["id"],
            childColumns = ["readingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId"), Index("readingId", unique = true)],
)
data class ServiceEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val readingId: Long,
    val costCents: Long? = null,
    /** Done yourself; otherwise by a workshop, optionally named in [workshop]. */
    val diy: Boolean,
    val workshop: String? = null,
    val notes: String? = null,
)

/** The tasks a service entry performed (n:m). Deleting a task drops the link and keeps the entry. */
@Entity(
    tableName = "service_entry_task",
    primaryKeys = ["entryId", "taskId"],
    foreignKeys = [
        ForeignKey(
            entity = ServiceEntry::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ServiceTask::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class ServiceEntryTask(
    val entryId: Long,
    val taskId: Long,
)

/** A service entry with its reading and the tasks it performed. */
data class ServiceEntryDetails(
    @Embedded val entry: ServiceEntry,
    @Relation(parentColumn = "readingId", entityColumn = "id")
    val reading: OdometerReading,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(ServiceEntryTask::class, parentColumn = "entryId", entityColumn = "taskId"),
    )
    val tasks: List<ServiceTask>,
) {
    val date: LocalDate get() = reading.date
    val km: Int get() = reading.km
}
