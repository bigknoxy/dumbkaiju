package io.github.bigknoxy.dumbkaiju.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuEmblem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure Kotlin cinematic Kaiju roar synthesizer using android.media.AudioTrack.
 *
 * Generates a ~2.10s authentic classic Kaiju roar modelled on the 1954
 * bowed-contrabass + resin-leather-glove acoustics:
 *  - Stage 1 (0.00s -> 0.72s): bowed metallic rosin-scrape screech with an
 *    inharmonic saw/pulse partial stack sweeping 740 Hz -> 220 Hz after an
 *    upward micro-hook attack, bow-slip grit modulation, band-passed rosin
 *    noise and resonant throat formants at ~980 Hz and ~1650 Hz.
 *  - Stage 2 (0.42s -> 2.10s): trembling cavernous growl sweeping 125 Hz ->
 *    52 Hz with guttural throat flutter and strong 2nd/3rd/4th harmonics so
 *    small phone speakers reproduce a chesty roar.
 *  - Stage 3: lightweight 4-tap feedback comb cavern reverb with a soft tanh
 *    limiter normalized to ~0.92 peak so it sounds huge and never clips.
 *
 * TITAN-09 PRISM_CHICKEN swaps the roar for a ~1.25s two-stage rubber-chicken
 * wail: a brief high inhale-squeak (~880 Hz -> 1040 Hz) followed by a long
 * descending nasal honk-wail (~760 Hz -> 340 Hz) with resonant nasal formant,
 * breathy valve flutter and a comedic pitch sag at the end.
 */
object KaijuRoarSynthesizer {

    private const val SAMPLE_RATE = 44100
    private const val ROAR_DURATION_SECONDS = 2.10
    private const val ROAR_NUM_SAMPLES = (SAMPLE_RATE * ROAR_DURATION_SECONDS).toInt()
    private const val CHICKEN_DURATION_SECONDS = 1.25
    private const val CHICKEN_NUM_SAMPLES = (SAMPLE_RATE * CHICKEN_DURATION_SECONDS).toInt()
    private const val STREAM_CHUNK_SAMPLES = 2048
    private const val MIN_STREAM_BUFFER_BYTES = 8192
    private const val TWO_PI = 2.0 * PI
    private const val ROAR_PEAK_LEVEL = 0.92
    private const val CHICKEN_PEAK_LEVEL = 0.88

    // Classic roar stage boundaries (seconds).
    private const val SCREECH_END_SECONDS = 0.72
    private const val GROWL_START_SECONDS = 0.42
    private const val GROWL_FULL_SECONDS = GROWL_START_SECONDS + 0.20
    private const val GROWL_SUSTAIN_END_SECONDS = 1.40

    // TITAN-09 rubber-chicken wail stage boundaries (seconds).
    private const val SQUEAK_END_SECONDS = 0.14
    private const val HONK_START_SECONDS = 0.13
    private const val HONK_ATTACK_END_SECONDS = 0.175
    private const val HONK_SUSTAIN_END_SECONDS = 1.06
    private const val CHICKEN_SAG_START_SECONDS = 1.00

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val playbackLock = Any()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    private val roarSamples: ShortArray by lazy { synthesizeRoarSamples() }
    private val chickenSquawkSamples: ShortArray by lazy { synthesizeChickenSquawkSamples() }

    fun playRoar(emblem: KaijuEmblem = KaijuEmblem.ALPHA_TITAN) {
        synchronized(playbackLock) {
            activeJob?.cancel()
            runCatching {
                activeTrack?.let { track ->
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop()
                    }
                    track.release()
                }
            }
            activeTrack = null

            val samples = if (emblem == KaijuEmblem.PRISM_CHICKEN) {
                chickenSquawkSamples
            } else {
                roarSamples
            }
            val durationSeconds = if (emblem == KaijuEmblem.PRISM_CHICKEN) {
                CHICKEN_DURATION_SECONDS
            } else {
                ROAR_DURATION_SECONDS
            }

            activeJob = scope.launch {
                var track: AudioTrack? = null
                runCatching {
                    val minBufferBytes = AudioTrack.getMinBufferSize(
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )
                    val bufferSizeBytes = maxOf(minBufferBytes, MIN_STREAM_BUFFER_BYTES)

                    val audioTrack = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .setBufferSizeInBytes(bufferSizeBytes)
                        .build()

                    if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                        audioTrack.release()
                        return@runCatching
                    }

                    track = audioTrack
                    synchronized(playbackLock) {
                        activeTrack = audioTrack
                    }

                    audioTrack.play()

                    var offset = 0
                    while (offset < samples.size) {
                        val chunkSize = minOf(STREAM_CHUNK_SAMPLES, samples.size - offset)
                        val written = audioTrack.write(samples, offset, chunkSize)
                        if (written <= 0) break
                        offset += written
                    }

                    delay((durationSeconds * 1000).toLong() + 80L)
                }

                runCatching {
                    track?.let { t ->
                        if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            t.stop()
                        }
                        t.release()
                    }
                }
                synchronized(playbackLock) {
                    if (activeTrack === track) {
                        activeTrack = null
                    }
                }
            }
        }
    }

    internal fun synthesizeRoarSamples(): ShortArray {
        val raw = DoubleArray(ROAR_NUM_SAMPLES)

        // Stage 1: fundamental + 2nd/3rd/4th/5th/7th inharmonic metallic partials.
        val partialRatios = doubleArrayOf(1.0, 2.01, 3.03, 4.06, 5.11, 7.23)
        val partialAmps = doubleArrayOf(1.0, 0.62, 0.48, 0.36, 0.28, 0.17)
        val partialPhases = DoubleArray(partialRatios.size)

        val formantLow = Biquad.peaking(980.0, 5.5, 11.0, SAMPLE_RATE)
        val formantHigh = Biquad.peaking(1650.0, 6.5, 9.0, SAMPLE_RATE)
        val rosinBandPass = Biquad.bandPass(2300.0, 1.4, SAMPLE_RATE)
        val throatAirBandPass = Biquad.bandPass(420.0, 1.1, SAMPLE_RATE)

        var slipPhaseA = 0.0
        var slipPhaseB = 0.0
        var slipSlowPhase = 0.0
        var growlPhase = 0.0
        var flutterPhase = 0.0
        var flutterWobblePhase = 0.0
        var noiseState = 0x5A17C0DE

        for (i in 0 until ROAR_NUM_SAMPLES) {
            val t = i.toDouble() / SAMPLE_RATE

            // Deterministic grit noise in [-1, 1].
            noiseState = noiseState * 1664525 + 1013904223
            val whiteNoise = ((noiseState ushr 16) and 0xFFFF) / 32768.0 - 1.0

            // ---------- Stage 1: Bowed metallic rosin-scrape screech (0.00 -> 0.72s) ----------
            var screechSample = 0.0
            if (t < SCREECH_END_SECONDS) {
                val progress = t / SCREECH_END_SECONDS
                val sweptFreq = 740.0 * (220.0 / 740.0).pow(progress)
                // Expressive upward micro-hook in the first 70 ms of the attack.
                val hookFreq = if (t < 0.07) 170.0 * sin(PI * t / 0.07) else 0.0

                // Chaotic bow-slip grit: irregular 25-39 Hz modulation with slow wander.
                slipSlowPhase += TWO_PI * 2.7 / SAMPLE_RATE
                slipPhaseA += TWO_PI * (31.5 + 3.5 * sin(slipSlowPhase)) / SAMPLE_RATE
                slipPhaseB += TWO_PI * (37.0 + 2.0 * sin(slipSlowPhase * 1.7)) / SAMPLE_RATE
                val bowGrit = 0.6 * sin(slipPhaseA) + 0.4 * sin(slipPhaseB + 0.9)
                val freqJitter = bowGrit * 34.0 * (1.0 - 0.35 * progress)
                val screechFreq = (sweptFreq + hookFreq + freqJitter).coerceAtLeast(60.0)

                var stack = 0.0
                for (k in partialRatios.indices) {
                    partialPhases[k] += TWO_PI * screechFreq * partialRatios[k] / SAMPLE_RATE
                    stack += partialAmps[k] * sin(partialPhases[k])
                }
                val stackSignal = tanh(stack * 1.15)

                // Band-passed rosin friction noise gated by the bow slip.
                val rosinNoise = rosinBandPass.process(whiteNoise) * (0.55 + 0.45 * bowGrit)
                val screechDry = stackSignal * 0.82 + rosinNoise * 0.90

                // Resonant throat formants (~980 Hz and ~1650 Hz) cut through phone speakers.
                var screech = formantLow.process(screechDry)
                screech = formantHigh.process(screech)

                // Chaotic bow-slip amplitude modulation.
                val slipAm = 0.72 + 0.28 * tanh(bowGrit * 1.6)

                val env = when {
                    t < 0.014 -> t / 0.014
                    t < 0.50 -> 1.0 - 0.16 * ((t - 0.014) / (0.50 - 0.014))
                    else -> {
                        val fade = ((SCREECH_END_SECONDS - t) / (SCREECH_END_SECONDS - 0.50))
                            .coerceIn(0.0, 1.0)
                        0.84 * fade * fade
                    }
                }
                screechSample = screech * slipAm * env
            }

            // ---------- Stage 2: Trembling cavernous growl & sub-bass tail (0.42 -> 2.10s) ----------
            var growlSample = 0.0
            if (t >= GROWL_START_SECONDS) {
                val progress = ((t - GROWL_START_SECONDS) /
                    (ROAR_DURATION_SECONDS - GROWL_START_SECONDS)).coerceIn(0.0, 1.0)
                val sweptFreq = 125.0 * (52.0 / 125.0).pow(progress)

                // Guttural throat flutter (16-28 Hz) with slow irregular drift.
                flutterWobblePhase += TWO_PI * 3.1 / SAMPLE_RATE
                flutterPhase += TWO_PI * (22.0 + 6.0 * sin(flutterWobblePhase)) / SAMPLE_RATE
                val flutterLfo = sin(flutterPhase)
                val flutter = 0.58 + 0.42 * tanh(flutterLfo * 1.7)

                val growlFreq = (sweptFreq + flutterLfo * 3.2).coerceAtLeast(30.0)
                growlPhase += TWO_PI * growlFreq / SAMPLE_RATE

                // Strong 2nd/3rd/4th harmonics (180-420 Hz) for phone-speaker chestiness.
                val fundamental = sin(growlPhase)
                val second = sin(growlPhase * 2.0 + 0.35)
                val third = sin(growlPhase * 3.0 + 0.80)
                val fourth = sin(growlPhase * 4.0 + 1.25)
                val fifth = sin(growlPhase * 5.0 + 1.60)
                val growlTone = 0.52 * fundamental + 0.78 * second + 0.60 * third +
                    0.42 * fourth + 0.18 * fifth

                val throatAir = throatAirBandPass.process(whiteNoise) * 0.90 + whiteNoise * 0.06
                val growlRaw = (growlTone + throatAir * 0.45) * flutter
                val growlSignal = tanh(growlRaw * 1.5)

                val env = when {
                    t < GROWL_FULL_SECONDS -> {
                        val rise = ((t - GROWL_START_SECONDS) / 0.20).coerceIn(0.0, 1.0)
                        rise * rise * (3.0 - 2.0 * rise)
                    }
                    t < GROWL_SUSTAIN_END_SECONDS -> {
                        1.0 - 0.10 * ((t - GROWL_FULL_SECONDS) /
                            (GROWL_SUSTAIN_END_SECONDS - GROWL_FULL_SECONDS))
                    }
                    else -> {
                        val tail = ((ROAR_DURATION_SECONDS - t) /
                            (ROAR_DURATION_SECONDS - GROWL_SUSTAIN_END_SECONDS)).coerceIn(0.0, 1.0)
                        0.90 * tail.pow(1.15)
                    }
                }
                growlSample = growlSignal * env
            }

            val masterIn = (t / 0.016).coerceIn(0.0, 1.0)
            raw[i] = (screechSample * 0.85 + growlSample * 0.95) * masterIn
        }

        // ---------- Stage 3: 4-tap feedback comb cavern reverb + soft limiter ----------
        val combDelays = intArrayOf(
            (SAMPLE_RATE * 0.029).toInt(),
            (SAMPLE_RATE * 0.047).toInt(),
            (SAMPLE_RATE * 0.071).toInt(),
            (SAMPLE_RATE * 0.103).toInt()
        )
        val combFeedbacks = doubleArrayOf(0.62, 0.56, 0.50, 0.44)
        val combs = Array(combDelays.size) { FeedbackComb(combDelays[it]) }

        val wet = DoubleArray(ROAR_NUM_SAMPLES)
        for (i in 0 until ROAR_NUM_SAMPLES) {
            val input = raw[i]
            var sum = 0.0
            for (c in combs.indices) {
                sum += combs[c].process(input, combFeedbacks[c])
            }
            wet[i] = sum / combs.size
        }

        val limited = DoubleArray(ROAR_NUM_SAMPLES)
        val dryMix = 0.78
        val wetMix = 0.40
        var peak = 0.0
        for (i in 0 until ROAR_NUM_SAMPLES) {
            val norm = i.toDouble() / ROAR_NUM_SAMPLES
            val fadeOut = ((1.0 - norm) / 0.06).coerceIn(0.0, 1.0)
            val value = tanh((raw[i] * dryMix + wet[i] * wetMix) * 1.35) * fadeOut
            limited[i] = value
            val magnitude = abs(value)
            if (magnitude > peak) peak = magnitude
        }

        return normalizeToPcm16(limited, peak, ROAR_PEAK_LEVEL)
    }

    /**
     * Synthesizes a ~1.25s TITAN-09 rubber-chicken wail:
     * a brief high inhale-squeak (~880 Hz -> 1040 Hz, 0.00s -> 0.14s) followed
     * by a long descending nasal honk-wail (~760 Hz -> 340 Hz, 0.14s -> 1.25s)
     * with resonant ~1100 Hz nasal formant, breathy valve flutter and a
     * comedic pitch sag at the end.
     */
    internal fun synthesizeChickenSquawkSamples(): ShortArray {
        val mixed = DoubleArray(CHICKEN_NUM_SAMPLES)

        val nasalFormant = Biquad.peaking(1100.0, 4.5, 9.0, SAMPLE_RATE)
        val breathBandPass = Biquad.bandPass(1700.0, 1.1, SAMPLE_RATE)

        var squeakPhase = 0.0
        var honkPhase = 0.0
        var valvePhase = 0.0
        var valveSlowPhase = 0.0
        var noiseState = 0x0C1C4E95

        for (i in 0 until CHICKEN_NUM_SAMPLES) {
            val t = i.toDouble() / SAMPLE_RATE
            val norm = i.toDouble() / CHICKEN_NUM_SAMPLES

            // Deterministic breathy valve noise in [-1, 1].
            noiseState = noiseState * 1664525 + 1013904223
            val whiteNoise = ((noiseState ushr 16) and 0xFFFF) / 32768.0 - 1.0

            valveSlowPhase += TWO_PI * 2.3 / SAMPLE_RATE
            valvePhase += TWO_PI * (29.0 + 4.0 * sin(valveSlowPhase)) / SAMPLE_RATE
            val valveFlutter = 0.78 + 0.22 * sin(valvePhase) +
                0.06 * sin(valvePhase * 2.0 + 0.7)

            // ---------- Stage 1: brief high inhale-squeak (0.00 -> 0.14s, ~880 -> 1040 Hz) ----------
            var squeakSample = 0.0
            if (t < SQUEAK_END_SECONDS) {
                val squeakProgress = t / SQUEAK_END_SECONDS
                val squeakFreq = 880.0 * (1040.0 / 880.0).pow(squeakProgress) +
                    14.0 * sin(valvePhase * 1.4)
                squeakPhase += TWO_PI * squeakFreq / SAMPLE_RATE

                val squeakTone = sin(squeakPhase) +
                    0.35 * sin(squeakPhase * 2.0 + 0.3) +
                    0.18 * sin(squeakPhase * 3.0 + 0.8)
                val squeakBreath = breathBandPass.process(whiteNoise) * 0.70
                val squeakSignal = tanh((squeakTone * 0.80 + squeakBreath * 0.55) * 1.3)

                val env = when {
                    t < 0.02 -> t / 0.02
                    t < 0.115 -> 1.0
                    else -> ((SQUEAK_END_SECONDS - t) / 0.025).coerceIn(0.0, 1.0)
                }
                squeakSample = squeakSignal * env * 0.55
            }

            // ---------- Stage 2: long descending nasal honk-wail (0.14 -> 1.25s) ----------
            var honkSample = 0.0
            if (t >= HONK_START_SECONDS) {
                val progress = ((t - SQUEAK_END_SECONDS) /
                    (CHICKEN_DURATION_SECONDS - SQUEAK_END_SECONDS)).coerceIn(0.0, 1.0)
                val honkSweep = 760.0 * (340.0 / 760.0).pow(progress)

                // Comedic pitch sag at the end of the wail.
                val sag = if (t > CHICKEN_SAG_START_SECONDS) {
                    val sagProgress = ((t - CHICKEN_SAG_START_SECONDS) /
                        (CHICKEN_DURATION_SECONDS - CHICKEN_SAG_START_SECONDS)).coerceIn(0.0, 1.0)
                    1.0 - 0.22 * sagProgress * sagProgress
                } else {
                    1.0
                }
                val honkFreq = (honkSweep * sag + 10.0 * sin(valvePhase) +
                    6.0 * sin(valveSlowPhase)).coerceAtLeast(150.0)
                honkPhase += TWO_PI * honkFreq / SAMPLE_RATE

                // Toy-reed pulse: rich harmonic stack shaped by the ~1100 Hz nasal formant.
                var reed = 0.0
                for (harmonic in 1..14) {
                    val harmonicFreq = honkFreq * harmonic
                    val nasalDistance = (harmonicFreq - 1100.0) / 380.0
                    val nasalGain = exp(-nasalDistance * nasalDistance)
                    val twangDistance = (harmonicFreq - 2450.0) / 520.0
                    val twangGain = 0.45 * exp(-twangDistance * twangDistance)
                    val reedShape = if (harmonic % 2 == 0) 0.72 else 1.0
                    val harmonicGain = (0.16 + 1.25 * nasalGain + twangGain) * reedShape /
                        harmonic.toDouble().pow(0.85)
                    reed += harmonicGain * sin(honkPhase * harmonic + harmonic * 0.42)
                }

                // Resonant nasal honk + breathy valve flutter.
                val reedResonant = nasalFormant.process(tanh(reed * 0.9))
                val breath = breathBandPass.process(whiteNoise) * 0.45 *
                    (0.5 + 0.5 * sin(valvePhase))
                val valveAm = 0.70 + 0.30 * tanh(valveFlutter * 1.3)
                val honkSignal = tanh((reedResonant * 0.9 + breath) * valveAm * 1.25)

                val env = when {
                    t < HONK_ATTACK_END_SECONDS -> {
                        val rise = ((t - HONK_START_SECONDS) / 0.045).coerceIn(0.0, 1.0)
                        rise * rise * (3.0 - 2.0 * rise)
                    }
                    t < HONK_SUSTAIN_END_SECONDS -> {
                        1.0 - 0.10 * ((t - HONK_ATTACK_END_SECONDS) /
                            (HONK_SUSTAIN_END_SECONDS - HONK_ATTACK_END_SECONDS))
                    }
                    else -> {
                        val tail = ((CHICKEN_DURATION_SECONDS - t) /
                            (CHICKEN_DURATION_SECONDS - HONK_SUSTAIN_END_SECONDS)).coerceIn(0.0, 1.0)
                        0.90 * tail.pow(1.2)
                    }
                }
                honkSample = honkSignal * env * 0.95
            }

            val fadeOut = ((1.0 - norm) / 0.05).coerceIn(0.0, 1.0)
            mixed[i] = (squeakSample + honkSample) * fadeOut
        }

        // Soft limiter + peak normalization for safe headroom.
        var peak = 0.0
        for (i in 0 until CHICKEN_NUM_SAMPLES) {
            val value = tanh(mixed[i] * 1.3)
            mixed[i] = value
            val magnitude = abs(value)
            if (magnitude > peak) peak = magnitude
        }

        return normalizeToPcm16(mixed, peak, CHICKEN_PEAK_LEVEL)
    }

    private fun normalizeToPcm16(samples: DoubleArray, peak: Double, peakLevel: Double): ShortArray {
        val gain = if (peak > 1e-9) peakLevel * Short.MAX_VALUE / peak else 0.0
        val output = ShortArray(samples.size)
        for (i in samples.indices) {
            output[i] = (samples[i] * gain).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return output
    }

    /** Lightweight 2-pole biquad filter (peaking EQ or band-pass). */
    private class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(input: Double): Double {
            val output = b0 * input + z1
            z1 = b1 * input - a1 * output + z2
            z2 = b2 * input - a2 * output
            return output
        }

        companion object {
            fun peaking(freq: Double, q: Double, gainDb: Double, sampleRate: Int): Biquad {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = TWO_PI * freq / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha / a
                return Biquad(
                    b0 = (1.0 + alpha * a) / a0,
                    b1 = (-2.0 * cosW0) / a0,
                    b2 = (1.0 - alpha * a) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha / a) / a0
                )
            }

            fun bandPass(freq: Double, q: Double, sampleRate: Int): Biquad {
                val w0 = TWO_PI * freq / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return Biquad(
                    b0 = alpha / a0,
                    b1 = 0.0,
                    b2 = -alpha / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0
                )
            }
        }
    }

    /** Feedback comb delay line used for the lightweight cavern reverb tail. */
    private class FeedbackComb(delaySamples: Int) {
        private val buffer = DoubleArray(delaySamples.coerceAtLeast(1))
        private var index = 0

        fun process(input: Double, feedback: Double): Double {
            val delayed = buffer[index]
            buffer[index] = input + delayed * feedback
            index++
            if (index >= buffer.size) index = 0
            return delayed
        }
    }
}
