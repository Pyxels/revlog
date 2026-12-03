package de.revlog.app.recording

import android.content.Context
import android.os.PowerManager
import de.revlog.app.data.AppPreferences
import de.revlog.app.data.RideRepository
import de.revlog.app.data.RideTriggerDao
import de.revlog.app.data.VehicleRepository
import de.revlog.app.ui.ride.defaultRideTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant

/**
 * Starts and saves rides when a paired Bluetooth device switched on for them connects and disconnects (see
 * [connectAction] and [disconnectAction]). The 2 minute wait after a disconnect runs here while the recording
 * service keeps the process in the foreground, with a wake lock so the phone sleeping does not stretch it. Events
 * are handled one at a time.
 */
class AutoRides(
    private val context: Context,
    private val recorder: RideRecorder,
    private val rides: RideRepository,
    private val vehicles: VehicleRepository,
    private val triggers: RideTriggerDao,
    private val preferences: AppPreferences,
    private val notifier: AutoRideNotifier,
    private val scope: CoroutineScope,
    private val clock: () -> Instant = Instant::now,
) {
    private val mutex = Mutex()

    /** Waits out the time after every disconnect of the recording's device, then saves it. */
    fun watch() {
        scope.launch {
            recorder.state
                .map { it?.disconnectedAt }
                .distinctUntilChanged()
                .collectLatest { at -> if (at != null) waitAndSave(at) }
        }
    }

    private suspend fun waitAndSave(disconnectedAt: Instant) {
        val power = context.getSystemService(PowerManager::class.java)
        val lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "revlog:automatic-ride")
        val left = AUTO_SAVE_DELAY.minus(Duration.between(disconnectedAt, clock())).coerceAtLeast(Duration.ZERO)
        lock.acquire(left.toMillis() + WAKE_LOCK_MARGIN_MILLIS)
        try {
            delay(left.toMillis())
            // Runs to its end once begun (see save), awake
            save(disconnectedAt)
        } finally {
            if (lock.isHeld) lock.release()
        }
    }

    /** A paired device connected. */
    suspend fun onConnected(
        address: String,
        name: String?,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) { recorder.restore() }
        val action =
            connectAction(
                address = address,
                enabled = preferences.autoRidesEnabled.first(),
                trigger = triggers.get(address),
                checklistComplete = context.autoRideChecklist().complete,
                ride = recorder.state.value,
                activeVehicleIds = vehicles.observeActive().first().map { it.id },
                lastVehicleId = preferences.lastVehicleId.first(),
            )
        when (action) {
            ConnectAction.Ignore -> {
                Unit
            }

            ConnectAction.ChecklistMissing -> {
                notifier.checklistMissing()
            }

            ConnectAction.Busy -> {
                notifier.busy(waiting = recorder.state.value?.status == RideStatus.Stopped)
            }

            ConnectAction.Resume -> {
                if (recorder.reconnect(address)) {
                    notifier.cancelNotStarted()
                    RideRecordingService.start(context)
                }
            }

            is ConnectAction.Start -> {
                when (recorder.start(action.vehicleId, device = address)) {
                    StartResult.Started -> {
                        notifier.cancelNotStarted()
                        RideRecordingService.start(context)
                    }

                    // Raced with a recording started meanwhile, an import, or a full disk: nothing starts
                    StartResult.Exists, StartResult.ImportRunning, StartResult.Failed -> {
                        Unit
                    }
                }
            }
        }
        // Keeps the name current, e.g. after it was changed in the system settings
        val trigger = triggers.get(address)
        if (name != null && trigger != null && trigger.name != name) triggers.put(address, name, trigger.vehicleId)
    }

    /** A paired device disconnected. */
    suspend fun onDisconnected(address: String) {
        val save =
            mutex.withLock {
                withContext(Dispatchers.IO) { recorder.restore() }
                when (disconnectAction(address, recorder.state.value)) {
                    DisconnectAction.Ignore -> {
                        false
                    }

                    DisconnectAction.Wait -> {
                        recorder.disconnect(address)
                        false
                    }

                    DisconnectAction.Save -> {
                        true
                    }
                }
            }
        if (save) save(disconnectedAt = null)
    }

    /** "Keep recording": the countdown ends and the ride goes on without its device. */
    fun keepRecording() {
        scope.launch { mutex.withLock { recorder.keepRecording() } }
    }

    /** "Save now": saves the waiting ride without waiting out the rest. */
    fun saveNow() {
        val at = recorder.state.value?.disconnectedAt ?: return
        scope.launch { save(at) }
    }

    /**
     * Saves the automatic recording without the finish form: default title, no odometer, its last accurate fix as
     * the parked spot; under [MIN_AUTOMATIC_RIDE_METRES] it is discarded. [disconnectedAt] is the disconnect waited
     * for (nothing happens once that changed), null for a recording cut off by the app being closed.
     */
    private suspend fun save(disconnectedAt: Instant?) =
        withContext(NonCancellable) {
            mutex.withLock {
                val live = recorder.state.value ?: return@withLock
                val expected = if (disconnectedAt == null) live.interrupted else live.disconnectedAt == disconnectedAt
                if (!expected || live.status == RideStatus.Stopped) return@withLock
                // Stopped first: should the save fail, the ride waits for the finish form like any stopped one
                recorder.stop()
                val finished =
                    withContext(Dispatchers.Default) {
                        finishedRide(
                            vehicleId = live.vehicleId,
                            raw = recorder.rawTrack(),
                            afterAutoPause = recorder.segmentsAfterAutoPause(),
                            fallbackStart = live.startedAt,
                            automatic = true,
                            title = null,
                            notes = null,
                        )
                    }
                if (!keepsAutomaticRide(finished.ride.distanceMetres.toDouble())) {
                    recorder.clear()
                    notifier.discarded()
                    return@withLock
                }
                val start = checkNotNull(finished.ride.startedAt)
                val ride = finished.ride.copy(title = context.resources.defaultRideTitle(start))
                val spot = finished.endFix?.let { parkedSpotOf(live.vehicleId, it) }
                val id =
                    try {
                        rides.addRecorded(ride, reading = null, track = finished.track, spot = spot)
                    } catch (_: Exception) {
                        null
                    }
                if (id == null) {
                    // The vehicle is gone or the database failed: the stopped ride waits for the finish form
                    notifier.busy(waiting = true)
                    return@withLock
                }
                recorder.clear()
                notifier.saved(id, ride.distanceMetres.toDouble(), vehicles.get(live.vehicleId)?.name)
            }
        }
}

/** The wake lock outlasts the wait a little, so the save after it still runs awake. */
private const val WAKE_LOCK_MARGIN_MILLIS = 30_000L
