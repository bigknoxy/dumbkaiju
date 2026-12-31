package io.github.bigknoxy.dumbkaiju.data

/**
 * Pure mapping helpers for normalizing raw radio signal readings into a
 * display-friendly 0..4 level.
 */
object SignalStrengthMapper {
    const val MIN_LEVEL = 0
    const val MAX_LEVEL = 4

    /**
     * Mirrors the platform's "unspecified" sentinel (Int.MIN_VALUE) used by
     * [android.net.NetworkCapabilities.getSignalStrength] and
     * [android.telephony.SignalStrength] when no reading is available.
     */
    const val SIGNAL_STRENGTH_UNSPECIFIED = Int.MIN_VALUE

    /**
     * Maps a Wi-Fi RSSI reading in dBm to a 0..4 signal level.
     *
     * Unspecified / unavailable readings ([SIGNAL_STRENGTH_UNSPECIFIED],
     * <= -127 dBm, or non-negative values) fall back to 4 bars so a connected
     * Wi-Fi network never renders as zero bars.
     *
     * Valid dBm readings: <= -100 -> 0, -99..-80 -> 1, -79..-67 -> 2,
     * -66..-55 -> 3, >= -54 -> 4.
     */
    fun wifiRssiToLevel(rssiDbm: Int): Int = when {
        rssiDbm == SIGNAL_STRENGTH_UNSPECIFIED || rssiDbm <= -127 || rssiDbm >= 0 -> 4
        rssiDbm <= -100 -> 0
        rssiDbm <= -80 -> 1
        rssiDbm <= -67 -> 2
        rssiDbm <= -55 -> 3
        else -> 4
    }

    /** Coerces a cellular signal level into the 0..4 range. */
    fun normalizeCellLevel(level: Int): Int = level.coerceIn(MIN_LEVEL, MAX_LEVEL)
}
