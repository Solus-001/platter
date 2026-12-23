package dev.platter.vinyl.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.util.Log
import androidx.media3.common.C
import dev.platter.vinyl.model.EqState
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Hardware DSP wrapper binding Android [Equalizer] and [BassBoost] to ExoPlayer's
 * `audioSessionId`.
 *
 * Every FX operation is wrapped safely so emulators or devices lacking audio effect engines
 * still retain full UI state without crashing or interrupting playback.
 */
class AudioLabDsp {

    private companion object {
        const val TAG = "AudioLabDsp"
    }

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var lastEqState: EqState? = null

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (attachedSessionId == audioSessionId && (equalizer != null || bassBoost != null)) return

        releaseEffects()
        attachedSessionId = audioSessionId

        try {
            equalizer = Equalizer(0, audioSessionId)
        } catch (t: Throwable) {
            Log.w(TAG, "Hardware Equalizer unavailable on session $audioSessionId: ${t.message}")
            equalizer = null
        }

        try {
            bassBoost = BassBoost(0, audioSessionId)
        } catch (t: Throwable) {
            Log.w(TAG, "Hardware BassBoost unavailable on session $audioSessionId: ${t.message}")
            bassBoost = null
        }

        lastEqState?.let { apply(it) }
    }

    fun apply(eqState: EqState) {
        lastEqState = eqState
        applyEqualizer(eqState)
        applyBassBoost(eqState)
    }

    fun release() {
        releaseEffects()
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    private fun applyEqualizer(eqState: EqState) {
        val eq = equalizer ?: return
        try {
            eq.enabled = eqState.enabled
            if (!eqState.enabled) return

            val hwBandCount = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            if (hwBandCount <= 0 || range == null || range.size < 2) return
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            val uiBands = eqState.bands.sortedBy { it.centerFreqHz }
            if (uiBands.isEmpty()) return

            for (hwIdx in 0 until hwBandCount) {
                val band = hwIdx.toShort()
                val hwCenterHz = (eq.getCenterFreq(band) / 1000).coerceAtLeast(1)
                val targetDb = interpolateGainDb(hwCenterHz, uiBands.map { it.centerFreqHz to it.levelDb })
                val targetMb = (targetDb * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(band, targetMb)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to apply equalizer state: ${t.message}")
        }
    }

    private fun applyBassBoost(eqState: EqState) {
        val boost = bassBoost ?: return
        try {
            val active = eqState.enabled && eqState.bassBoostStrength > 0.005f
            boost.enabled = active
            if (active && boost.strengthSupported) {
                val strength = (eqState.bassBoostStrength.coerceIn(0f, 1f) * 1000f)
                    .roundToInt()
                    .coerceIn(0, 1000)
                    .toShort()
                boost.setStrength(strength)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to apply bass boost: ${t.message}")
        }
    }

    private fun interpolateGainDb(
        targetFreqHz: Int,
        points: List<Pair<Int, Float>>
    ): Float {
        if (points.size == 1) return points.first().second
        if (targetFreqHz <= points.first().first) return points.first().second
        if (targetFreqHz >= points.last().first) return points.last().second

        val logTarget = ln(targetFreqHz.toDouble())
        for (i in 0 until points.lastIndex) {
            val (f0, g0) = points[i]
            val (f1, g1) = points[i + 1]
            if (targetFreqHz in f0..f1) {
                if (abs(f1 - f0) == 0) return g0
                val log0 = ln(f0.coerceAtLeast(1).toDouble())
                val log1 = ln(f1.coerceAtLeast(1).toDouble())
                val t = ((logTarget - log0) / (log1 - log0)).toFloat().coerceIn(0f, 1f)
                return g0 + (g1 - g0) * t
            }
        }
        return 0f
    }

    private fun releaseEffects() {
        try {
            equalizer?.release()
        } catch (_: Throwable) {
        } finally {
            equalizer = null
        }

        try {
            bassBoost?.release()
        } catch (_: Throwable) {
        } finally {
            bassBoost = null
        }
    }
}
