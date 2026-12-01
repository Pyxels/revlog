package de.revlog.app.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import de.revlog.app.MainActivity
import de.revlog.app.R
import de.revlog.app.data.ServiceTask
import de.revlog.app.data.Vehicle
import de.revlog.app.reminder.TaskState
import de.revlog.app.reminder.TaskStatus
import de.revlog.app.reminder.remaining
import de.revlog.app.ui.service.remainingText

/** The id of the "Service reminders" notification channel. */
const val REMINDER_CHANNEL_ID = "service_reminders"

/** Intent extra of a reminder notification: the vehicle whose Service tab to open. */
const val EXTRA_SERVICE_VEHICLE_ID = "de.revlog.app.extra.SERVICE_VEHICLE_ID"

/** A task that just became due soon or overdue, with what its notification shows. */
class TaskReminderNotice(
    val task: ServiceTask,
    val vehicle: Vehicle,
    val status: TaskStatus,
)

/**
 * Posts and cancels reminder notifications: one per task, replaced when the same task changes state, so a task
 * never shows twice. Tapping one opens the vehicle's Service tab.
 */
class ReminderNotifier(
    private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Creates the channel; safe to call on every start (an existing channel keeps the user's settings). */
    fun createChannel() {
        val channel =
            NotificationChannel(
                REMINDER_CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.notification_channel_description) }
        manager.createNotificationChannel(channel)
    }

    /** Whether the app may post at all: the runtime permission is granted and notifications are not blocked. */
    fun canPost(): Boolean =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            manager.areNotificationsEnabled()

    fun post(notices: List<TaskReminderNotice>) {
        if (!canPost()) return
        notices.forEach { manager.notify(tag(it.task.id), 0, build(it)) }
    }

    fun cancel(taskIds: Collection<Long>) {
        taskIds.forEach { manager.cancel(tag(it), 0) }
    }

    /** Task ids of the reminder notifications currently shown. */
    fun posted(): Set<Long> =
        manager.activeNotifications
            .mapNotNull { notification ->
                notification.tag
                    ?.takeIf { it.startsWith(TAG_PREFIX) }
                    ?.removePrefix(TAG_PREFIX)
                    ?.toLongOrNull()
            }.toSet()

    /** Cancels every reminder notification, e.g. before an import replaces the tasks they refer to. */
    fun cancelAll() = cancel(posted())

    private fun build(notice: TaskReminderNotice): Notification {
        val resources = context.resources
        val title =
            context.getString(
                if (notice.status.state == TaskState.Overdue) {
                    R.string.notification_overdue
                } else {
                    R.string.notification_due_soon
                },
                notice.task.name,
            )
        val text =
            remaining(notice.status)
                ?.let { context.getString(R.string.joined_pair, notice.vehicle.name, resources.remainingText(it)) }
                ?: notice.vehicle.name
        val intent =
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN_SERVICE)
                .putExtra(EXTRA_SERVICE_VEHICLE_ID, notice.vehicle.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending =
            PendingIntent.getActivity(
                context,
                notice.vehicle.id.toInt(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        return Notification
            .Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.accent))
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()
    }

    private fun tag(taskId: Long) = "$TAG_PREFIX$taskId"

    private companion object {
        const val ACTION_OPEN_SERVICE = "de.revlog.app.action.OPEN_SERVICE"
        const val TAG_PREFIX = "task-"
    }
}
