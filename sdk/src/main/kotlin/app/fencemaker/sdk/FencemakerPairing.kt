package app.fencemaker.sdk

import android.content.Context
import app.fencemaker.sdk.internal.AttemptLimiter
import app.fencemaker.sdk.internal.HttpPairingTransport
import app.fencemaker.sdk.internal.PairingTransport
import app.fencemaker.sdk.internal.PrefsAttemptStore
import app.fencemaker.sdk.internal.AttemptStore
import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

/** What the pairing-code exchange hands back. `deviceId` is server-issued and already provisioned. */
data class PairedDevice(val deviceId: String)

sealed interface PairingResult {
    data class Success(val device: PairedDevice) : PairingResult
    /** Not 4 digits; no request was made. */
    data object MalformedCode : PairingResult
    /** The server did not accept the code. */
    data class InvalidCode(val attemptsRemaining: Int) : PairingResult
    /** Too many failed attempts; try again after [retryAfterSeconds]. */
    data class LockedOut(val retryAfterSeconds: Long) : PairingResult
    data class NetworkError(val message: String) : PairingResult
    data class ServerError(val message: String) : PairingResult
}

/**
 * Pairing handshake: exchanges a short-lived pairing code (issued from the Fencemaker dashboard) for
 * a provisioned device id. The app never holds an org API key.
 *
 * The SDK submits the code and handles the server's response. No retry-with-guess: every non-success
 * is surfaced as-is. The endpoint is fixed inside the SDK.
 */
class FencemakerPairing internal constructor(
    private val transport: PairingTransport,
    private val limiter: AttemptLimiter,
) {
    constructor(context: Context) : this(
        HttpPairingTransport(),
        AttemptLimiter(PrefsAttemptStore(context.applicationContext)),
    )

    suspend fun exchange(code: String): PairingResult {
        if (!CODE_REGEX.matches(code)) return PairingResult.MalformedCode
        limiter.lockedOutForSeconds()?.let { return PairingResult.LockedOut(it) }

        val response = try {
            transport.post(code)
        } catch (e: IOException) {
            return PairingResult.NetworkError(e.message ?: "Network error")
        }

        return when (response.status) {
            201 -> parseSuccess(response.body).also { if (it is PairingResult.Success) limiter.reset() }
            400 -> {
                limiter.recordFailure()
                limiter.lockedOutForSeconds()?.let { PairingResult.LockedOut(it) }
                    ?: PairingResult.InvalidCode(limiter.attemptsRemaining())
            }
            429 -> PairingResult.LockedOut(response.retryAfterSeconds ?: AttemptLimiter.DEFAULT_LOCKOUT_SECONDS)
            else -> PairingResult.ServerError("Unexpected response (${response.status})")
        }
    }

    private fun parseSuccess(body: String): PairingResult = try {
        val deviceId = JSONObject(body).optString("deviceId")
        if (deviceId.isBlank()) {
            PairingResult.ServerError("Server returned an incomplete pairing response")
        } else {
            PairingResult.Success(PairedDevice(deviceId))
        }
    } catch (e: JSONException) {
        PairingResult.ServerError("Malformed server response")
    }

    companion object {
        const val CODE_LENGTH = 4
        private val CODE_REGEX = Regex("^\\d{$CODE_LENGTH}$")
    }
}
