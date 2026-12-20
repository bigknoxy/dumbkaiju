package io.github.bigknoxy.dumbkaiju.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure Kotlin retro Kaiju roar synthesizer using android.media.AudioTrack.
 * Generates a ~1.1s FM-modulated metallic screech attack sweeping down into
 * a guttural sub-bass growl with smooth fade-in/fade-out envelopes.
 */
object KaijuRoarSynthesizer {

    private const val SAMPLE_RATE = 44100
    private const val DURATION_SECONDS = 1.10
    private const val NUM_SAMPLES = (SAMPLE_RATE * DURATION_SECONDS).toInt()
    private const val TWO_PI = 2.0 * PI

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val playbackLock = Any()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    private val roarSamples: ShortArray by lazy { synthesizeRoarSamples() }

    fun playRoar() {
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

            activeJob = scope.launch {
                var track: AudioTrack? = null
                runCatching {
                    val samples = roarSamples
                    val bufferSizeBytes = samples.size * Short.SIZE_BYTES

                    val audioTrack = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                        .setTransferMode(AudioTrack.MODE_STATIC)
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

                    audioTrack.write(samples, 0, samples.size)
                    audioTrack.play()

                    delay((DURATION_SECONDS * 1000).toLong() + 80L)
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

    private fun synthesizeRoarSamples(): ShortArray {
        val output = ShortArray(NUM_SAMPLES)

        var screechCarrierPhase = 0.0
        var screechModPhase = 0.0
        var vibratoPhase = 0.0
        var growlPhase = 0.0
        var growlModPhase = 0.0
        var noiseState = 0x5A17C0DE

        for (i in 0 until NUM_SAMPLES) {
            val t = i.toDouble() / SAMPLE_RATE
            val norm = i.toDouble() / NUM_SAMPLES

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
            val growlProgress = ((t - 0.22) / (DURATION_SECONDS - 0.22)).coerceIn(0.0, 1.0)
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
                else -> (0.75 * (1.0 - (t - 0.86) / (DURATION_SECONDS - 0.86))).coerceAtLeast(0.0)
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
}
