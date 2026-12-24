package io.github.bigknoxy.dumbkaiju.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KaijuRoarSynthesizerTest {

    @Test
    fun roarSamplesAreNonEmptyAudibleAndNonClipping() {
        val samples = KaijuRoarSynthesizer.synthesizeRoarSamples()
        assertBufferIsNonEmptyAudibleAndNonClipping(samples)
    }

    @Test
    fun chickenSquawkSamplesAreNonEmptyAudibleAndNonClipping() {
        val samples = KaijuRoarSynthesizer.synthesizeChickenSquawkSamples()
        assertBufferIsNonEmptyAudibleAndNonClipping(samples)
    }

    @Test
    fun roarAndChickenSquawkBuffersDiffer() {
        val roar = KaijuRoarSynthesizer.synthesizeRoarSamples()
        val chicken = KaijuRoarSynthesizer.synthesizeChickenSquawkSamples()

        assertFalse("roar and chicken buffers must differ", roar.contentEquals(chicken))
    }

    private fun assertBufferIsNonEmptyAudibleAndNonClipping(samples: ShortArray) {
        assertTrue("buffer must not be empty", samples.isNotEmpty())

        var peak = 0
        var clipped = 0
        for (sample in samples) {
            val magnitude = kotlin.math.abs(sample.toInt())
            if (magnitude > peak) peak = magnitude
            if (sample == Short.MIN_VALUE || sample == Short.MAX_VALUE) clipped++
        }

        assertTrue("buffer must contain audible non-zero amplitude", peak > 1000)
        assertTrue(
            "buffer must not contain clipped samples",
            clipped == 0 && peak < Short.MAX_VALUE.toInt()
        )
    }
}
