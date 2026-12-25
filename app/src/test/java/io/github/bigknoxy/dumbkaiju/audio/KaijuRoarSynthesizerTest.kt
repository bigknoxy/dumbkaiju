package io.github.bigknoxy.dumbkaiju.audio

import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KaijuRoarSynthesizerTest {

    private val sampleRate = 44100

    @Test
    fun roarIsCinematicLengthWithEnergyAcrossAttackAndGrowlTail() {
        val samples = KaijuRoarSynthesizer.synthesizeRoarSamples()

        assertTrue(
            "roar must be ~2.1s (> 85,000 samples), was ${samples.size}",
            samples.size > 85_000
        )
        assertTrue(
            "roar must not exceed ~2.2s, was ${samples.size}",
            samples.size <= (2.2 * sampleRate).toInt()
        )

        val attackRms = rmsOfRange(samples, 0.05, 0.60)
        val growlTailRms = rmsOfRange(samples, 1.30, 1.95)
        assertTrue("roar attack must have non-zero RMS energy, was $attackRms", attackRms > 1500.0)
        assertTrue(
            "roar growl tail must have non-zero RMS energy, was $growlTailRms",
            growlTailRms > 800.0
        )

        val peak = peakMagnitude(samples)
        assertTrue("roar peak must be audible, was $peak", peak > 20_000)
        assertTrue("roar peak must keep safe headroom (< 32767), was $peak", peak < Short.MAX_VALUE.toInt())
        assertTrue("roar must not contain clipped samples", countClipped(samples) == 0)
    }

    @Test
    fun chickenSquawkIsLongWailDistinctFromRoar() {
        val roar = KaijuRoarSynthesizer.synthesizeRoarSamples()
        val chicken = KaijuRoarSynthesizer.synthesizeChickenSquawkSamples()

        assertTrue(
            "chicken squawk must be ~1.25s (> 50,000 samples), was ${chicken.size}",
            chicken.size > 50_000
        )
        assertTrue(
            "chicken squawk must not exceed ~1.4s, was ${chicken.size}",
            chicken.size <= (1.4 * sampleRate).toInt()
        )

        val rms = rmsOfRange(chicken, 0.0, chicken.size.toDouble() / sampleRate)
        assertTrue("chicken squawk must have non-zero RMS energy, was $rms", rms > 1500.0)

        val peak = peakMagnitude(chicken)
        assertTrue("chicken squawk peak must be audible, was $peak", peak > 20_000)
        assertTrue(
            "chicken squawk peak must keep safe headroom (< 32767), was $peak",
            peak < Short.MAX_VALUE.toInt()
        )
        assertTrue("chicken squawk must not contain clipped samples", countClipped(chicken) == 0)

        assertFalse("roar and chicken buffers must differ", roar.contentEquals(chicken))
        assertTrue("roar and chicken buffers must have distinct durations", roar.size != chicken.size)
    }

    @Test
    fun chickenSqueakAndHonkWailBothCarryEnergy() {
        val chicken = KaijuRoarSynthesizer.synthesizeChickenSquawkSamples()

        val inhaleSqueakRms = rmsOfRange(chicken, 0.02, 0.13)
        val honkWailRms = rmsOfRange(chicken, 0.30, 1.05)
        assertTrue("inhale squeak must have non-zero RMS energy, was $inhaleSqueakRms", inhaleSqueakRms > 800.0)
        assertTrue("honk wail must have non-zero RMS energy, was $honkWailRms", honkWailRms > 1500.0)
    }

    private fun rmsOfRange(samples: ShortArray, startSeconds: Double, endSeconds: Double): Double {
        val start = (startSeconds * sampleRate).toInt().coerceIn(0, samples.size)
        val end = (endSeconds * sampleRate).toInt().coerceIn(start, samples.size)
        if (end <= start) return 0.0
        var sumSquares = 0.0
        for (i in start until end) {
            val value = samples[i].toDouble()
            sumSquares += value * value
        }
        return sqrt(sumSquares / (end - start).toDouble())
    }

    private fun peakMagnitude(samples: ShortArray): Int =
        samples.maxOfOrNull { abs(it.toInt()) } ?: 0

    private fun countClipped(samples: ShortArray): Int =
        samples.count { it == Short.MIN_VALUE || it == Short.MAX_VALUE }
}
