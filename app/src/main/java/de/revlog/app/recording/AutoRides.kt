package de.revlog.app.recording

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import de.revlog.app.data.AppPreferences
import de.revlog.app.data.RideRepository
import de.revlog.app.data.RideTriggerDao
import de.revlog.app.data.VehicleRepository
import de.revlog.app.data.deviceName
import de.revlog.app.ui.ride.defaultRideTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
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

    /** The open links of each device, by transport ([ANY_LINK] when unknown); guarded by [mutex]. */
    private val links = HashMap<String, MutableSet<Int>>()

    /**
     * Waits out the time after every disconnect of the recording's device, then saves it (at once for a wait that
     * ran out while the app was closed), and keeps the Bluetooth receiver on only while it can matter: automatic
     * rides switched on, or a recording a device started.
     */
    fun watch() {
        scope.launch {
            recorder.state
                .map { it?.disconnectedAt }
                .distinctUntilChanged()
                .collectLatest { at -> if (at != null) waitAndSave(at) }
        }
        scope.launch {
            combine(preferences.autoRidesEnabled, recorder.state.map { it?.device != null }) { on, device ->
                on ||
                    device
            }.distinctUntilChanged()
                .collect { on ->
                    // Links opened or closed while the receiver was off went unseen, so none of them can be trusted
                    mutex.withLock { links.clear() }
                    setReceiverEnabled(on)
                }
        }
    }

    private fun setReceiverEnabled(on: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, BluetoothRideReceiver::class.java),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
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

    /**
     * A link of a paired device opened ([transport] as `BluetoothDevice.EXTRA_TRANSPORT`, null when unknown); only
     * the first open link of a device counts as its connect.
     */
    suspend fun onConnected(
        address: String,
        name: String?,
        transport: Int? = null,
    ) = mutex.withLock {
        val first = links[address].isNullOrEmpty()
        links.getOrPut(address) { HashSet() } += transport ?: ANY_LINK
        if (!first || !preferences.autoRidesEnabled.first()) return@withLock
        withContext(Dispatchers.IO) { recorder.restore() }
        // A wait that ran out while the app was closed ends in a save, never in resuming a ride hours old
        expiredWait(recorder.state.value, clock())?.let { saveLocked(it) }
        val action =
            connectAction(
                address = address,
                enabled = true,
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
        // Keeps the name current, e.g. after it was changed in the system settings; never blank, never too long
        val trigger = triggers.get(address) ?: return@withLock
        val current = name?.takeIf { it.isNotBlank() }?.let { deviceName(it, address) } ?: return@withLock
        if (trigger.name != current) triggers.put(address, current, trigger.vehicleId)
    }

    /**
     * A link of a paired device closed ([transport] as for [onConnected], null: all of them); the device counts as
     * gone only once no link is left, so a dual-mode device dropping its LE link while its audio link stays does not
     * end a ride.
     */
    suspend fun onDisconnected(
        address: String,
        transport: Int? = null,
    ) = mutex.withLock {
        val open = links[address]
        if (transport == null) open?.clear() else open?.removeAll(setOf(transport, ANY_LINK))
        if (!open.isNullOrEmpty()) return@withLock
        links.remove(address)
        withContext(Dispatchers.IO) { recorder.restore() }
        expiredWait(recorder.state.value, clock())?.let { saveLocked(it) }
        when (disconnectAction(address, recorder.state.value)) {
            DisconnectAction.Ignore -> Unit
            DisconnectAction.Wait -> recorder.disconnect(address)
            DisconnectAction.Save -> saveLocked(disconnectedAt = null)
        }
    }

    /**
     * The recording service may not start (e.g. location all the time taken back meanwhile): an automatic recording
     * that has not recorded anything yet is undone, one with fixes stays paused, and a notice leads to the checklist.
     * False for a recording by hand, which the caller pauses as before.
     */
    fun serviceRefused(): Boolean {
        val live = recorder.state.value ?: return false
        if (live.device == null || live.status == RideStatus.Stopped) return false
        if (recorder.rawTrack().all { it.isEmpty() }) recorder.clear() else recorder.pause()
        notifier.checklistMissing()
        return true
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

    private suspend fun save(disconnectedAt: Instant?) =
        withContext(NonCancellable) { mutex.withLock { saveLocked(disconnectedAt) } }

    /**
     * Saves the automatic recording without the finish form: default title, no odometer, its last accurate fix as
     * the parked spot; under [MIN_AUTOMATIC_RIDE_METRES] it is discarded. [disconnectedAt] is the wait the save is
     * for (nothing happens once that changed), null for a recording cut off by the app being closed. The recording
     * is marked as saving meanwhile, so neither the rider nor the live screen can change or stop it; a failed save
     * stops it, so it waits for the finish form. Call with [mutex] held.
     */
    private suspend fun saveLocked(disconnectedAt: Instant?) {
        val live = recorder.state.value ?: return
        if (!recorder.beginSave(disconnectedAt)) return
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
            return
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
            recorder.saveFailed()
            notifier.waitsToSave()
            return
        }
        recorder.clear()
        notifier.saved(id, ride.distanceMetres.toDouble(), vehicles.get(live.vehicleId)?.name)
    }
}

/** A link of unknown transport, which any disconnect of the device closes. */
private const val ANY_LINK = -1

/** The wake lock outlasts the wait a little, so the save after it still runs awake. */
private const val WAKE_LOCK_MARGIN_MILLIS = 30_000L
