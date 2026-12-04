package app.fencemaker.sdk

import android.content.Context
import app.fencemaker.sdk.internal.StatusReshaper
import app.fencemaker.sdk.internal.TraccarTrackingSession
import app.fencemaker.sdk.internal.TrackingSession

object FencemakerTracker {

    private val lock = Any()
    private var deviceId: String? = null
    private var session: TrackingSession? = null
    private var started = false

    // Seam for unit tests; production always builds the Traccar-backed session.
    internal var sessionFactory: (Context, String) -> TrackingSession = ::TraccarTrackingSession

    /**
     * One-time setup, typically from `Application.onCreate()`.
     *
     * [deviceId] must exactly match an id already issued by the device provisioning endpoint;
     * the backend rejects anything else.
     * Calling again with the same id is a no-op.
     *
     * @throws IllegalArgumentException if [deviceId] is blank
     * @throws IllegalStateException if already initialised with a different id
     */
    fun init(context: Context, deviceId: String) {
        require(deviceId.isNotBlank()) { "deviceId must not be blank" }
        synchronized(lock) {
            val current = this.deviceId
            if (current != null) {
                check(current == deviceId) { "FencemakerTracker is already initialised with a different deviceId" }
                return
            }
            session = sessionFactory(context.applicationContext, deviceId).also { sess ->
                sess.onStartFailed = { synchronized(lock) { if (session === sess) started = false } }
            }
            this.deviceId = deviceId
        }
    }

    /**
     * Begins tracking inside a foreground service with its own persistent notification.
     * Calling while already started is a no-op.
     *
     * @throws IllegalStateException if [init] has not been called
     */
    fun start() {
        synchronized(lock) {
            val s = checkNotNull(session) { "FencemakerTracker.init() must be called before start()" }
            if (started) return
            started = true
            s.start()
        }
    }

    /**
     * Tears down the foreground service and its notification. Always forwarded to the session once
     * initialised (idempotent underneath): after a process restart the foreground service can still be
     * running while this object's in-memory [start] flag is fresh, and a Stop tap must still stop it.
     */
    fun stop() {
        synchronized(lock) {
            val s = session ?: return
            started = false
            s.stop()
        }
    }

    /**
     * Pollable status, reshaped from Traccar's state and logs. No listener: call on resume or a timer.
     * Suspends because the underlying `getLogs()` does. Before [init] returns [FencemakerStatus.IDLE].
     */
    suspend fun getStatus(): FencemakerStatus {
        val s = synchronized(lock) { session } ?: return FencemakerStatus.IDLE
        return StatusReshaper.reshape(s.snapshot())
    }

    /**
     * Distance in metres the SDK has accumulated for the current (or just-ended) start()->stop() session.
     * Synchronous and cheap; the same value [getStatus] reports as [FencemakerStatus.sessionDistanceMeters].
     * Zero before [init].
     */
    fun sessionDistanceMeters(): Double = synchronized(lock) { session?.sessionDistanceMeters() ?: 0.0 }

    /**
     * Stops tracking, clears the session distance and forgets the current device so [init] can be called
     * with a different id. Use it when re-pairing: only one device id can be active at a time.
     */
    fun reset() {
        synchronized(lock) {
            session?.stop()
            session?.clearDistance()
            session = null
            deviceId = null
            started = false
        }
    }

    internal fun resetForTest() {
        synchronized(lock) {
            deviceId = null
            session = null
            started = false
            sessionFactory = ::TraccarTrackingSession
        }
    }
}
