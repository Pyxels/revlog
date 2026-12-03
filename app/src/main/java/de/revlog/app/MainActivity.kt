package de.revlog.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import de.revlog.app.notification.EXTRA_SERVICE_VEHICLE_ID
import de.revlog.app.recording.ACTION_EDIT_SAVED_RIDE
import de.revlog.app.recording.ACTION_OPEN_AUTO_RIDES
import de.revlog.app.recording.ACTION_OPEN_RIDE
import de.revlog.app.recording.ACTION_OPEN_SAVED_RIDE
import de.revlog.app.recording.EXTRA_RIDE_ID
import de.revlog.app.ui.navigation.AppLink
import de.revlog.app.ui.navigation.RevlogNavHost
import de.revlog.app.ui.theme.RevlogTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** A vehicle whose Service tab a tapped reminder notification asks to show; null once shown. */
    private var openServiceOf by mutableStateOf<Long?>(null)

    /** Whether the tapped recording notification asks for the live ride; false once shown. */
    private var openRide by mutableStateOf(false)

    /** Where a tapped automatic ride notification leads; null once shown. */
    private var link by mutableStateOf<AppLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Dark only: light system bar icons regardless of the system setting
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            RevlogTheme {
                RevlogNavHost(
                    openServiceOf = openServiceOf,
                    onServiceShow = { openServiceOf = null },
                    openRide = openRide,
                    onRideShow = { openRide = false },
                    link = link,
                    onLinkShow = { link = null },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as RevlogApplication).container.feedbackTrail.record("app shown")
    }

    override fun onStop() {
        (application as RevlogApplication).container.feedbackTrail.record("app hidden")
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        // Reopened from Recents: the task's root intent still carries the action of an old tap
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        if (intent.action == ACTION_OPEN_RIDE) {
            intent.action = null
            openRide = (application as RevlogApplication)
                .container.rideRecorder.state.value != null
            return
        }
        if (intent.action == ACTION_OPEN_AUTO_RIDES) {
            intent.action = null
            link = AppLink.AutoRides
            return
        }
        if (intent.action == ACTION_OPEN_SAVED_RIDE || intent.action == ACTION_EDIT_SAVED_RIDE) {
            handleSavedRide(intent)
            return
        }
        handleReminder(intent)
    }

    /**
     * The "Ride saved" notification opens the ride, its "Add odometer" also the ride's edit; read-only (no edit) once
     * its vehicle is archived, nothing once the ride is gone.
     */
    private fun handleSavedRide(intent: Intent) {
        val edit = intent.action == ACTION_EDIT_SAVED_RIDE
        val rideId = intent.getLongExtra(EXTRA_RIDE_ID, 0L)
        intent.action = null
        if (rideId <= 0L) return
        val container = (application as RevlogApplication).container
        container.autoRideNotifier.cancelResult()
        lifecycleScope.launch {
            val ride = container.rides.get(rideId)?.ride ?: return@launch
            val readOnly = container.vehicles.get(ride.vehicleId)?.archivedAt != null
            link = AppLink.Ride(rideId, readOnly, ride.vehicleId.takeIf { edit && !readOnly })
        }
    }

    /**
     * A reminder notification makes its vehicle the current one and asks for its Service tab. A vehicle archived
     * since then is ignored, so the app opens as usual.
     */
    private fun handleReminder(intent: Intent) {
        // Reopened from Recents: the task's root intent still carries the extra of an old tap
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val vehicleId = intent.getLongExtra(EXTRA_SERVICE_VEHICLE_ID, 0L).takeIf { it > 0L } ?: return
        intent.removeExtra(EXTRA_SERVICE_VEHICLE_ID)
        val container = (application as RevlogApplication).container
        lifecycleScope.launch {
            val vehicle = container.vehicles.get(vehicleId)
            if (vehicle == null || vehicle.archivedAt != null) return@launch
            container.preferences.setLastVehicleId(vehicleId)
            openServiceOf = vehicleId
        }
    }
}
