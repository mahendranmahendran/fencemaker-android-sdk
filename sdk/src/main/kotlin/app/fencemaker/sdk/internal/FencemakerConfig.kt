package app.fencemaker.sdk.internal

/**
 * Fixed transport target for the SDK. Internal on purpose: integrating apps can never
 * point the SDK anywhere else.
 */
internal object FencemakerConfig {
    const val SERVER_URL = "http://138.201.95.192:5055"

    /** Dashboard/API host for the pairing-code exchange. Not the OsmAnd server; equally fixed, never a parameter. */
    const val PAIRING_BASE_URL = "https://fencemaker.app"
    const val PAIRING_PATH = "/api/devices/pair"
}
