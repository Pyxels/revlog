package de.revlog.app.parking

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.Duration
import java.time.Instant

/** A location fix with its accuracy. [at] is when it was taken. */
data class LocationFix(
    val lat: Double,
    val lon: Double,
    val accuracyMetres: Double,
    val at: Instant,
)

/** What watching the location tells. */
sealed interface FixEvent {
    data class Found(
        val fix: LocationFix,
    ) : FixEvent

    /** Precise location is not allowed (any more). */
    data object NotAllowed : FixEvent

    /** Location is switched off, or the device has no GPS. */
    data object Off : FixEvent
}

/** How long "I parked here" keeps improving its fix at most. */
val FIX_LISTEN_LIMIT: Duration = Duration.ofMinutes(5)

private const val FIX_INTERVAL_MILLIS = 1_000L

/** The more accurate of the [best] fix so far and a [new] one; the newer one on a tie. */
fun betterFix(
    best: LocationFix?,
    new: LocationFix,
): LocationFix = if (best == null || new.accuracyMetres <= best.accuracyMetres) new else best

/**
 * Location fixes from the platform [LocationManager] (no Google Play Services): GPS, plus the platform's fused
 * provider where the device has one. Only while the app is in use; there is no background location.
 */
class LocationFixer(
    private val context: Context,
) {
    private val manager = context.getSystemService(LocationManager::class.java)

    /**
     * Every fresh fix with an accuracy (none the device had before, which may be from up the road) until collecting
     * stops. [FixEvent.NotAllowed] or [FixEvent.Off] end it.
     */
    fun watch(): Flow<FixEvent> =
        callbackFlow {
            val granted =
                context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            val providers =
                listOf(LocationManager.GPS_PROVIDER, LocationManager.FUSED_PROVIDER).filter {
                    manager.hasProvider(it) && manager.isProviderEnabled(it)
                }
            val failure =
                when {
                    !granted -> FixEvent.NotAllowed
                    !manager.isLocationEnabled || LocationManager.GPS_PROVIDER !in providers -> FixEvent.Off
                    else -> null
                }
            if (failure != null) {
                trySend(failure)
                close()
                return@callbackFlow
            }
            val listener =
                object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (location.hasAccuracy()) trySend(FixEvent.Found(location.toFix()))
                    }

                    override fun onProviderDisabled(provider: String) {
                        if (provider == LocationManager.GPS_PROVIDER) {
                            trySend(FixEvent.Off)
                            close()
                        }
                    }
                }
            try {
                providers.forEach {
                    manager.requestLocationUpdates(it, FIX_INTERVAL_MILLIS, 0f, listener, Looper.getMainLooper())
                }
            } catch (_: SecurityException) {
                trySend(FixEvent.NotAllowed)
                close()
            }
            awaitClose { manager.removeUpdates(listener) }
        }
}

/** Measured on the monotonic clock, so a wrong fix time cannot make an old fix look new. */
private fun Location.age(): Duration =
    Duration.ofNanos((SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos).coerceAtLeast(0))

private fun Location.toFix() =
    LocationFix(
        lat = latitude,
        lon = longitude,
        accuracyMetres = accuracy.toDouble(),
        at = Instant.now().minus(age()),
    )
