package dev.platter.vinyl.data

import android.content.Context
import android.net.Uri
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates real, warm, lo-fi analog electric-piano / vinyl-chord WAV files locally in
 * `cacheDir/demo_vinyl/` so Demo Vinyl Crates play genuine musical audio through ExoPlayer
 * on empty devices or emulators without any network access.
 */
object DemoAudioSynthesizer {

    private const val SAMPLE_RATE = 22050
    private const val CHANNELS = 2
    private const val BITS_PER_SAMPLE = 16
    private const val DEMO_DIR_NAME = "demo_vinyl"
    private const val LOOP_DURATION_SEC = 14

    private val CHORD_PROGRESSIONS: List<List<DoubleArray>> = listOf(
        // Warm Fmaj9 -> Em7 -> Dm9 -> Cmaj9 (Late Night Lo-Fi Vinyl)
        listOf(
            doubleArrayOf(174.61, 220.00, 261.63, 329.63, 392.00),
            doubleArrayOf(164.81, 196.00, 246.94, 293.66, 392.00),
            doubleArrayOf(146.83, 220.00, 261.63, 329.63, 349.23),
            doubleArrayOf(130.81, 196.00, 246.94, 293.66, 329.63)
        ),
        // Velvety Ebmaj7 -> Cm9 -> Fm9 -> Bb13 (Smoky Jazz Lounge)
        listOf(
            doubleArrayOf(155.56, 196.00, 233.08, 293.66, 349.23),
            doubleArrayOf(130.81, 155.56, 196.00, 233.08, 293.66),
            doubleArrayOf(174.61, 207.65, 261.63, 311.13, 392.00),
            doubleArrayOf(116.54, 174.61, 207.65, 293.66, 349.23)
        ),
        // Golden Amaj7 -> F#m9 -> Dmaj7 -> E6/9 (Morning Sun Groove)
        listOf(
            doubleArrayOf(220.00, 277.18, 329.63, 415.30),
            doubleArrayOf(185.00, 220.00, 277.18, 329.63, 415.30),
            doubleArrayOf(146.83, 220.00, 277.18, 369.99),
            doubleArrayOf(164.81, 207.65, 246.94, 277.18, 369.99)
        ),
        // Nostalgic Gm9 -> C13 -> Fmaj7 -> Dm9 (Rainy Window Pressing)
        listOf(
            doubleArrayOf(196.00, 233.08, 293.66, 349.23, 440.00),
            doubleArrayOf(130.81, 220.00, 233.08, 293.66, 329.63),
            doubleArrayOf(174.61, 220.00, 261.63, 329.63),
            doubleArrayOf(146.83, 207.65, 261.63, 329.63, 349.23)
        )
    )

    /**
     * Ensures a playable local WAV file exists for [trackId] and returns its `file://` URI string.
     */
    fun ensureDemoWavUri(
        context: Context,
        trackId: Long,
        durationMs: Long,
        variantSeed: Int = (trackId and 0x7FFFFFFF).toInt()
    ): Pair<String, File> {
        val dir = File(context.cacheDir, DEMO_DIR_NAME).apply { mkdirs() }
        val target = File(dir, "demo_track_$trackId.wav")
        if (target.isFile && target.length() > 44L) {
            return Uri.fromFile(target).toString() to target
        }

        val durationSec = LOOP_DURATION_SEC
        val tmpFile = File(dir, "demo_track_$trackId.wav.tmp")
        synthesizeChordLoopWav(tmpFile, durationSec, variantSeed)
        if (!tmpFile.renameTo(target)) {
            tmpFile.copyTo(target, overwrite = true)
            tmpFile.delete()
        }
        return Uri.fromFile(target).toString() to target
    }

    private fun synthesizeChordLoopWav(outputFile: File, durationSec: Int, seed: Int) {
        val progression = CHORD_PROGRESSIONS[kotlin.math.abs(seed) % CHORD_PROGRESSIONS.size]
        val transposeFactor = when (kotlin.math.abs(seed / CHORD_PROGRESSIONS.size) % 3) {
            1 -> 1.059463 // +1 semitone
            2 -> 0.943874 // -1 semitone
            else -> 1.0
        }
        val totalFrames = SAMPLE_RATE * durationSec
        val chordFrames = (totalFrames / progression.size).coerceAtLeast(SAMPLE_RATE)
        val dataBytes = totalFrames * CHANNELS * (BITS_PER_SAMPLE / 8)

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(CHANNELS.toShort())
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * CHANNELS * (BITS_PER_SAMPLE / 8))
            putShort((CHANNELS * (BITS_PER_SAMPLE / 8)).toShort())
            putShort(BITS_PER_SAMPLE.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }

        // Gentle one-pole low-pass filter state for warm tape/vinyl character.
        var lpLeft = 0.0
        var lpRight = 0.0
        val lpAlpha = 0.22
        val phasesLeft = DoubleArray(5)
        val phasesRight = DoubleArray(5)
        val subPhaseInit = 0.0
        var subPhase = subPhaseInit
        var lastChordIdx = -1

        val buffer = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)

        BufferedOutputStream(FileOutputStream(outputFile), 16384).use { out ->
            out.write(header.array())

            for (frame in 0 until totalFrames) {
                val t = frame.toDouble() / SAMPLE_RATE
                val chordIdx = (frame / chordFrames).coerceAtMost(progression.lastIndex)
                val frameInChord = frame % chordFrames
                val chordT = frameInChord.toDouble() / SAMPLE_RATE

                if (chordIdx != lastChordIdx) {
                    lastChordIdx = chordIdx
                }

                val chord = progression[chordIdx]
                // Subtle wow/flutter tape pitch drift (~0.45 Hz)
                val wow = 1.0 + 0.0022 * sin(2.0 * PI * 0.45 * t)
                // Soft Rhodes-style attack & warm sustained decay
                val attack = (chordT / 0.045).coerceIn(0.0, 1.0)
                val release = ((chordFrames - frameInChord).toDouble() / (SAMPLE_RATE * 0.35))
                    .coerceIn(0.0, 1.0)
                val sustain = exp(-chordT * 0.32)
                val env = attack * (0.45 + 0.55 * sustain) * release

                // Gentle stereo tremolo (vintage suitcase electric piano feel)
                val tremL = 0.88 + 0.12 * sin(2.0 * PI * 2.1 * t)
                val tremR = 0.88 + 0.12 * sin(2.0 * PI * 2.1 * t + 0.9)

                var mixL = 0.0
                var mixR = 0.0
                val norm = 1.0 / (chord.size + 1.2)

                for (n in chord.indices) {
                    val freq = chord[n] * transposeFactor * wow
                    val detune = if (n % 2 == 0) 1.0018 else 0.9982
                    phasesLeft[n] += 2.0 * PI * freq / SAMPLE_RATE
                    phasesRight[n] += 2.0 * PI * (freq * detune) / SAMPLE_RATE
                    // Fundamental + soft warm 2nd harmonic
                    val voiceL = sin(phasesLeft[n]) + 0.14 * sin(2.0 * phasesLeft[n])
                    val voiceR = sin(phasesRight[n]) + 0.14 * sin(2.0 * phasesRight[n])
                    mixL += voiceL * norm
                    mixR += voiceR * norm
                }

                // Warm sub-bass root an octave below
                val rootFreq = chord[0] * 0.5 * transposeFactor
                subPhase += 2.0 * PI * rootFreq / SAMPLE_RATE
                val bass = sin(subPhase) * 0.24 * env

                // Master fade in/out so track loops/ends gracefully
                val masterFadeIn = (frame.toDouble() / (SAMPLE_RATE * 0.6)).coerceIn(0.0, 1.0)
                val masterFadeOut = ((totalFrames - frame).toDouble() / (SAMPLE_RATE * 1.4))
                    .coerceIn(0.0, 1.0)
                val masterGain = 0.52 * masterFadeIn * masterFadeOut

                val rawL = (mixL * env * tremL + bass) * masterGain
                val rawR = (mixR * env * tremR + bass) * masterGain

                lpLeft += lpAlpha * (rawL - lpLeft)
                lpRight += lpAlpha * (rawR - lpRight)

                val sampleL = (lpLeft.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                val sampleR = (lpRight.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()

                if (buffer.remaining() < 4) {
                    out.write(buffer.array(), 0, buffer.position())
                    buffer.clear()
                }
                buffer.putShort(sampleL)
                buffer.putShort(sampleR)
            }

            if (buffer.position() > 0) {
                out.write(buffer.array(), 0, buffer.position())
            }
        }
    }
}
