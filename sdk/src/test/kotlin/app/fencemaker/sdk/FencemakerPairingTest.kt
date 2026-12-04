package app.fencemaker.sdk

import app.fencemaker.sdk.internal.AttemptLimiter
import app.fencemaker.sdk.internal.AttemptStore
import app.fencemaker.sdk.internal.PairingTransport
import app.fencemaker.sdk.internal.RawResponse
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FencemakerPairingTest {

    private class MemStore : AttemptStore {
        override var failures = 0
        override var lockedUntilMs = 0L
    }

    private class FakeTransport(var response: () -> RawResponse) : PairingTransport {
        val codes = mutableListOf<String>()
        override suspend fun post(code: String): RawResponse { codes += code; return response() }
    }

    private var now = 1_000_000L
    private val store = MemStore()
    private val transport = FakeTransport { RawResponse(400) }
    private val pairing = FencemakerPairing(transport, AttemptLimiter(store, clock = { now }))

    private val okBody = """{"deviceId":"fm-a7x29d"}"""

    @Test
    fun `valid code returns the server-issued device verbatim`() = runTest {
        transport.response = { RawResponse(201, okBody) }
        val r = pairing.exchange("1234") as PairingResult.Success
        assertEquals(PairedDevice("fm-a7x29d"), r.device)
    }

    @Test
    fun `response without a deviceId is rejected, never invented client-side`() = runTest {
        transport.response = { RawResponse(201, "{}") }
        assertTrue(pairing.exchange("1234") is PairingResult.ServerError)
    }

    @Test
    fun `200 is not the success status`() = runTest {
        transport.response = { RawResponse(200, okBody) }
        assertTrue(pairing.exchange("1234") is PairingResult.ServerError)
    }

    @Test
    fun `transport receives only the pairing code`() = runTest {
        transport.response = { RawResponse(201, okBody) }
        pairing.exchange("1234")
        assertEquals(listOf("1234"), transport.codes)
    }

    @Test
    fun `malformed codes never reach the network`() = runTest {
        for (bad in listOf("", "123", "12345", "12a4", " 1234", "123456")) {
            assertEquals(PairingResult.MalformedCode, pairing.exchange(bad))
        }
        assertTrue(transport.codes.isEmpty())
    }

    @Test
    fun `410 and 423 are no longer special-cased`() = runTest {
        transport.response = { RawResponse(410) }
        assertTrue(pairing.exchange("1234") is PairingResult.ServerError)
        transport.response = { RawResponse(423) }
        assertTrue(pairing.exchange("1234") is PairingResult.ServerError)
    }

    @Test
    fun `invalid code reports remaining attempts`() = runTest {
        assertEquals(PairingResult.InvalidCode(4), pairing.exchange("1234"))
        assertEquals(PairingResult.InvalidCode(3), pairing.exchange("1234"))
    }

    @Test
    fun `network failure`() = runTest {
        transport.response = { throw IOException("unreachable") }
        assertEquals(PairingResult.NetworkError("unreachable"), pairing.exchange("1234"))
    }

    @Test
    fun `repeated wrong attempts lock out and block further requests until the lockout elapses`() = runTest {
        repeat(4) { assertTrue(pairing.exchange("1234") is PairingResult.InvalidCode) }
        val locked = pairing.exchange("1234") as PairingResult.LockedOut
        assertEquals(AttemptLimiter.DEFAULT_LOCKOUT_SECONDS, locked.retryAfterSeconds)
        val callsBefore = transport.codes.size

        assertTrue(pairing.exchange("4321") is PairingResult.LockedOut)
        assertEquals(callsBefore, transport.codes.size) // no request while locked out

        now += AttemptLimiter.DEFAULT_LOCKOUT_SECONDS * 1000 + 1
        transport.response = { RawResponse(201, okBody) }
        assertTrue(pairing.exchange("1234") is PairingResult.Success)
    }

    @Test
    fun `server lockout honours Retry-After`() = runTest {
        transport.response = { RawResponse(429, retryAfterSeconds = 42) }
        assertEquals(PairingResult.LockedOut(42), pairing.exchange("1234"))
    }

    @Test
    fun `success clears the failure count`() = runTest {
        pairing.exchange("1234")
        transport.response = { RawResponse(201, okBody) }
        pairing.exchange("1234")
        assertEquals(0, store.failures)
    }

    @Test
    fun `unexpected status is a server error`() = runTest {
        transport.response = { RawResponse(500) }
        assertTrue(pairing.exchange("1234") is PairingResult.ServerError)
    }
}
