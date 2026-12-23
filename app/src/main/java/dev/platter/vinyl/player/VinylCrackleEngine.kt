package dev.platter.vinyl.player

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural analog vinyl warmth & dust crackle engine backed by [AudioTrack].
 *
 * Strictly plays ONLY while [shouldRun] is true (`isPlaying && vinylCrackleEnabled`).
 * Generates soft Paul-Kellet pink noise floor, ultra-subtle low turntable rumble, and sparse
 * exponentially decaying dust pops with smooth fade-in/out ramping to prevent audio glitches.
 */
class VinylCrackleEngine {

    private companion object {
        const val SAMPLE_RATE = 22050
        const val CHUNK_SAMPLES = 1024
        const val THREAD_NAME = "PlatterVinylCrackle"
    }

    private val running = AtomicBoolean(false)
    private val released = AtomicBoolean(false)

    @Volatile
    private var desiredLevel: Float = 0f

    @Volatile
    private var enabledAndPlaying: Boolean = false

    @Volatile
    private var workerThread: Thread? = null

    fun updateState(isPlaying: Boolean, crackleEnabled: Boolean, level: Float) {
        if (released.get()) return
        desiredLevel = level.coerceIn(0f, 1f)
        val shouldRun = isPlaying && crackleEnabled && desiredLevel > 0.005f
        enabledAndPlaying = shouldRun

        if (shouldRun && running.compareAndSet(false, true)) {
            startWorker()
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        enabledAndPlaying = false
        running.set(false)
        workerThread?.interrupt()
        workerThread = null
    }

    @Synchronized
    private fun startWorker() {
        if (released.get() || workerThread?.isAlive == true) return
        val thread = Thread(::audioLoop, THREAD_NAME).apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
        workerThread = thread
        thread.start()
    }

    private fun audioLoop() {
        var audioTrack: AudioTrack? = null
        try {
            val minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBufBytes <= 0) return

            val bufferBytes = maxOf(minBufBytes, CHUNK_SAMPLES * 2 * 2)
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack.play()

            val pcm = ShortArray(CHUNK_SAMPLES)
            val rng = Random(System.nanoTime())

            // Paul Kellet pink noise filter state.
            var b0 = 0.0
            var b1 = 0.0
            var b2 = 0.0
            // Soft low-pass smoothing for warm surface hiss & pops.
            var lpState = 0.0
            // Active dust pop envelope & decay.
            var popEnv = 0.0
            var popSign = 1.0
            // Very subtle turntable motor rumble phase (~33 rpm => ~0.556 Hz)
            var rumblePhase = 0.0
            // Smooth gain envelope (~45ms ramp) to eliminate start/stop clicks.
            var currentGain = 0f
            val rampStep = 1f / (SAMPLE_RATE * 0.045f)
            var idleSilentChunks = 0

            while (!released.get() && running.get()) {
                val targetGain = if (enabledAndPlaying) desiredLevel * 0.14f else 0f

                for (i in 0 until CHUNK_SAMPLES) {
                    currentGain += (targetGain - currentGain).coerceIn(-rampStep, rampStep)

                    val white = rng.nextDouble(-1.0, 1.0)
                    b0 = 0.99765 * b0 + white * 0.0990460
                    b1 = 0.96300 * b1 + white * 0.2965164
                    b2 = 0.57000 * b2 + white * 1.0526913
                    val pink = (b0 + b1 + b2 + white * 0.1848) * 0.055

                    // Sparse soft vinyl dust ticks (~2-3 subtle pops per second, varied intensity)
                    if (rng.nextInt(SAMPLE_RATE) < 3) {
                        popEnv = 0.18 + rng.nextDouble() * 0.52
                        popSign = if (rng.nextBoolean()) 1.0 else -1.0
                    } else {
                        popEnv *= 0.91
                    }
                    // Tiny micro-crackle grain
                    val microCrack = if (rng.nextInt(SAMPLE_RATE) < 16) {
                        rng.nextDouble(-0.14, 0.14)
                    } else {
                        0.0
                    }

                    rumblePhase += 2.0 * PI * 0.556 / SAMPLE_RATE
                    val rumble = sin(rumblePhase) * 0.008

                    val raw = pink + rumble + popEnv * popSign * 0.45 + microCrack
                    // Soft one-pole filter to keep crackle warm and organic instead of harsh.
                    lpState += 0.34 * (raw - lpState)

                    val sample = (lpState * currentGain)
                        .coerceIn(-0.9, 0.9) * Short.MAX_VALUE
                    pcm[i] = sample.toInt().toShort()
                }

                val written = audioTrack.write(pcm, 0, CHUNK_SAMPLES)
                if (written < 0) break

                if (!enabledAndPlaying && currentGain < 0.0005f) {
                    idleSilentChunks++
                    if (idleSilentChunks >= 3) break
                } else {
                    idleSilentChunks = 0
                }
            }
        } catch (_: Throwable) {
            // Gracefully ignore audio-device errors on headless emulators or restricted sinks.
        } finally {
            try {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.release()
            } catch (_: Throwable) {
                // Safe cleanup.
            }
            running.set(false)
            workerThread = null
            // Handle race where play was re-enabled while winding down.
            if (!released.get() && enabledAndPlaying && running.compareAndSet(false, true)) {
                startWorker()
            }
        }
    }
}
