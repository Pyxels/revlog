package de.revlog.app.recording

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import de.revlog.app.RevlogApplication

/**
 * Bluetooth connects and disconnects of any device, for automatic rides. These broadcasts are exempt from the
 * limits on implicit broadcasts, and receiving them (with nearby devices allowed) lets the app start its recording
 * service from the background. Declared in the manifest, so they also reach an app that is not running; switched
 * off there and on by [AutoRides.watch] only while automatic rides are on or a device's recording runs.
 */
class BluetoothRideReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val connected =
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> true
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
                else -> return
            }
        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        val address = device.address ?: return
        val allowed =
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        // The name given in the system settings, else the one the device reports
        val name = if (allowed) device.alias ?: device.name else null
        // Which link of the device (classic or LE) this is; a dual-mode device has one of each
        val transport =
            intent.getIntExtra(BluetoothDevice.EXTRA_TRANSPORT, BluetoothDevice.TRANSPORT_AUTO).takeIf {
                it == BluetoothDevice.TRANSPORT_BREDR || it == BluetoothDevice.TRANSPORT_LE
            }
        val container = (context.applicationContext as RevlogApplication).container
        val pending = goAsync()
        container.handleAutoRide(
            event = { if (connected) onConnected(address, name, transport) else onDisconnected(address, transport) },
            done = pending::finish,
        )
    }
}

/** "Keep recording" and "Save now" of the recording notification while a ride waits for its device. */
class AutoRideActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val autoRides = (context.applicationContext as RevlogApplication).container.autoRides
        when (intent.action) {
            ACTION_KEEP_RECORDING -> autoRides.keepRecording()
            ACTION_SAVE_NOW -> autoRides.saveNow()
        }
    }

    companion object {
        const val ACTION_KEEP_RECORDING = "de.revlog.app.action.KEEP_RECORDING"
        const val ACTION_SAVE_NOW = "de.revlog.app.action.SAVE_NOW"
    }
}
