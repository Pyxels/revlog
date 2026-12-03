package de.revlog.app.ui.ride

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.data.Vehicle
import de.revlog.app.recording.LiveRide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The ride being recorded, with its vehicle's name, and the rider's controls. */
@OptIn(ExperimentalCoroutinesApi::class)
class RideLiveViewModel(
    container: AppContainer,
) : ViewModel() {
    private val recorder = container.rideRecorder

    private val mutableRestored = MutableStateFlow(false)

    /** Whether a recording left by an earlier process was read back; until then, no recording means nothing yet. */
    val restored: StateFlow<Boolean> = mutableRestored

    init {
        // Normally done at app start already; reading the log stays off the main thread
        viewModelScope.launch(Dispatchers.IO) {
            recorder.restore()
            mutableRestored.value = true
        }
    }

    val ride: StateFlow<LiveRide?> = recorder.state

    val vehicleName: StateFlow<String?> =
        recorder.state
            .map { it?.vehicleId }
            .distinctUntilChanged()
            .flatMapLatest { id ->
                if (id == null) flowOf(null) else container.vehicles.observe(id).map { it?.name }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The vehicles in the garage, which the recording can move to. */
    val vehicles: StateFlow<List<Vehicle>> =
        container.vehicles.observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Moves the recording to [vehicleId]; it is saved for that vehicle. */
    fun changeVehicle(vehicleId: Long) = recorder.changeVehicle(vehicleId)

    private val autoRides = container.autoRides

    /** After the ride's device left: goes on recording without it. */
    fun keepRecording() = autoRides.keepRecording()

    /** After the ride's device left: saves it now instead of waiting. */
    fun saveNow() = autoRides.saveNow()

    fun pause() = recorder.pause()

    /** Resumes recording; the screen starts the service after checking the permission. */
    fun resume() = recorder.resume()

    fun stop() = recorder.stop()
}
