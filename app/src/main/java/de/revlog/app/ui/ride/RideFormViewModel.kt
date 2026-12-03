package de.revlog.app.ui.ride

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.OdometerReading
import de.revlog.app.data.OdometerSource
import de.revlog.app.data.Ride
import de.revlog.app.data.RideDetails
import de.revlog.app.data.Vehicle
import de.revlog.app.format.distanceInputText
import de.revlog.app.format.parseDistanceMetres
import de.revlog.app.recording.RideStatus
import de.revlog.app.recording.finishedRide
import de.revlog.app.recording.parkedSpotOf
import de.revlog.app.ride.GpsPoint
import de.revlog.app.ride.RideStats
import de.revlog.app.ride.Track
import de.revlog.app.ride.lastAccurateFix
import de.revlog.app.ride.rideStats
import de.revlog.app.ui.components.trimmedOrNull
import de.revlog.app.ui.odometer.OdometerField
import de.revlog.app.ui.odometer.SaveOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What the ride form does. */
sealed interface RideFormMode {
    /** Saving the stopped recording. */
    data object Finish : RideFormMode

    /** A manual ride of [vehicleId]; [rideId] null adds one. A saved one can also move to another vehicle. */
    data class Manual(
        val vehicleId: Long,
        val rideId: Long?,
    ) : RideFormMode

    /** Vehicle, title, note and odometer of a recorded ride. */
    data class EditRecorded(
        val rideId: Long,
    ) : RideFormMode
}

/** Fields that can hold an error or warning, in form order. */
enum class RideField { Distance, Odometer }

/**
 * Finishing a recorded ride (title, note, optional odometer, whether its end is the parked spot, stats shown),
 * editing one, or adding and editing a manual ride (date, distance, note). Editing can move a saved ride to
 * another vehicle. The odometer is optional; a value is checked against its neighbours (of the picked vehicle)
 * like any reading. On finish the stats come from the full recording, only the simplified track is stored, and the raw
 * recording is deleted once the ride is saved.
 */
class RideFormViewModel(
    private val container: AppContainer,
    val mode: RideFormMode,
) : ViewModel() {
    val today: LocalDate = LocalDate.now()
    val title = TextFieldState()
    val notes = TextFieldState()
    val distance = TextFieldState()
    var date by mutableStateOf(today)
    val odometer = OdometerField()
    var showNotes by mutableStateOf(false)
    var datePickerOpen by mutableStateOf(false)
    var confirmDiscard by mutableStateOf(false)

    var vehicle by mutableStateOf<Vehicle?>(null)
        private set

    /**
     * The vehicles a saved ride can move to: those in the garage, plus its own should it be archived. Empty while
     * loading and for a new ride.
     */
    var vehicleOptions by mutableStateOf(emptyList<Vehicle>())
        private set

    /** Set when the picked vehicle left the garage before the save; nothing was saved. */
    var vehicleUnavailable by mutableStateOf(false)
        private set

    /** Stats of the stopped recording (finish) or of the stored ride (edit); null for a manual ride or while loading. */
    var stats by mutableStateOf<RideStats?>(null)
        private set

    /** The last accurate fix of the stopped recording, offered as the vehicle's parked spot; null without one. */
    var endFix by mutableStateOf<GpsPoint?>(null)
        private set

    /** Whether saving the finished ride also saves [endFix] as the parked spot; on by default. */
    var saveParked by mutableStateOf(true)

    /** Start of the stopped recording, for the default title. */
    var startedAt by mutableStateOf<Instant?>(null)
        private set

    val manual: Boolean get() = mode is RideFormMode.Manual
    val editing: Boolean get() = mode is RideFormMode.EditRecorded || (mode as? RideFormMode.Manual)?.rideId != null

    private var original: RideDetails? = null
    private var raw: Track = emptyList()
    private var afterAutoPause: Set<Int> = emptySet()
    private var vehicleId = 0L
    private var automatic = false
    private var vehicleLoad: Job? = null
    private var attempted by mutableStateOf(false)

    /** Set while saving; the form cannot be closed then, so a finished ride is never saved half. */
    var saving by mutableStateOf(false)
        private set

    /** Set when the finished ride's vehicle is gone (replaced by an import); the recording is kept. */
    var vehicleGone by mutableStateOf(false)
        private set

    /** The id of the saved ride, once saved. */
    var savedId by mutableStateOf<Long?>(null)
        private set

    /** Set once the stopped recording was discarded (or is gone): the form closes. */
    var gone by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            when (mode) {
                RideFormMode.Finish -> loadRecording()
                is RideFormMode.Manual -> loadManual(mode)
                is RideFormMode.EditRecorded -> loadRecorded(mode.rideId)
            }
            if (vehicleId == 0L) return@launch
            val readings = container.odometer.getForVehicle(vehicleId)
            val loaded = container.vehicles.get(vehicleId)?.also { odometer.load(it, readings) }
            if (loaded != null && editing) {
                val active = container.vehicles.observeActive().first()
                vehicleOptions = if (active.any { it.id == loaded.id }) active else listOf(loaded) + active
            }
            vehicle = loaded
        }
    }

    /** Moves the edited ride to [picked] on save; its odometer is checked against that vehicle's readings now. */
    fun selectVehicle(picked: Vehicle) {
        if (saving || picked.id == vehicleId) return
        vehicleId = picked.id
        vehicle = picked
        vehicleUnavailable = false
        // A warning confirmed for the old vehicle does not hold for the new one's readings
        odometer.resetAttempt()
        vehicleLoad?.cancel()
        vehicleLoad =
            viewModelScope.launch {
                odometer.load(picked, container.odometer.getForVehicle(picked.id))
            }
    }

    private suspend fun loadRecording() {
        val recorder = container.rideRecorder
        withContext(Dispatchers.IO) { recorder.restore() }
        val live = recorder.state.value
        if (live == null || live.status != RideStatus.Stopped) {
            gone = true
            return
        }
        vehicleId = live.vehicleId
        automatic = live.automatic
        raw = recorder.rawTrack()
        afterAutoPause = recorder.segmentsAfterAutoPause()
        val points = raw.flatten()
        val start = points.minOfOrNull { it.time } ?: live.startedAt
        val end = points.maxOfOrNull { it.time } ?: live.stoppedAt ?: start
        startedAt = start
        endFix = lastAccurateFix(raw)
        odometer.date = end.atZone(ZoneId.systemDefault()).toLocalDate()
        stats = withContext(Dispatchers.Default) { rideStats(raw, afterAutoPause) }
        // Closes should the recording go under it (an import, or a save elsewhere), so nothing typed is lost unseen
        viewModelScope.launch {
            recorder.state.first { it == null }
            if (!saving) gone = true
        }
    }

    private suspend fun loadManual(mode: RideFormMode.Manual) {
        vehicleId = mode.vehicleId
        val id = mode.rideId ?: return
        val details = container.rides.get(id) ?: return
        original = details
        date = details.ride.date
        distance.setTextAndPlaceCursorAtEnd(distanceInputText(details.ride.distanceMetres))
        notes.setTextAndPlaceCursorAtEnd(details.ride.notes.orEmpty())
        showNotes = details.ride.notes != null
    }

    private suspend fun loadRecorded(rideId: Long) {
        val details = container.rides.get(rideId) ?: return
        original = details
        val ride = details.ride
        vehicleId = ride.vehicleId
        title.setTextAndPlaceCursorAtEnd(ride.title.orEmpty())
        notes.setTextAndPlaceCursorAtEnd(ride.notes.orEmpty())
        showNotes = ride.notes != null
        val reading = details.reading
        if (reading != null) {
            odometer.editingId = reading.id
            odometer.fill(reading)
        } else {
            odometer.date = (ride.endedAt ?: ride.startedAt)?.atZone(ZoneId.systemDefault())?.toLocalDate() ?: ride.date
        }
    }

    /** Fills in the default title of a finished ride, once its start is known; [text] names it. */
    fun prefillTitle(text: String) {
        if (title.text.isEmpty()) title.setTextAndPlaceCursorAtEnd(text)
    }

    private val distanceMetres: Long? get() = parseDistanceMetres(distance.text.toString())?.takeIf { it > 0 }

    val distanceError: Boolean get() = attempted && manual && distanceMetres == null

    /** Saves when nothing is wrong, or when only a confirmed odometer warning is left; else the field to focus. */
    fun save(): RideField? {
        // The odometer check needs the picked vehicle's readings
        if (vehicleLoad?.isActive == true) return null
        attempted = true
        if (manual && distanceMetres == null) return RideField.Distance
        // The odometer is optional: an empty field takes no reading
        val km =
            if (manual || odometer.km.text.isEmpty()) {
                null
            } else {
                if (odometer.attempt() != SaveOutcome.Saving) return RideField.Odometer
                odometer.value ?: return RideField.Odometer
            }
        if (saving || vehicle == null) return null
        saving = true
        vehicleGone = false
        vehicleUnavailable = false
        viewModelScope.launch {
            val id =
                when (mode) {
                    // Saving the ride and clearing the recording must not be split by leaving the screen
                    RideFormMode.Finish -> withContext(NonCancellable) { saveFinished(km) }

                    is RideFormMode.Manual -> saveManual(checkNotNull(distanceMetres))

                    is RideFormMode.EditRecorded -> saveEdited(km)
                }
            when {
                id == null && mode == RideFormMode.Finish -> {
                    vehicleGone = true
                    saving = false
                }

                id == null -> {
                    vehicleUnavailable = true
                    saving = false
                }

                else -> {
                    savedId = id
                }
            }
        }
        return null
    }

    private fun reading(km: Int?): OdometerReading? {
        if (km == null) return null
        val base =
            original?.reading
                ?: OdometerReading(vehicleId = vehicleId, date = odometer.date, km = km, source = OdometerSource.Ride)
        return base.copy(vehicleId = vehicleId, date = odometer.date, km = km)
    }

    /** Saves the finished recording, then clears it; null (recording kept) when its vehicle is gone. */
    private suspend fun saveFinished(km: Int?): Long? {
        val recorder = container.rideRecorder
        val finished =
            withContext(Dispatchers.Default) {
                finishedRide(
                    vehicleId = vehicleId,
                    raw = raw,
                    afterAutoPause = afterAutoPause,
                    fallbackStart = startedAt ?: Instant.now(),
                    automatic = automatic,
                    title = title.trimmedOrNull(),
                    notes = notes.trimmedOrNull(),
                )
            }
        val spot = endFix?.takeIf { saveParked }?.let { parkedSpotOf(vehicleId, it) }
        val id = container.rides.addRecorded(finished.ride, reading(km), finished.track, spot) ?: return null
        // Saved: the raw recording goes only now, so a failed save keeps it
        recorder.clear()
        return id
    }

    private suspend fun saveManual(metres: Long): Long? {
        val base = original?.ride
        val ride =
            (base ?: Ride(vehicleId = vehicleId, date = date, manual = true, distanceMetres = metres)).copy(
                vehicleId = vehicleId,
                date = date,
                distanceMetres = metres,
                notes = notes.trimmedOrNull(),
            )
        return if (base == null) container.rides.add(ride, reading = null) else saveChanged(ride, reading = null)
    }

    private suspend fun saveEdited(km: Int?): Long? {
        val ride =
            checkNotNull(original).ride.copy(
                vehicleId = vehicleId,
                title = title.trimmedOrNull(),
                notes = notes.trimmedOrNull(),
            )
        return saveChanged(ride, reading(km))
    }

    /**
     * Saves the edited [ride]; null when it was to move to a vehicle that has left the garage meanwhile. A moved ride
     * makes its new vehicle the shown one, so going back from its detail lands on that vehicle's rides.
     */
    private suspend fun saveChanged(
        ride: Ride,
        reading: OdometerReading?,
    ): Long? {
        val moved = ride.vehicleId != checkNotNull(original).ride.vehicleId
        // Not saved without a move only when the ride itself is gone: the form just closes
        if (!container.rides.change(ride, reading) && moved) return null
        if (moved) container.preferences.setLastVehicleId(ride.vehicleId)
        return ride.id
    }

    /** Deletes the stopped recording for good. */
    fun discard() {
        confirmDiscard = false
        if (saving) return
        saving = true
        container.rideRecorder.clear()
        gone = true
    }
}
