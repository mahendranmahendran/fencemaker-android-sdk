package app.fencemaker.sdk.internal

import android.content.Context
import android.location.LocationManager
import android.util.Log
import androidx.core.location.LocationManagerCompat
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import org.traccar.client.Config
import org.traccar.client.sharedTracker
import org.traccar.client.startTracking

/** One tracking session for a single provisioned device. */
internal interface TrackingSession {
    fun start()
    fun stop()
    suspend fun snapshot(): SessionSnapshot
    /** Distance accumulated by the SDK for the current (or just-ended) start()->stop() session. */
    fun sessionDistanceMeters(): Double = 0.0
    /** Forgets the accumulated distance (device reset / org switch). */
    fun clearDistance() {}
    /** Invoked when an asynchronous start() fails (e.g. permission denied) so the caller can allow a retry. */
    var onStartFailed: (() -> Unit)?
        get() = null
        set(_) {}
}

private const val TAG = "FencemakerTracker"

/**
 * Wraps org.traccar:traccar-client-sdk. The foreground service, its persistent
 * notification and the permission prompts are owned by that library's `TrackerService`;
 * this class only drives it.
 */
internal class TraccarTrackingSession(
    private val context: Context,
    private val deviceId: String,
) : TrackingSession {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var startJob: Job? = null
    override var onStartFailed: (() -> Unit)? = null
    private val distance = SessionDistance(scope, PrefsDistanceStore(context, deviceId))

    // Same stream getStatus().lastPosition is read from, but only fixes accepted while the tracker is enabled.
    private fun positions(tracker: org.traccar.client.Tracker): Flow<PositionSample> = tracker.state
        .filter { it.enabled }
        .mapNotNull { st ->
            st.lastAcceptedLocation?.let {
                val lat = it.latitude
                val lon = it.longitude
                if (lat != null && lon != null) PositionSample(lat, lon, it.time) else null
            }
        }

    // Config uses the library's defaults — no interval or transmission overrides (server-side, by plan).
    private val config = Config(serverUrl = FencemakerConfig.SERVER_URL, deviceId = deviceId)

    init {
        // After a process restart the Traccar foreground service may still be running: re-attach the distance
        // collector now rather than waiting for the host app to call start().
        if (distance.isActive) scope.launch {
            try {
                val tracker = sharedTracker(config)
                if (tracker.state.value.enabled) distance.begin(positions(tracker), resume = true) else distance.end()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "distance resume failed: ${e.message}")
            }
        }
    }

    @Synchronized
    override fun start() {
        // A fresh session must not show the previous one's total while the start (e.g. permission prompt) is pending.
        if (!distance.isActive) distance.clear()
        startJob?.cancel()
        startJob = scope.launch {
            try {
                val shared = sharedTracker(config)
                // The Traccar tracker is a process-wide singleton: after a re-pair it may still hold the old config.
                val tracker = if (shared.config.deviceId == deviceId) shared else shared.updateConfig(config)
                tracker.startTracking(context)
                // Collected here in the SDK, not in any UI: it keeps running while the app is backgrounded or locked.
                distance.begin(positions(tracker))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "start failed: ${e.message}")
                // Without this the caller keeps believing it is started and every retry is a no-op.
                onStartFailed?.invoke()
            }
        }
    }

    @Synchronized
    override fun stop() {
        // A start still waiting on the permission prompt must not fire after this stop.
        startJob?.cancel()
        startJob = null
        distance.end()
        scope.launch {
            try {
                sharedTracker()?.stop()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "stop failed: ${e.message}")
            }
        }
    }

    override fun sessionDistanceMeters() = distance.meters

    override fun clearDistance() = distance.clear()

    private fun isSystemLocationEnabled(): Boolean = try {
        context.getSystemService(Context.LOCATION_SERVICE)
            ?.let { LocationManagerCompat.isLocationEnabled(it as LocationManager) } ?: true
    } catch (e: Exception) {
        true // unknown: don't raise a false warning
    }

    override suspend fun snapshot(): SessionSnapshot {
        val tracker = sharedTracker(config)
        val state = tracker.state.value
        val last = state.lastAcceptedLocation
        return SessionSnapshot(
            enabled = state.enabled,
            lastPosition = last?.let {
                val lat = it.latitude
                val lon = it.longitude
                if (lat != null && lon != null) PositionSample(lat, lon, it.time) else null
            },
            logs = tracker.getLogs().map { LogLine(it.time, it.message) },
            distanceMeters = distance.meters,
            locationOff = !isSystemLocationEnabled(),
        )
    }
}
