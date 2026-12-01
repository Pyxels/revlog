package de.revlog.app.ride

import java.time.Duration
import java.time.Instant

/** Auto-pause after standing still (below [MOVING_SPEED_MPS]) for this long. */
val AUTO_PAUSE_AFTER: Duration = Duration.ofSeconds(5)

/** Resume from auto-pause at this speed; higher than [MOVING_SPEED_MPS] so GPS jitter does not resume. */
const val AUTO_RESUME_SPEED_MPS = 2.0

/**
 * Auto-pause decision of a running recording, fed with every fix. Pauses once the speed stayed below
 * [MOVING_SPEED_MPS] for [AUTO_PAUSE_AFTER], resumes at the first fix of at least [AUTO_RESUME_SPEED_MPS]. A fix
 * without speed leaves the state unchanged. Use a fresh instance after a manual pause.
 */
class AutoPause {
    var paused: Boolean = false
        private set

    private var stillSince: Instant? = null

    /** Feeds a fix and returns whether the recording is auto-paused after it. */
    fun update(
        time: Instant,
        speedMps: Double?,
    ): Boolean {
        if (speedMps == null) return paused
        if (paused) {
            if (speedMps >= AUTO_RESUME_SPEED_MPS) {
                paused = false
                stillSince = null
            }
        } else if (speedMps < MOVING_SPEED_MPS) {
            val since = stillSince ?: time.also { stillSince = it }
            paused = Duration.between(since, time) >= AUTO_PAUSE_AFTER
        } else {
            stillSince = null
        }
        return paused
    }
}
