package de.revlog.app.recording

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.HandlerThread
import android.os.IBinder
import de.revlog.app.MainActivity
import de.revlog.app.R
import de.revlog.app.RevlogApplication
import de.revlog.app.format.formatRideKm
import de.revlog.app.format.formatTimeOfDay
import de.revlog.app.ride.GpsPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant

/** The id of the "Ride recording" notification channel. */
const val RIDE_CHANNEL_ID = "ride_recording"

/** Action of the recording notification's tap: open the live ride screen. */
const val ACTION_OPEN_RIDE = "de.revlog.app.action.OPEN_RIDE"

/** Receiver interval: a fix per second. */
private const val FIX_INTERVAL_MILLIS = 1_000L

private const val NOTIFICATION_ID = 1

/**
 * Runs while a ride records (or is paused): a foreground service of type location with an ongoing notification of
 * state and distance, so the recording goes on with the screen off or the app in the background. Fixes come from
 * the platform GPS provider once per second on a thread of their own and go to the [RideRecorder]. It ends itself
 * once the recording is stopped or gone. Started from the foreground, or by a paired device's connect for an
 * automatic ride ([AutoRides]); it is not restarted by the system after the process died, the recording then comes
 * back paused. While an automatic ride waits for its device after a disconnect, the notification says when it saves
 * and offers "Keep recording" and "Save now".
 */
class RideRecordingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var recorder: RideRecorder
    private lateinit var locationManager: LocationManager
    private val thread = HandlerThread("ride-recording")
    private var listening = false
    private var watching = false
    private var vehicleName: String? = null

    private val listener = LocationListener { location -> recorder.onFix(location.toGpsPoint()) }

    override fun onCreate() {
        super.onCreate()
        val container = (application as RevlogApplication).container
        recorder = container.rideRecorder
        locationManager = getSystemService(LocationManager::class.java)
        thread.start()
        createChannel(this)
        scope.launch {
            // The live screen can move the recording to another vehicle
            recorder.state
                .map { it?.vehicleId }
                .distinctUntilChanged()
                .collect { id ->
                    vehicleName = id?.let { container.vehicles.get(it)?.name }
                    updateNotification()
                }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val started =
            try {
                startForeground(
                    NOTIFICATION_ID,
                    build(recorder.state.value),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
                true
            } catch (_: RuntimeException) {
                // Not allowed now (no location permission, or not started from the foreground)
                false
            }
        if (!started) {
            refused(this)
            stopSelf()
            return START_NOT_STICKY
        }
        // Started again on resume while still running: the watchers below run once
        if (watching) return START_NOT_STICKY
        watching = true
        scope.launch {
            recorder.state
                .map { it?.status }
                .distinctUntilChanged()
                .collect { status ->
                    when (status) {
                        RideStatus.Recording, RideStatus.AutoPaused -> listen()
                        RideStatus.Paused -> mute()
                        RideStatus.Stopped, null -> stop()
                    }
                }
        }
        scope.launch {
            recorder.state
                .map { ride ->
                    ride?.let { listOf(it.status, formatRideKm(it.distanceMetres), it.automatic, it.disconnectedAt) }
                }.distinctUntilChanged()
                .collect { updateNotification() }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        mute()
        scope.cancel()
        thread.quitSafely()
        super.onDestroy()
    }

    private fun listen() {
        if (listening) return
        val granted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            recorder.pause()
            return
        }
        try {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                FIX_INTERVAL_MILLIS,
                0f,
                listener,
                thread.looper,
            )
            listening = true
        } catch (_: SecurityException) {
            recorder.pause()
        } catch (_: IllegalArgumentException) {
            // No GPS provider on this device
            recorder.pause()
        }
    }

    private fun mute() {
        if (!listening) return
        locationManager.removeUpdates(listener)
        listening = false
    }

    private fun stop() {
        mute()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotification() {
        val ride = recorder.state.value ?: return
        if (ride.status == RideStatus.Stopped) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, build(ride))
    }

    private fun build(ride: LiveRide?): Notification {
        val waiting = ride?.disconnectedAt
        val state =
            getString(
                when {
                    waiting != null -> R.string.auto_device_left
                    ride?.status == RideStatus.Paused -> R.string.ride_status_paused
                    ride?.status == RideStatus.AutoPaused -> R.string.ride_status_auto_paused
                    else -> R.string.ride_status_recording
                },
            )
        val title = vehicleName?.let { getString(R.string.joined_pair, state, it) } ?: state
        val km = getString(R.string.km_value, formatRideKm(ride?.distanceMetres ?: 0.0))
        val text =
            when {
                waiting != null -> {
                    getString(R.string.auto_saves_at, formatTimeOfDay(waiting.plus(AUTO_SAVE_DELAY)), km)
                }

                ride?.automatic == true -> {
                    getString(R.string.joined_pair, km, getString(R.string.ride_automatic))
                }

                else -> {
                    km
                }
            }
        val intent =
            Intent(this, MainActivity::class.java)
                .setAction(ACTION_OPEN_RIDE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending =
            PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val builder =
            Notification
                .Builder(this, RIDE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_ride)
                .setColor(getColor(R.color.accent))
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pending)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        if (waiting != null) {
            builder.addAction(action(AutoRideActionReceiver.ACTION_KEEP_RECORDING, R.string.auto_keep_recording, 1))
            builder.addAction(action(AutoRideActionReceiver.ACTION_SAVE_NOW, R.string.auto_save_now, 2))
        }
        return builder.build()
    }

    private fun action(
        action: String,
        label: Int,
        code: Int,
    ): Notification.Action {
        val intent = Intent(this, AutoRideActionReceiver::class.java).setAction(action)
        val pending =
            PendingIntent.getBroadcast(
                this,
                code,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        return Notification.Action.Builder(null, getString(label), pending).build()
    }

    companion object {
        /** Creates the channel; safe to call again (an existing channel keeps the user's settings). */
        fun createChannel(context: Context) {
            val channel =
                NotificationChannel(
                    RIDE_CHANNEL_ID,
                    context.getString(R.string.ride_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = context.getString(R.string.ride_channel_description) }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        /**
         * Starts the service for the running recording; call from the foreground, or from a paired device's
         * connect (exempt from the background start limits).
         */
        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, RideRecordingService::class.java))
            } catch (_: IllegalStateException) {
                refused(context)
            }
        }

        /**
         * Not allowed to record now: an automatic ride is undone or paused with a notice (see
         * [AutoRides.serviceRefused]); one started by hand is paused, so the live screen offers to resume.
         */
        private fun refused(context: Context) {
            val container = (context.applicationContext as RevlogApplication).container
            if (!container.autoRides.serviceRefused()) container.rideRecorder.pause()
        }
    }
}

private fun Location.toGpsPoint() =
    GpsPoint(
        time = Instant.ofEpochMilli(time),
        lat = latitude,
        lon = longitude,
        elevation = if (hasAltitude()) altitude else null,
        speed = if (hasSpeed()) speed.toDouble() else null,
        accuracy = if (hasAccuracy()) accuracy.toDouble() else null,
        verticalAccuracy = if (hasVerticalAccuracy()) verticalAccuracyMeters.toDouble() else null,
    )
