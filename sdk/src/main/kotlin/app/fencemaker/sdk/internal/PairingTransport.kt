package app.fencemaker.sdk.internal

import android.content.Context
import androidx.core.content.edit
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class RawResponse(val status: Int, val body: String = "", val retryAfterSeconds: Long? = null)

internal interface PairingTransport {
    /** @throws IOException on any network failure */
    suspend fun post(code: String): RawResponse
}

internal class HttpPairingTransport(
    private val baseUrl: String = FencemakerConfig.PAIRING_BASE_URL,
) : PairingTransport {
    override suspend fun post(code: String): RawResponse = withContext(Dispatchers.IO) {
        val conn = URL(baseUrl + FencemakerConfig.PAIRING_PATH).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            // The app never holds an org API key; do not add one to this request.
            conn.outputStream.use { it.write(JSONObject().put("code", code).toString().toByteArray()) }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            RawResponse(
                status = status,
                body = stream?.bufferedReader()?.use { it.readText() }.orEmpty(),
                retryAfterSeconds = conn.getHeaderField("Retry-After")?.toLongOrNull(),
            )
        } finally {
            conn.disconnect()
        }
    }
}

/** Persisted wrong-attempt counter so a lockout survives app restarts. */
internal interface AttemptStore {
    var failures: Int
    var lockedUntilMs: Long
}

internal class PrefsAttemptStore(context: Context) : AttemptStore {
    private val prefs = context.getSharedPreferences("fencemaker-pairing", Context.MODE_PRIVATE)
    override var failures: Int
        get() = prefs.getInt("failures", 0)
        set(v) = prefs.edit { putInt("failures", v) }
    override var lockedUntilMs: Long
        get() = prefs.getLong("locked_until", 0L)
        set(v) = prefs.edit { putLong("locked_until", v) }
}

/**
 * Client-side mirror of the server's lockout policy: locks out after repeated failed attempts; see
 * server-side config. Defense in depth only; the server remains the authority.
 */
internal class AttemptLimiter(
    private val store: AttemptStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxFailures: Int = MAX_FAILURES,
    private val lockoutSeconds: Long = DEFAULT_LOCKOUT_SECONDS,
) {
    fun lockedOutForSeconds(): Long? {
        val remainingMs = store.lockedUntilMs - clock()
        if (remainingMs > 0) return (remainingMs + 999) / 1000
        if (store.lockedUntilMs != 0L) { // lockout elapsed: start fresh
            store.lockedUntilMs = 0
            store.failures = 0
        }
        return null
    }

    fun recordFailure() {
        store.failures += 1
        if (store.failures >= maxFailures) store.lockedUntilMs = clock() + lockoutSeconds * 1000
    }

    fun attemptsRemaining(): Int = (maxFailures - store.failures).coerceAtLeast(0)

    fun reset() {
        store.failures = 0
        store.lockedUntilMs = 0
    }

    companion object {
        const val MAX_FAILURES = 5
        const val DEFAULT_LOCKOUT_SECONDS = 15 * 60L
    }
}
