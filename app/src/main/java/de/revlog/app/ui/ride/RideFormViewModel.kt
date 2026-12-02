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
import de.revlog.app.data.ParkedSpot
import de.revlog.app.data.Ride
import de.revlog.app.data.RideDetails
import de.revlog.app.data.Vehicle
import de.revlog.app.format.distanceInputText
import de.revlog.app.format.parseDistanceMetres
import de.revlog.app.recording.RideStatus
import de.revlog.app.ride.GpsPoint
import de.revlog.app.ride.RideStats
import de.revlog.app.ride.Track
import de.revlog.app.ride.lastAccurateFix
import de.revlog.app.ride.rideStats
import de.revlog.app.ride.storedTrack
import de.revlog.app.ui.components.trimmedOrNull
import de.revlog.app.ui.odometer.OdometerField
import de.revlog.app.ui.odometer.SaveOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** What the ride form does. */
sealed interface RideFormMode {
    /** Saving the stopped recording. */
    data object Finish : RideFormMode

    /** A manual ride of [vehicleId]; [rideId] null adds one. */
    data class Manual(
        val vehicleId: Long,
        val rideId: Long?,
    ) : RideFormMode

    /** Title, note and odometer of a recorded ride. */
    data class EditRecorded(
        val rideId: Long,
    ) : RideFormMode
}

/** Fields that can hold an error or warning, in form order. */
enum class RideField { Distance, Odometer }

/**
 * Finishing a recorded ride (title, note, optional odometer, whether its end is the parked spot, stats shown),
 * editing one, or adding and editing a manual ride (date, distance, note). The odometer is optional; a value is
 * checked against its neighbours like any reading. On finish the stats come from the full recording, only the simplified track is stored, and the raw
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
            odometer.readings = container.odometer.getForVehicle(vehicleId)
            vehicle = container.vehicles.get(vehicleId)?.also { odometer.startKm = it.startOdometerKm }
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
        raw = recorder.rawTrack()
        afterAutoPause = recorder.segmentsAfterAutoPause()
        val points = raw.flatten()
        val start = points.minOfOrNull { it.time } ?: live.startedAt
        val end = points.maxOfOrNull { it.time } ?: live.stoppedAt ?: start
        startedAt = start
        endFix = lastAccurateFix(raw)
        odometer.date = end.atZone(ZoneId.systemDefault()).toLocalDate()
        stats = withContext(Dispatchers.Default) { rideStats(raw, afterAutoPause) }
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
        viewModelScope.launch {
            val id =
                when (mode) {
                    // Saving the ride and clearing the recording must not be split by leaving the screen
                    RideFormMode.Finish -> withContext(NonCancellable) { saveFinished(km) }

                    is RideFormMode.Manual -> saveManual(checkNotNull(distanceMetres))

                    is RideFormMode.EditRecorded -> saveEdited(km)
                }
            if (id == null) {
                vehicleGone = true
                saving = false
            } else {
                savedId = id
            }
        }
        return null
    }

    private fun reading(km: Int?): OdometerReading? {
        if (km == null) return null
        val base =
            original?.reading
                ?: OdometerReading(vehicleId = vehicleId, date = odometer.date, km = km, source = OdometerSource.Ride)
        return base.copy(date = odometer.date, km = km)
    }

    /** Saves the finished recording, then clears it; null (recording kept) when its vehicle is gone. */
    private suspend fun saveFinished(km: Int?): Long? {
        val recorder = container.rideRecorder
        val (computed, track) = withContext(Dispatchers.Default) { rideStats(raw, afterAutoPause) to storedTrack(raw) }
        val points = raw.flatten()
        val start = points.minOfOrNull { it.time } ?: startedAt ?: Instant.now()
        val end = points.maxOfOrNull { it.time } ?: start
        val duration = Duration.between(start, end).seconds.coerceAtLeast(0)
        val ride =
            Ride(
                vehicleId = vehicleId,
                date = start.atZone(ZoneId.systemDefault()).toLocalDate(),
                manual = false,
                distanceMetres = computed.distanceMetres.roundToLong(),
                startedAt = start,
                endedAt = end,
                durationSeconds = duration,
                movingSeconds = computed.movingTime.seconds.coerceIn(0, duration),
                averageSpeedMps = computed.averageSpeedMps?.takeIf { it.isFinite() },
                maxSpeedMps = computed.maxSpeedMps?.takeIf { it.isFinite() && it >= 0 },
                elevationGainMetres = computed.elevationGainMetres.takeIf { it.isFinite() }?.roundToInt(),
                title = title.trimmedOrNull(),
                notes = notes.trimmedOrNull(),
            )
        val spot =
            endFix?.takeIf { saveParked }?.let {
                ParkedSpot(
                    vehicleId = vehicleId,
                    lat = it.lat,
                    lon = it.lon,
                    accuracyMetres = it.accuracy,
                    parkedAt = it.time,
                )
            }
        val id = container.rides.addRecorded(ride, reading(km), track, spot) ?: return null
        // Saved: the raw recording goes only now, so a failed save keeps it
        recorder.clear()
        return id
    }

    private suspend fun saveManual(metres: Long): Long {
        val base = original?.ride
        val ride =
            (base ?: Ride(vehicleId = vehicleId, date = date, manual = true, distanceMetres = metres)).copy(
                date = date,
                distanceMetres = metres,
                notes = notes.trimmedOrNull(),
            )
        return if (base == null) {
            container.rides.add(ride, reading = null)
        } else {
            container.rides.change(ride, reading = null)
            ride.id
        }
    }

    private suspend fun saveEdited(km: Int?): Long {
        val ride = checkNotNull(original).ride.copy(title = title.trimmedOrNull(), notes = notes.trimmedOrNull())
        container.rides.change(ride, reading(km))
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
