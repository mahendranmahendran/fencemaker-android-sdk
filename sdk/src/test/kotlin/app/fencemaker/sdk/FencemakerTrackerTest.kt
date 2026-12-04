package app.fencemaker.sdk

import android.content.Context
import app.fencemaker.sdk.internal.FencemakerConfig
import app.fencemaker.sdk.internal.LogLine
import app.fencemaker.sdk.internal.PositionSample
import app.fencemaker.sdk.internal.SessionSnapshot
import app.fencemaker.sdk.internal.TrackingSession
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class FencemakerTrackerTest {

    private class FakeSession : TrackingSession {
        var starts = 0
        var stops = 0
        override fun start() { starts++ }
        override fun stop() { stops++ }
        var snap = SessionSnapshot(enabled = false, lastPosition = null, logs = emptyList())
        override suspend fun snapshot() = snap
        override var onStartFailed: (() -> Unit)? = null
    }

    private val context = mockk<Context>().also { every { it.applicationContext } returns it }
    private val sessions = mutableListOf<FakeSession>()

    @Before
    fun setUp() {
        FencemakerTracker.resetForTest()
        FencemakerTracker.sessionFactory = { _, _ -> FakeSession().also(sessions::add) }
    }

    @After
    fun tearDown() = FencemakerTracker.resetForTest()

    @Test
    fun `double init with same id creates one session`() {
        FencemakerTracker.init(context, "dev-1")
        FencemakerTracker.init(context, "dev-1")
        assertEquals(1, sessions.size)
    }

    @Test
    fun `double init with a different id is rejected`() {
        FencemakerTracker.init(context, "dev-1")
        assertThrows(IllegalStateException::class.java) { FencemakerTracker.init(context, "dev-2") }
        assertEquals(1, sessions.size)
    }

    @Test
    fun `a failed async start allows start to be retried`() {
        FencemakerTracker.init(context, "dev-1")
        val s = sessions.single()
        FencemakerTracker.start()
        FencemakerTracker.start() // still pending: no-op
        assertEquals(1, s.starts)
        s.onStartFailed!!.invoke() // e.g. permission denied
        FencemakerTracker.start()
        assertEquals(2, s.starts)
    }

    @Test
    fun `blank deviceId is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { FencemakerTracker.init(context, " ") }
    }

    @Test
    fun `start before init throws`() {
        assertThrows(IllegalStateException::class.java) { FencemakerTracker.start() }
    }

    @Test
    fun `stop before init is a no-op, stop after init is forwarded even if never started in this process`() {
        FencemakerTracker.stop() // before init: nothing to stop
        FencemakerTracker.init(context, "dev-1")
        // After a process restart the foreground service may still be running while this object is fresh.
        FencemakerTracker.stop()
        assertEquals(1, sessions.single().stops)
    }

    @Test
    fun `start then stop drives the session once each, and repeats are ignored`() {
        FencemakerTracker.init(context, "dev-1")
        FencemakerTracker.start()
        FencemakerTracker.start()
        FencemakerTracker.stop()
        FencemakerTracker.stop()
        val s = sessions.single()
        assertEquals(1, s.starts)
        assertEquals(2, s.stops) // stop is idempotent underneath, so repeats are forwarded
    }

    @Test
    fun `start after stop restarts the session`() {
        FencemakerTracker.init(context, "dev-1")
        FencemakerTracker.start()
        FencemakerTracker.stop()
        FencemakerTracker.start()
        assertEquals(2, sessions.single().starts)
    }

    @Test
    fun `reset stops tracking and allows init with a different device`() {
        FencemakerTracker.init(context, "dev-1")
        FencemakerTracker.start()
        FencemakerTracker.reset()
        assertEquals(1, sessions[0].stops)
        FencemakerTracker.init(context, "dev-2")
        assertEquals(2, sessions.size)
        FencemakerTracker.start()
        assertEquals(1, sessions[1].starts)
    }

    @Test
    fun `getStatus before init is idle`() = runTest {
        assertEquals(FencemakerStatus.IDLE, FencemakerTracker.getStatus())
    }

    @Test
    fun `getStatus reflects tracking, then stopped`() = runTest {
        FencemakerTracker.init(context, "dev-1")
        val s = sessions.single()
        s.snap = SessionSnapshot(true, PositionSample(1.0, 2.0, 1_000L), listOf(LogLine(900, "Location updates started")))
        val tracking = FencemakerTracker.getStatus()
        assertTrue(tracking.tracking)
        assertEquals(1_000L, tracking.lastPositionAt!!.toEpochMilli())
        assertNull(tracking.lastError)

        s.snap = SessionSnapshot(false, PositionSample(1.0, 2.0, 1_000L), emptyList())
        assertFalse(FencemakerTracker.getStatus().tracking)
    }

    @Test
    fun `fixed server url must not change`() {
        // Deliberate tripwire: changing the endpoint must be a conscious edit to this test too.
        assertEquals("http://138.201.95.192:5055", FencemakerConfig.SERVER_URL)
    }
}
