package de.revlog.app.recording

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager

/** What automatic rides need from the system; each item is fixed from Settings, Automatic rides. */
data class AutoRideChecklist(
    /** Nearby devices (BLUETOOTH_CONNECT): without it no connect reaches the app and no paired device shows. */
    val nearbyDevices: Boolean,
    val preciseLocation: Boolean,
    /** Location all the time, so a recording can start while the app is not on screen. */
    val backgroundLocation: Boolean,
    /** Notifications, for the recording and what happened to a ride. */
    val notifications: Boolean,
    /** Battery optimization off, so the system does not stop a recording in the background. */
    val batteryUnrestricted: Boolean,
) {
    val complete: Boolean
        get() = nearbyDevices && preciseLocation && backgroundLocation && notifications && batteryUnrestricted
}

/** The checklist as the system says now. */
fun Context.autoRideChecklist(): AutoRideChecklist {
    fun granted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    return AutoRideChecklist(
        nearbyDevices = granted(Manifest.permission.BLUETOOTH_CONNECT),
        preciseLocation = granted(Manifest.permission.ACCESS_FINE_LOCATION),
        backgroundLocation = granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
        notifications =
            granted(Manifest.permission.POST_NOTIFICATIONS) &&
                getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
        batteryUnrestricted = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
    )
}

/**
 * Phone makers known to stop background apps beyond Android's battery optimization (see dontkillmyapp.com), by the
 * lower-case start of `Build.MANUFACTURER`.
 */
private val BackgroundKillers =
    listOf(
        "samsung",
        "xiaomi",
        "redmi",
        "poco",
        "oneplus",
        "huawei",
        "honor",
        "oppo",
        "realme",
        "vivo",
        "iqoo",
        "meizu",
        "asus",
        "nokia",
        "hmd global",
        "tecno",
        "infinix",
    )

/** Whether the phone's maker [manufacturer] is known to stop apps in the background on its own. */
fun stopsBackgroundApps(manufacturer: String): Boolean {
    val maker = manufacturer.trim().lowercase()
    return BackgroundKillers.any { maker.startsWith(it) }
}
