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
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure Kotlin retro Kaiju roar synthesizer using android.media.AudioTrack.
 * Generates a ~1.1s FM-modulated metallic screech attack sweeping down into
 * a guttural sub-bass growl with smooth fade-in/fade-out envelopes.
 * TITAN-09 PRISM_CHICKEN swaps the roar for a ~0.95s rubber-chicken squawk/honk.
 */
object KaijuRoarSynthesizer {

    private const val SAMPLE_RATE = 44100
    private const val ROAR_DURATION_SECONDS = 1.10
    private const val ROAR_NUM_SAMPLES = (SAMPLE_RATE * ROAR_DURATION_SECONDS).toInt()
    private const val CHICKEN_DURATION_SECONDS = 0.95
    private const val CHICKEN_NUM_SAMPLES = (SAMPLE_RATE * CHICKEN_DURATION_SECONDS).toInt()
    private const val STREAM_CHUNK_SAMPLES = 2048
    private const val MIN_STREAM_BUFFER_BYTES = 8192
    private const val TWO_PI = 2.0 * PI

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
        val output = ShortArray(ROAR_NUM_SAMPLES)

        var screechCarrierPhase = 0.0
        var screechModPhase = 0.0
        var vibratoPhase = 0.0
        var growlPhase = 0.0
        var growlModPhase = 0.0
        var noiseState = 0x5A17C0DE

        for (i in 0 until ROAR_NUM_SAMPLES) {
            val t = i.toDouble() / SAMPLE_RATE
            val norm = i.toDouble() / ROAR_NUM_SAMPLES

            // Deterministic grit noise [-1, 1]
            noiseState = noiseState * 1664525 + 1013904223
            val whiteNoise = ((noiseState ushr 16) and 0xFFFF) / 32768.0 - 1.0

            // Stage 1: Metallic FM screech attack (~950 Hz -> 220 Hz)
            val screechProgress = (t / 0.48).coerceIn(0.0, 1.0)
            val screechFreq = 950.0 * Math.pow(220.0 / 950.0, screechProgress)
            val vibrato = sin(vibratoPhase) * 24.0 * (1.0 - screechProgress * 0.5)
            vibratoPhase += TWO_PI * 34.0 / SAMPLE_RATE

            val modFreq = screechFreq * 0.41 + 19.0 // Inharmonic metallic ratio
            screechModPhase += TWO_PI * modFreq / SAMPLE_RATE
            val modIndex = 3.8 * (1.0 - screechProgress * 0.65)
            val modSignal = sin(screechModPhase) * modIndex

            screechCarrierPhase += TWO_PI * (screechFreq + vibrato) / SAMPLE_RATE
            val screechCore = sin(screechCarrierPhase + modSignal)
            val screechHarmonic = 0.42 * sin(screechCarrierPhase * 2.0 + modSignal * 1.4) +
                0.24 * sin(screechCarrierPhase * 3.0 - modSignal * 0.8)
            val screechSignal = tanh((screechCore + screechHarmonic + whiteNoise * 0.14) * 1.8)

            // Screech envelope peaks fast and decays smoothly into the growl
            val screechEnv = when {
                t < 0.03 -> t / 0.03
                t < 0.28 -> 1.0 - ((t - 0.03) / 0.25) * 0.15
                t < 0.58 -> (0.85 * (1.0 - (t - 0.28) / 0.30)).coerceAtLeast(0.0)
                else -> 0.0
            }

            // Stage 2: Guttural sub-bass growl (~95 Hz -> 55 Hz)
            val growlProgress = ((t - 0.22) / (ROAR_DURATION_SECONDS - 0.22)).coerceIn(0.0, 1.0)
            val growlFreq = 95.0 - (95.0 - 55.0) * growlProgress
            growlModPhase += TWO_PI * (24.0 - 8.0 * growlProgress) / SAMPLE_RATE
            val growlFlutter = 0.65 + 0.35 * sin(growlModPhase)

            growlPhase += TWO_PI * growlFreq / SAMPLE_RATE
            val growlFundamental = sin(growlPhase + sin(growlModPhase) * 0.85)
            val growlSub2 = 0.55 * sin(growlPhase * 2.0)
            val growlSub3 = 0.32 * sin(growlPhase * 3.0)
            val growlRaw = (growlFundamental + growlSub2 + growlSub3 + whiteNoise * 0.22) * growlFlutter
            val growlSignal = tanh(growlRaw * 2.1)

            val growlEnv = when {
                t < 0.20 -> 0.0
                t < 0.38 -> (t - 0.20) / 0.18
                t < 0.86 -> 1.0 - ((t - 0.38) / 0.48) * 0.25
                else -> (0.75 * (1.0 - (t - 0.86) / (ROAR_DURATION_SECONDS - 0.86))).coerceAtLeast(0.0)
            }

            // Overall click-free fade-in / fade-out envelope
            val masterIn = (t / 0.02).coerceIn(0.0, 1.0)
            val masterOut = ((1.0 - norm) / 0.14).coerceIn(0.0, 1.0)
            val masterEnv = masterIn * masterOut

            val mixed = (screechSignal * screechEnv * 0.78 + growlSignal * growlEnv * 0.92) * masterEnv
            val sample = (tanh(mixed) * Short.MAX_VALUE * 0.86).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[i] = sample.toShort()
        }

        return output
    }

    /**
     * Synthesizes a ~0.95s rubber-chicken squawk/honk:
     * nasal reed-like formant sweep 720 Hz -> 520 Hz -> descending squeak-honk,
     * with raspy harmonics, throaty warble and a comedic rubbery tail.
     */
    internal fun synthesizeChickenSquawkSamples(): ShortArray {
        val output = ShortArray(CHICKEN_NUM_SAMPLES)

        var fundamentalPhase = 0.0
        var warblePhase = 0.0
        var subWarblePhase = 0.0
        var noiseState = 0x0C1C4E95

        for (i in 0 until CHICKEN_NUM_SAMPLES) {
            val t = i.toDouble() / SAMPLE_RATE
            val norm = i.toDouble() / CHICKEN_NUM_SAMPLES

            // Deterministic raspy breath noise [-1, 1]
            noiseState = noiseState * 1664525 + 1013904223
            val whiteNoise = ((noiseState ushr 16) and 0xFFFF) / 32768.0 - 1.0

            // Fundamental sweep: 720 Hz -> 520 Hz -> descending squeak-honk (~260 Hz)
            val baseFreq = when {
                t < 0.08 -> 720.0 - 60.0 * (t / 0.08) * (1.0 - t / 0.08)
                t < 0.52 -> {
                    val p = (t - 0.08) / 0.44
                    720.0 * Math.pow(520.0 / 720.0, p)
                }
                else -> {
                    val p = ((t - 0.52) / (CHICKEN_DURATION_SECONDS - 0.52)).coerceIn(0.0, 1.0)
                    520.0 - (520.0 - 260.0) * p * p
                }
            }

            // Warble: rubbery vibrato that deepens into the squeak-honk tail
            val warbleRate = 27.0 + 9.0 * norm
            val warbleDepth = 18.0 + 34.0 * norm
            warblePhase += TWO_PI * warbleRate / SAMPLE_RATE
            subWarblePhase += TWO_PI * 6.5 / SAMPLE_RATE
            val warble = sin(warblePhase) * warbleDepth + sin(subWarblePhase) * 12.0
            val freq = (baseFreq + warble).coerceAtLeast(120.0)

            fundamentalPhase += TWO_PI * freq / SAMPLE_RATE

            // Nasal reed-like formant resonances sweeping downward
            val formant1 = 1650.0 - 650.0 * norm
            val formant2 = 2850.0 - 900.0 * norm
            val formant3 = 3900.0 - 1200.0 * norm

            var reed = 0.0
            for (harmonic in 1..12) {
                val harmonicFreq = freq * harmonic
                val gain1 = exp(-((harmonicFreq - formant1) / 520.0) * ((harmonicFreq - formant1) / 520.0))
                val gain2 = 0.7 * exp(-((harmonicFreq - formant2) / 640.0) * ((harmonicFreq - formant2) / 640.0))
                val gain3 = 0.45 * exp(-((harmonicFreq - formant3) / 760.0) * ((harmonicFreq - formant3) / 760.0))
                val formantGain = 0.18 + gain1 + gain2 + gain3
                val reedShape = if (harmonic % 2 == 0) 0.82 else 1.0
                reed += (reedShape / harmonic.toDouble()) * formantGain *
                    sin(fundamentalPhase * harmonic + harmonic * 0.37)
            }

            // Rubbery amplitude warble + raspy harmonic grit
            val amplitudeWarble = 0.72 + 0.28 * sin(warblePhase * 0.5 + 0.6)
            val rasp = whiteNoise * (0.10 + 0.10 * norm)
            val squawkRaw = tanh((reed * 1.35 + rasp) * (1.6 + 0.9 * norm))
            val honkTail = if (t > 0.55) {
                0.35 * sin(fundamentalPhase * 0.5) * ((t - 0.55) / (CHICKEN_DURATION_SECONDS - 0.55))
            } else {
                0.0
            }
            val squawkSignal = tanh((squawkRaw * amplitudeWarble + honkTail) * 1.25)

            // Envelope: sharp squawk attack, honky body, descending squeak-honk fade
            val attack = (t / 0.018).coerceIn(0.0, 1.0)
            val body = when {
                t < 0.08 -> 1.0
                t < 0.55 -> 1.0 - ((t - 0.08) / 0.47) * 0.18
                else -> (0.82 * (1.0 - (t - 0.55) / (CHICKEN_DURATION_SECONDS - 0.55))).coerceAtLeast(0.0)
            }
            val masterOut = ((1.0 - norm) / 0.10).coerceIn(0.0, 1.0)
            val env = attack * body * masterOut

            val sample = (tanh(squawkSignal * env * 1.35) * Short.MAX_VALUE * 0.84).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[i] = sample.toShort()
        }

        return output
    }
}
