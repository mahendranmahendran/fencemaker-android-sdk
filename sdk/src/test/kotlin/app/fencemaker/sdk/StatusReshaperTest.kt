package app.fencemaker.sdk

import app.fencemaker.sdk.internal.LogLine
import app.fencemaker.sdk.internal.PositionSample
import app.fencemaker.sdk.internal.SessionSnapshot
import app.fencemaker.sdk.internal.StatusReshaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusReshaperTest {
    private val fix = PositionSample(12.9, 77.6, 5_000L)

    @Test
    fun `tracking with a recent fix and no errors`() {
        val s = StatusReshaper.reshape(SessionSnapshot(true, fix, listOf(LogLine(1, "Service created"))))
        assertTrue(s.tracking)
        assertEquals(5_000L, s.lastPositionAt!!.toEpochMilli())
        assertNull(s.lastError)
        assertFalse(s.permissionNeeded)
    }

    @Test
    fun `stopped hides any lingering error`() {
        val s = StatusReshaper.reshape(SessionSnapshot(false, fix, listOf(LogLine(9, "Offline, waiting for network"))))
        assertFalse(s.tracking)
        assertNull(s.lastError)
    }

    @Test
    fun `system location off is reported only while tracking`() {
        assertTrue(StatusReshaper.reshape(SessionSnapshot(true, null, emptyList(), locationOff = true)).locationOff)
        assertFalse(StatusReshaper.reshape(SessionSnapshot(false, null, emptyList(), locationOff = true)).locationOff)
        assertFalse(StatusReshaper.reshape(SessionSnapshot(true, null, emptyList())).locationOff)
    }

    @Test
    fun `permission revoked mid-session surfaces as permission needed`() {
        val logs = listOf(LogLine(1, "Location updates started"), LogLine(10, "Location permission missing: ACCESS_FINE_LOCATION"))
        val s = StatusReshaper.reshape(SessionSnapshot(true, fix, logs))
        assertTrue(s.tracking)
        assertTrue(s.permissionNeeded)
        assertEquals("Location permission missing: ACCESS_FINE_LOCATION", s.lastError)
    }

    @Test
    fun `network error is reported until network restored`() {
        val offline = listOf(LogLine(1, "Location updates started"), LogLine(10, "Offline, waiting for network"))
        assertEquals("Offline, waiting for network", StatusReshaper.reshape(SessionSnapshot(true, fix, offline)).lastError)

        val restored = offline + LogLine(20, "Network restored")
        assertNull(StatusReshaper.reshape(SessionSnapshot(true, fix, restored)).lastError)
    }

    @Test
    fun `unsorted logs are handled newest-first and no position gives null instants`() {
        val logs = listOf(LogLine(20, "Network restored"), LogLine(10, "Offline, waiting for network"))
        val s = StatusReshaper.reshape(SessionSnapshot(true, null, logs))
        assertNull(s.lastError)
        assertNull(s.lastPositionAt)
        assertNull(s.lastPosition)
    }
}
