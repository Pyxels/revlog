package de.revlog.app.ui.settings

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.BuildConfig
import de.revlog.app.data.RideTrigger
import de.revlog.app.data.Vehicle
import de.revlog.app.data.deviceName
import de.revlog.app.recording.AutoRideChecklist
import de.revlog.app.recording.autoRideChecklist
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A Bluetooth device as Settings, Automatic rides lists it. */
data class AutoRideDevice(
    val address: String,
    val name: String,
    /** Among the system's paired devices; a device switched on and unpaired since still shows, to switch it off. */
    val paired: Boolean,
    /** Its trigger while it is switched on. */
    val trigger: RideTrigger?,
)

/** A device that only debug builds list, so the flows can be tried where there is no Bluetooth (the emulator). */
private val TestDevice = AutoRideDevice("00:11:22:33:44:55", "Test device", paired = true, trigger = null)

/**
 * Settings, Automatic rides: the switch, the checklist of what they need (checked again on every resume) and the
 * paired devices, each switched on or off with its vehicle.
 */
class AutoRidesViewModel(
    private val container: AppContainer,
) : ViewModel() {
    /** Whether automatic rides are on; null until loaded. */
    val enabled: StateFlow<Boolean?> =
        container.preferences.autoRidesEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setEnabled(on: Boolean) {
        viewModelScope.launch { container.preferences.setAutoRidesEnabled(on) }
    }

    var checklist by mutableStateOf<AutoRideChecklist?>(null)
        private set

    private var paired by mutableStateOf<List<Pair<String, String>>>(emptyList())

    /** Checks the system again: the checklist and the paired devices. */
    fun refresh(context: Context) {
        checklist = context.autoRideChecklist()
        paired = pairedDevices(context)
    }

    /** Vehicles in the garage, which a device can record for, and the archived ones, by id, for their names. */
    val vehicles: StateFlow<List<Vehicle>> =
        container.vehicles.observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val archived: StateFlow<List<Vehicle>> =
        container.vehicles.observeArchived().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val triggers: StateFlow<List<RideTrigger>?> =
        container.rideTriggers.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The paired devices, then those switched on but no longer paired; null until loaded. */
    val devices: StateFlow<List<AutoRideDevice>?> =
        combine(triggers, snapshotFlow { paired }) { stored, system ->
            if (stored == null) return@combine null
            val byAddress = stored.associateBy { it.address }
            val listed = system + if (BuildConfig.DEBUG) listOf(TestDevice.address to TestDevice.name) else emptyList()
            val known =
                listed.map { (address, name) -> AutoRideDevice(address, name, paired = true, byAddress[address]) }
            val gone =
                stored
                    .filter { trigger -> listed.none { it.first == trigger.address } }
                    .map { AutoRideDevice(it.address, it.name, paired = false, it) }
            known + gone
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Switches [device] on (last used vehicle) or off. */
    fun setOn(
        device: AutoRideDevice,
        on: Boolean,
    ) {
        viewModelScope.launch {
            if (on) {
                container.rideTriggers.put(device.address, device.name, vehicleId = null)
            } else {
                container.rideTriggers.delete(device.address)
            }
        }
    }

    /** Sets the vehicle [device] records for; null: the last used vehicle. */
    fun setVehicle(
        device: AutoRideDevice,
        vehicleId: Long?,
    ) {
        viewModelScope.launch { container.rideTriggers.put(device.address, device.name, vehicleId) }
    }

    /** Debug builds only: acts as if [device] connected or disconnected. */
    fun simulate(
        device: AutoRideDevice,
        connected: Boolean,
    ) {
        if (!BuildConfig.DEBUG) return
        container.handleAutoRide(
            event = { if (connected) onConnected(device.address, device.name) else onDisconnected(device.address) },
            done = {},
        )
    }
}

/**
 * The system's paired devices as address and name (the one given in the system settings first), by name;
 * none without the nearby devices permission.
 */
private fun pairedDevices(context: Context): List<Pair<String, String>> {
    if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
        return emptyList()
    }
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
    return try {
        adapter.bondedDevices
            .orEmpty()
            .map { it.address to deviceName(it.alias ?: it.name, it.address) }
            .sortedBy { it.second.lowercase() }
    } catch (_: SecurityException) {
        emptyList()
    }
}
