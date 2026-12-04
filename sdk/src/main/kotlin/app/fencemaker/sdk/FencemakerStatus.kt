package app.fencemaker.sdk

import java.time.Instant

/**
 * Pollable snapshot of the tracker, reshaped from the underlying Traccar SDK's own state and logs.
 * There is deliberately no listener/callback: host apps call [FencemakerTracker.getStatus] whenever
 * they want to render it (screen resume, a short timer).
 */
data class FencemakerStatus(
    val tracking: Boolean,
    val lastPositionAt: Instant?,
    val lastError: String?,
    /**
     * Last accepted fix, so host apps can use the position without opening a second location stream.
     * May change before the first published release.
     */
    val lastPosition: FencemakerPosition? = null,
    /**
     * Distance in metres accumulated by the SDK itself over the current start()->stop() session (or the one that
     * just ended). Driven by the position stream inside the SDK, so it is complete even if the host app was
     * backgrounded or the screen locked for the whole session.
     */
    val sessionDistanceMeters: Double = 0.0,
    /**
     * True while tracking is on but the device's system-wide Location switch is off. Android delivers no fixes to
     * any app in that state, so nothing is recorded (distance stays 0) however the permissions are set.
     */
    val locationOff: Boolean = false,
) {
    /** True when [lastError] came from a missing/revoked location permission. */
    val permissionNeeded: Boolean get() = lastError?.startsWith(PERMISSION_ERROR_PREFIX) == true

    companion object {
        internal const val PERMISSION_ERROR_PREFIX = "Location permission"
        val IDLE = FencemakerStatus(tracking = false, lastPositionAt = null, lastError = null)
    }
}

data class FencemakerPosition(val latitude: Double, val longitude: Double, val at: Instant)
