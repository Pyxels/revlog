package de.revlog.app.parking

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant
import kotlin.coroutines.resume

/** A fix that is good enough for a parked spot. [at] is when it was taken. */
data class LocationFix(
    val lat: Double,
    val lon: Double,
    val accuracyMetres: Double,
    val at: Instant,
)

/** How asking for one fix ended. */
sealed interface FixResult {
    data class Found(
        val fix: LocationFix,
    ) : FixResult

    /** Precise location is not allowed (any more). */
    data object NotAllowed : FixResult

    /** Location is switched off, or the device has no GPS. */
    data object Off : FixResult

    /** No fix within [FIX_ACCURACY_METRES] came within [FIX_TIMEOUT]. */
    data object TimedOut : FixResult
}

/** A fix must be at least this accurate, the limit ride tracks use too. */
const val FIX_ACCURACY_METRES = 30f

/** How long to wait for an accurate fix. */
val FIX_TIMEOUT: Duration = Duration.ofSeconds(60)

/** A recent fix the device already has is taken when it is at most this old. */
private val RECENT_FIX: Duration = Duration.ofSeconds(30)

private const val FIX_INTERVAL_MILLIS = 1_000L

/**
 * One location fix from the platform [LocationManager] (no Google Play Services): GPS, plus the platform's fused
 * provider where the device has one. Only while the app is in use; there is no background location.
 */
class LocationFixer(
    private val context: Context,
) {
    private val manager = context.getSystemService(LocationManager::class.java)

    /**
     * The first fix within [FIX_ACCURACY_METRES]: a recent one the device already has, else the first fresh one
     * within [FIX_TIMEOUT]. Cancelling stops listening.
     */
    suspend fun fix(): FixResult {
        val granted =
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!granted) return FixResult.NotAllowed
        val providers =
            listOf(LocationManager.GPS_PROVIDER, LocationManager.FUSED_PROVIDER).filter {
                manager.hasProvider(it) && manager.isProviderEnabled(it)
            }
        if (!manager.isLocationEnabled || LocationManager.GPS_PROVIDER !in providers) return FixResult.Off
        return try {
            providers
                .mapNotNull { manager.getLastKnownLocation(it) }
                .filter { it.isAccurate() && it.age() <= RECENT_FIX }
                .minByOrNull { it.age() }
                ?.let { FixResult.Found(it.toFix()) }
                ?: withTimeoutOrNull(FIX_TIMEOUT.toMillis()) {
                    listen(providers)?.let { FixResult.Found(it.toFix()) } ?: FixResult.Off
                }
                ?: FixResult.TimedOut
        } catch (_: SecurityException) {
            FixResult.NotAllowed
        }
    }

    /** The first accurate fix, or null once GPS is switched off while waiting. */
    private suspend fun listen(providers: List<String>): Location? =
        suspendCancellableCoroutine { continuation ->
            val listener =
                object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (location.isAccurate()) finish(location)
                    }

                    override fun onProviderDisabled(provider: String) {
                        if (provider == LocationManager.GPS_PROVIDER) finish(null)
                    }

                    private fun finish(location: Location?) {
                        if (!continuation.isActive) return
                        manager.removeUpdates(this)
                        continuation.resume(location)
                    }
                }
            continuation.invokeOnCancellation { manager.removeUpdates(listener) }
            try {
                providers.forEach {
                    manager.requestLocationUpdates(it, FIX_INTERVAL_MILLIS, 0f, listener, Looper.getMainLooper())
                }
            } catch (e: SecurityException) {
                manager.removeUpdates(listener)
                throw e
            }
        }
}

private fun Location.isAccurate() = hasAccuracy() && accuracy <= FIX_ACCURACY_METRES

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
