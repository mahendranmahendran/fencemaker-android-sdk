package app.fencemaker.sdk.internal

import android.content.Context
import androidx.core.content.edit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Survives process death so a resumed session keeps its running total. */
internal interface DistanceStore {
    var active: Boolean
    var meters: Double
}

internal class PrefsDistanceStore(context: Context, deviceId: String) : DistanceStore {
    private val prefs = context.getSharedPreferences("fencemaker-sdk-distance", Context.MODE_PRIVATE)
    private val key = deviceId
    override var active: Boolean
        get() = prefs.getBoolean("$key.active", false)
        set(v) = prefs.edit { putBoolean("$key.active", v) }
    override var meters: Double
        get() = Double.fromBits(prefs.getLong("$key.meters", 0.0.toRawBits()))
        set(v) = prefs.edit { putLong("$key.meters", v.toRawBits()) }
}

/**
 * Accumulates distance for one start()->stop() session, driven directly by the position stream (the same
 * stream [FencemakerStatus.lastPosition] is read from). It runs on the SDK's own process-scoped [scope],
 * so it neither knows about nor depends on any screen, composition, or polling by the host app.
 */
internal class SessionDistance(
    private val scope: CoroutineScope,
    private val store: DistanceStore,
) {
    private val lock = Any()
    private var job: Job? = null
    private var prev: PositionSample? = null

    val meters: Double get() = synchronized(lock) { store.meters }

    /**
     * Begins collecting [positions]. A fresh session zeroes the total; [resume] keeps the persisted one (the
     * service outlived the process, e.g. an OS kill). Either way the first fix after (re)attach only seeds the
     * next step, so a gap is never bridged with a straight line.
     */
    fun begin(positions: Flow<PositionSample>, resume: Boolean = store.active) {
        synchronized(lock) {
            job?.cancel()
            prev = null
            if (!(resume && store.active)) store.meters = 0.0
            store.active = true
            job = scope.launch { positions.collect(::onFix) }
        }
    }

    /** Stops collecting; the final total stays readable until the next [begin] or [clear]. */
    fun end() {
        synchronized(lock) {
            job?.cancel()
            job = null
            prev = null
            store.active = false
        }
    }

    fun clear() {
        end()
        synchronized(lock) { store.meters = 0.0 }
    }

    val isActive: Boolean get() = synchronized(lock) { store.active }

    private fun onFix(fix: PositionSample) {
        synchronized(lock) {
            val p = prev
            prev = fix
            if (p == null || fix.timeMs <= p.timeMs) return
            val d = haversineMeters(p.latitude, p.longitude, fix.latitude, fix.longitude)
            val seconds = (fix.timeMs - p.timeMs) / 1000.0
            // Ignore GPS jitter, and teleports (> ~250 km/h) that would inflate the total.
            if (d < MIN_STEP_METERS || d / seconds > MAX_SPEED_MPS) return
            store.meters += d
        }
    }

    companion object {
        const val MIN_STEP_METERS = 5.0
        const val MAX_SPEED_MPS = 70.0

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
            return 2 * r * atan2(sqrt(a), sqrt(1 - a))
        }
    }
}
