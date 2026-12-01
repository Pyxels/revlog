package de.revlog.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import de.revlog.app.reminder.TaskState

/**
 * The reminder state last notified for a task ([TaskState.Ok] = nothing notified), stored by the reminder check.
 * A task without a row is seeded silently by the next check: its current state is stored and nothing is posted.
 * Not exported; an import, a restored vehicle and an edited interval start from no row.
 */
@Entity(
    tableName = "task_reminder",
    foreignKeys = [
        ForeignKey(
            entity = ServiceTask::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class TaskReminder(
    @PrimaryKey val taskId: Long,
    val notified: TaskState,
)
