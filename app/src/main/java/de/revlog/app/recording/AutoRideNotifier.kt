package de.revlog.app.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import de.revlog.app.MainActivity
import de.revlog.app.R
import de.revlog.app.format.formatRideKm

/** The id of the "Automatic rides" notification channel: what happened to a ride a paired device started. */
const val AUTO_RIDE_CHANNEL_ID = "automatic_rides"

/** Action of the "Ride saved" tap: open the ride ([EXTRA_RIDE_ID]). */
const val ACTION_OPEN_SAVED_RIDE = "de.revlog.app.action.OPEN_SAVED_RIDE"

/** Action of "Add odometer": edit the ride ([EXTRA_RIDE_ID]). */
const val ACTION_EDIT_SAVED_RIDE = "de.revlog.app.action.EDIT_SAVED_RIDE"

/** Action of the checklist notification: open Settings, Automatic rides. */
const val ACTION_OPEN_AUTO_RIDES = "de.revlog.app.action.OPEN_AUTO_RIDES"

const val EXTRA_RIDE_ID = "de.revlog.app.extra.RIDE_ID"

private const val TAG = "auto_ride"
private const val ID_RESULT = 1
private const val ID_NOT_STARTED = 2

/**
 * Notifications about automatic rides: the result of one (saved, or discarded as too short), one that could not
 * start (something on the checklist missing, or another recording in the way). One of each kind shows at a time.
 */
class AutoRideNotifier(
    private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Creates the channel; safe to call on every start (an existing channel keeps the user's settings). */
    fun createChannel() {
        val channel =
            NotificationChannel(
                AUTO_RIDE_CHANNEL_ID,
                context.getString(R.string.auto_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.auto_channel_description) }
        manager.createNotificationChannel(channel)
    }

    /** "Ride saved": the tap opens it, "Add odometer" its edit. */
    fun saved(
        rideId: Long,
        distanceMetres: Double,
        vehicleName: String?,
    ) {
        val km = context.getString(R.string.km_value, formatRideKm(distanceMetres))
        val text = vehicleName?.let { context.getString(R.string.joined_pair, km, it) } ?: km
        val notification =
            builder(context.getString(R.string.auto_saved), text, activity(ACTION_OPEN_SAVED_RIDE, rideId, code = 1))
                .addAction(
                    Notification.Action
                        .Builder(
                            null,
                            context.getString(R.string.auto_add_odometer),
                            activity(ACTION_EDIT_SAVED_RIDE, rideId, code = 2),
                        ).build(),
                ).build()
        manager.notify(TAG, ID_RESULT, notification)
    }

    /** The ride was shorter than [MIN_AUTOMATIC_RIDE_METRES] and is gone. */
    fun discarded() {
        val text = context.getString(R.string.auto_discarded_text)
        manager.notify(TAG, ID_RESULT, builder(context.getString(R.string.auto_discarded), text, null).build())
    }

    /** A connect started nothing because something on the checklist is missing. */
    fun checklistMissing() {
        val intent = activity(ACTION_OPEN_AUTO_RIDES, null, code = 3)
        val title = context.getString(R.string.auto_not_started)
        manager.notify(
            TAG,
            ID_NOT_STARTED,
            builder(title, context.getString(R.string.auto_checklist_text), intent).build(),
        )
    }

    /** A connect started nothing because another recording runs or waits to be saved; the tap leads to it. */
    fun busy(waiting: Boolean) {
        val intent = activity(ACTION_OPEN_RIDE, null, code = 4)
        val text = context.getString(if (waiting) R.string.auto_busy_waiting else R.string.auto_busy_recording)
        manager.notify(TAG, ID_NOT_STARTED, builder(context.getString(R.string.auto_not_started), text, intent).build())
    }

    /** An automatic ride could not be saved by itself (its vehicle gone, a storage error): the tap finishes it. */
    fun waitsToSave() {
        val intent = activity(ACTION_OPEN_RIDE, null, code = 5)
        val title = context.getString(R.string.auto_waits)
        manager.notify(TAG, ID_RESULT, builder(title, context.getString(R.string.auto_waits_text), intent).build())
    }

    /** Clears a "not started" notice once a ride did start. */
    fun cancelNotStarted() = manager.cancel(TAG, ID_NOT_STARTED)

    /** Clears the result once it was acted on. */
    fun cancelResult() = manager.cancel(TAG, ID_RESULT)

    private fun builder(
        title: String,
        text: String,
        intent: PendingIntent?,
    ): Notification.Builder =
        Notification
            .Builder(context, AUTO_RIDE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ride)
            .setColor(context.getColor(R.color.accent))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .apply { if (intent != null) setContentIntent(intent) }

    private fun activity(
        action: String,
        rideId: Long?,
        code: Int,
    ): PendingIntent {
        val intent =
            Intent(context, MainActivity::class.java)
                .setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (rideId != null) intent.putExtra(EXTRA_RIDE_ID, rideId)
        return PendingIntent.getActivity(
            context,
            code,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
