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
import de.revlog.app.ui.navigation.RevlogNavHost
import de.revlog.app.ui.theme.RevlogTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** A vehicle whose Service tab a tapped reminder notification asks to show; null once shown. */
    private var openServiceOf by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Dark only: light system bar icons regardless of the system setting
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleReminder(intent)
        setContent {
            RevlogTheme {
                RevlogNavHost(openServiceOf = openServiceOf, onServiceShow = { openServiceOf = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleReminder(intent)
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
