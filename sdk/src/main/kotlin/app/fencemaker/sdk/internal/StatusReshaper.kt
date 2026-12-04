package app.fencemaker.sdk.internal

import app.fencemaker.sdk.FencemakerPosition
import app.fencemaker.sdk.FencemakerStatus
import java.time.Instant

internal data class LogLine(val timeMs: Long, val message: String)
internal data class PositionSample(val latitude: Double, val longitude: Double, val timeMs: Long)

/** What the Traccar session reports; plain data so the reshape below is unit-testable without Traccar. */
internal data class SessionSnapshot(
    val enabled: Boolean,
    val lastPosition: PositionSample?,
    val logs: List<LogLine>,
    val distanceMeters: Double = 0.0,
    /** The device's system Location switch is off. */
    val locationOff: Boolean = false,
)

/**
 * Thin reshape of Traccar's `getLogs()` + state into [FencemakerStatus].
 *
 * Log strings below are Traccar 1.1.3's own (found in the library's classes). They are not a
 * documented contract, so re-check them on every Traccar version bump.
 */
internal object StatusReshaper {

    private val ERROR_PREFIXES = listOf(
        "Location permission missing",
        "Service start blocked",
        "Offline, waiting for network",
    )
    private val RECOVERY_PREFIXES = listOf("Network restored", "Location updates started")

    fun reshape(snapshot: SessionSnapshot): FencemakerStatus {
        val newestFirst = snapshot.logs.sortedByDescending { it.timeMs }
        val lastError = newestFirst
            .firstOrNull { l -> ERROR_PREFIXES.any { l.message.startsWith(it) } }
            ?.takeIf { err ->
                // An error is stale once a later log entry shows the condition cleared.
                newestFirst.none { r -> r.timeMs > err.timeMs && RECOVERY_PREFIXES.any { r.message.startsWith(it) } }
            }
            ?.message
        val pos = snapshot.lastPosition
        return FencemakerStatus(
            tracking = snapshot.enabled,
            lastPositionAt = pos?.let { Instant.ofEpochMilli(it.timeMs) },
            // A stopped tracker has nothing to report as an error.
            lastError = if (snapshot.enabled) lastError else null,
            lastPosition = pos?.let { FencemakerPosition(it.latitude, it.longitude, Instant.ofEpochMilli(it.timeMs)) },
            sessionDistanceMeters = snapshot.distanceMeters,
            locationOff = snapshot.enabled && snapshot.locationOff,
        )
    }
}
