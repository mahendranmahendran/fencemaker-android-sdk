package app.fencemaker.sdk

import android.content.Context
import app.fencemaker.sdk.internal.DistanceStore
import app.fencemaker.sdk.internal.PositionSample
import app.fencemaker.sdk.internal.SessionDistance
import app.fencemaker.sdk.internal.SessionSnapshot
import app.fencemaker.sdk.internal.TrackingSession
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionDistanceTest {

    private class MemDistanceStore : DistanceStore {
        override var active = false
        override var meters = 0.0
    }

    // Walks north ~1.11 km per step (0.01 deg latitude), one fix per minute.
    private fun fix(step: Int) = PositionSample(12.90 + 0.01 * step, 77.60, 60_000L * step)
    private val oneStep = SessionDistance.haversineMeters(12.90, 77.60, 12.91, 77.60)

    /**
     * Stand-in for Traccar's TrackerService: it owns a SessionDistance on its own scope and feeds it from a position
     * stream. Nothing here composes a screen or calls getStatus() while fixes arrive.
     */
    private class BackgroundSession(
        scope: TestScope,
        private val stream: MutableSharedFlow<PositionSample>,
        store: DistanceStore,
    ) : TrackingSession {
        val distance = SessionDistance(scope, store)
        override fun start() = distance.begin(stream)
        override fun stop() = distance.end()
        override suspend fun snapshot() = SessionSnapshot(true, null, emptyList(), distance.meters)
        override fun sessionDistanceMeters() = distance.meters
        override fun clearDistance() = distance.clear()
    }

    private val context = mockk<Context>().also { every { it.applicationContext } returns it }

    @Before fun setUp() = FencemakerTracker.resetForTest()
    @After fun tearDown() = FencemakerTracker.resetForTest()

    @Test
    fun `distance accrues from the stream while backgrounded and the total is complete at stop`() = runTest {
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val stream = MutableSharedFlow<PositionSample>(extraBufferCapacity = 64)
        val session = BackgroundSession(scope, stream, MemDistanceStore())
        FencemakerTracker.sessionFactory = { _, _ -> session }

        FencemakerTracker.init(context, "dev-1")
        FencemakerTracker.start()
        runCurrent()

        // "App is backgrounded / phone locked": 10 fixes arrive, and nobody polls getStatus() or reads anything.
        (0..9).forEach { stream.emit(fix(it)); runCurrent() }

        FencemakerTracker.stop()

        // 9 steps between 10 fixes; every one of them counted, none of them seen by a UI.
        assertEquals(9 * oneStep, FencemakerTracker.sessionDistanceMeters(), 1.0)
        assertEquals(9 * oneStep, FencemakerTracker.getStatus().sessionDistanceMeters, 1.0)
    }

    @Test
    fun `fixes after stop are not counted and a new start begins from zero`() = runTest {
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val stream = MutableSharedFlow<PositionSample>(extraBufferCapacity = 64)
        val session = BackgroundSession(scope, stream, MemDistanceStore())
        FencemakerTracker.sessionFactory = { _, _ -> session }
        FencemakerTracker.init(context, "dev-1")

        FencemakerTracker.start(); runCurrent()
        (0..3).forEach { stream.emit(fix(it)); runCurrent() }
        FencemakerTracker.stop()
        val first = FencemakerTracker.sessionDistanceMeters()
        assertEquals(3 * oneStep, first, 1.0)

        stream.emit(fix(4)); runCurrent()
        assertEquals(first, FencemakerTracker.sessionDistanceMeters(), 0.001)

        FencemakerTracker.start(); runCurrent()
        assertEquals(0.0, FencemakerTracker.sessionDistanceMeters(), 0.001)
    }

    @Test
    fun `resume after process restart keeps the total and does not bridge the gap`() = runTest {
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val store = MemDistanceStore()
        val before = MutableSharedFlow<PositionSample>(extraBufferCapacity = 8)
        val d1 = SessionDistance(scope, store)
        d1.begin(before); runCurrent()
        (0..2).forEach { before.emit(fix(it)); runCurrent() }
        val atKill = d1.meters
        assertEquals(2 * oneStep, atKill, 1.0)

        // Process dies (collector gone, prefs remain); new process attaches with resume.
        val after = MutableSharedFlow<PositionSample>(extraBufferCapacity = 8)
        val d2 = SessionDistance(scope, store)
        d2.begin(after, resume = true); runCurrent()
        after.emit(fix(20)); runCurrent()           // far away: first fix only seeds, no 20-step jump
        assertEquals(atKill, d2.meters, 0.001)
        after.emit(fix(21)); runCurrent()
        assertEquals(atKill + oneStep, d2.meters, 1.0)
    }

    @Test
    fun `jitter and teleports are ignored`() = runTest {
        val scope = TestScope(StandardTestDispatcher(testScheduler))
        val s = MutableSharedFlow<PositionSample>(extraBufferCapacity = 8)
        val d = SessionDistance(scope, MemDistanceStore())
        d.begin(s, resume = false); runCurrent()
        s.emit(PositionSample(12.9, 77.6, 0)); runCurrent()
        s.emit(PositionSample(12.90001, 77.6, 10_000)); runCurrent()   // ~1 m
        s.emit(PositionSample(13.9, 77.6, 11_000)); runCurrent()       // ~111 km in 1 s
        assertEquals(0.0, d.meters, 0.001)
        advanceUntilIdle()
    }
}
