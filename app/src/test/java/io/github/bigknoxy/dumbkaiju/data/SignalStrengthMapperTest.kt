package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SignalStrengthMapperTest {

    @Test
    fun wifiRssiToLevel_unspecifiedOrUnavailable_mapsToFour() {
        assertEquals(4, SignalStrengthMapper.wifiRssiToLevel(Int.MIN_VALUE))
        assertEquals(4, SignalStrengthMapper.wifiRssiToLevel(SignalStrengthMapper.SIGNAL_STRENGTH_UNSPECIFIED))
        assertEquals(4, SignalStrengthMapper.wifiRssiToLevel(-127))
        assertEquals(4, SignalStrengthMapper.wifiRssiToLevel(0))
    }

    @Test
    fun wifiRssiToLevel_veryWeak_mapsToZero() {
        assertEquals(0, SignalStrengthMapper.wifiRssiToLevel(-100))
    }

    @Test
    fun wifiRssiToLevel_weakRange_mapsToOne() {
        assertEquals(1, SignalStrengthMapper.wifiRssiToLevel(-99))
        assertEquals(1, SignalStrengthMapper.wifiRssiToLevel(-90))
        assertEquals(1, SignalStrengthMapper.wifiRssiToLevel(-80))
    }

    @Test
    fun wifiRssiToLevel_fairRange_mapsToTwo() {
        assertEquals(2, SignalStrengthMapper.wifiRssiToLevel(-79))
        assertEquals(2, SignalStrengthMapper.wifiRssiToLevel(-73))
        assertEquals(2, SignalStrengthMapper.wifiRssiToLevel(-67))
    }

    @Test
    fun wifiRssiToLevel_goodRange_mapsToThree() {
        assertEquals(3, SignalStrengthMapper.wifiRssiToLevel(-66))
        assertEquals(3, SignalStrengthMapper.wifiRssiToLevel(-60))
        assertEquals(3, SignalStrengthMapper.wifiRssiToLevel(-55))
    }

    @Test
    fun wifiRssiToLevel_strongRange_mapsToFour() {
        assertEquals(4, SignalStrengthMapper.wifiRssiToLevel(-54))
        assertEquals(4, SignalStrengthMapper.wifiRssiToLevel(-40))
        assertEquals(4, SignalStrengthMapper.wifiRssiToLevel(0))
    }

    @Test
    fun normalizeCellLevel_keepsValidRangeUnchanged() {
        assertEquals(0, SignalStrengthMapper.normalizeCellLevel(0))
        assertEquals(1, SignalStrengthMapper.normalizeCellLevel(1))
        assertEquals(2, SignalStrengthMapper.normalizeCellLevel(2))
        assertEquals(3, SignalStrengthMapper.normalizeCellLevel(3))
        assertEquals(4, SignalStrengthMapper.normalizeCellLevel(4))
    }

    @Test
    fun normalizeCellLevel_clampsOutOfRangeValues() {
        assertEquals(0, SignalStrengthMapper.normalizeCellLevel(-1))
        assertEquals(0, SignalStrengthMapper.normalizeCellLevel(-99))
        assertEquals(0, SignalStrengthMapper.normalizeCellLevel(Int.MIN_VALUE))
        assertEquals(4, SignalStrengthMapper.normalizeCellLevel(5))
        assertEquals(4, SignalStrengthMapper.normalizeCellLevel(99))
        assertEquals(4, SignalStrengthMapper.normalizeCellLevel(Int.MAX_VALUE))
    }
}
