package dev.platter.vinyl.ui.turntable

import dev.platter.vinyl.model.RpmSpeed
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToLong

/**
 * Pure Kotlin turntable kinematics & geometry math.
 * Zero Android/Compose dependencies so every formula is directly JVM unit-testable.
 */
object TurntableMath {

    /** Resting angle (degrees) when the tonearm is lifted on its cradle beside the platter. */
    const val PARKED_ANGLE_DEG = 4f

    /** Tonearm angle (degrees) over the outer lead-in groove (`progress = 0f`). */
    const val OUTER_GROOVE_ANGLE_DEG = 22f

    /** Tonearm angle (degrees) over the inner runout groove (`progress = 1f`). */
    const val INNER_GROOVE_ANGLE_DEG = 44f

    /** Minimum & maximum pitch adjustment percentage supported by the fader. */
    const val MIN_PITCH_PERCENT = -8f
    const val MAX_PITCH_PERCENT = 8f

    /** Default playback seek sensitivity when scratching the platter by one full 360° revolution. */
    const val DEFAULT_SCRATCH_MS_PER_REV = 2400f

    /** Computes actual platter RPM taking pitch adjustment (`-8%..+8%`) into account. */
    fun effectiveRpm(rpmSpeed: RpmSpeed, pitchPercent: Float = 0f): Float {
        val clampedPitch = pitchPercent.coerceIn(MIN_PITCH_PERCENT, MAX_PITCH_PERCENT)
        return rpmSpeed.rpm * (1f + clampedPitch / 100f)
    }

    /**
     * Angular velocity in degrees per second (`1 RPM = 6°/s`).
     * At 33⅓ RPM and 0% pitch: `200°/s`. At 45 RPM and 0% pitch: `270°/s`.
     */
    fun angularVelocityDegPerSec(rpmSpeed: RpmSpeed, pitchPercent: Float = 0f): Float {
        return effectiveRpm(rpmSpeed, pitchPercent) * 6f
    }

    /**
     * Maps normalized playback progress (`0f..1f`) to the logical tonearm sweep angle.
     * When [isPlaying] (or [isNeedleDropped]) is false, returns [PARKED_ANGLE_DEG].
     */
    fun tonearmAngleForProgress(
        progress: Float,
        isPlaying: Boolean,
        isNeedleDropped: Boolean = isPlaying
    ): Float {
        if (!isNeedleDropped) return PARKED_ANGLE_DEG
        val clamped = progress.coerceIn(0f, 1f)
        return OUTER_GROOVE_ANGLE_DEG + clamped * (INNER_GROOVE_ANGLE_DEG - OUTER_GROOVE_ANGLE_DEG)
    }

    /** Inverse mapping from a dropped tonearm angle (degrees) back to clamped progress `0f..1f`. */
    fun progressForTonearmAngle(angleDeg: Float): Float {
        val span = INNER_GROOVE_ANGLE_DEG - OUTER_GROOVE_ANGLE_DEG
        if (span <= 0f) return 0f
        return ((angleDeg - OUTER_GROOVE_ANGLE_DEG) / span).coerceIn(0f, 1f)
    }

    /** Polar angle (radians in `[-π, π]`) from platter center to a touch offset `(dx, dy)`. */
    fun polarAngleRad(dx: Float, dy: Float): Float = atan2(dy.toDouble(), dx.toDouble()).toFloat()

    /**
     * Wraps an angular delta (radians) into `[-π, π]` so crossing the `-π / +π` seam
     * while scratching the vinyl NEVER produces a sudden seek spike.
     */
    fun normalizeAngleDeltaRad(deltaRad: Float): Float {
        val twoPi = (2.0 * PI).toFloat()
        var wrapped = deltaRad
        while (wrapped > PI.toFloat()) wrapped -= twoPi
        while (wrapped < -PI.toFloat()) wrapped += twoPi
        return wrapped
    }

    /**
     * Computes signed seek delta (milliseconds) between two consecutive platter touch angles.
     * Positive (clockwise in screen space) seeks forward; negative (counter-clockwise) rewinds.
     */
    fun scratchDeltaMs(
        prevAngleRad: Float,
        currAngleRad: Float,
        msPerRevolution: Float = DEFAULT_SCRATCH_MS_PER_REV
    ): Long {
        val deltaRad = normalizeAngleDeltaRad(currAngleRad - prevAngleRad)
        val revolutions = deltaRad / (2.0 * PI).toFloat()
        return (revolutions * msPerRevolution).roundToLong()
    }

    /**
     * Maps a radial touch distance on the vinyl disc into clamped playback progress `0f..1f`.
     * Outer groove edge maps to `0f`; inner runout groove adjacent to the paper label maps to `1f`.
     */
    fun progressForGrooveRadius(
        distanceFromCenter: Float,
        outerGrooveRadius: Float,
        innerGrooveRadius: Float
    ): Float {
        val span = outerGrooveRadius - innerGrooveRadius
        if (span <= 0f) return 0f
        return ((outerGrooveRadius - distanceFromCenter) / span).coerceIn(0f, 1f)
    }

    /** Normalizes any angle in degrees into `[0f, 360f)`. */
    fun normalizeDegrees360(degrees: Float): Float {
        val mod = degrees % 360f
        return if (mod < 0f) mod + 360f else mod
    }

    /** Formats duration in milliseconds as tabular `m:ss` or `h:mm:ss`. */
    fun formatTimecode(ms: Long): String {
        val safeSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val hours = safeSeconds / 3600L
        val minutes = (safeSeconds % 3600L) / 60L
        val seconds = safeSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }

    /**
     * Classifies a vertical swipe gesture on the full-screen turntable deck:
     * - Swipe down (`totalDragY >= thresholdPx`) -> [DeckVerticalGesture.CLOSE_PLAYER]
     * - Swipe up from bottom-right corner (`x >= 60%`, `y >= 65%`) -> [DeckVerticalGesture.OPEN_QUEUE]
     * - Swipe up anywhere else -> [DeckVerticalGesture.SHOW_LYRICS]
     */
    fun classifyDeckVerticalGesture(
        startX: Float,
        startY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        totalDragY: Float,
        thresholdPx: Float
    ): DeckVerticalGesture {
        if (thresholdPx <= 0f) return DeckVerticalGesture.NONE
        return when {
            totalDragY >= thresholdPx -> DeckVerticalGesture.CLOSE_PLAYER
            totalDragY <= -thresholdPx -> {
                val inBottomRight = viewportWidth > 0f && viewportHeight > 0f &&
                    startX >= viewportWidth * 0.60f &&
                    startY >= viewportHeight * 0.65f
                if (inBottomRight) DeckVerticalGesture.OPEN_QUEUE else DeckVerticalGesture.SHOW_LYRICS
            }
            else -> DeckVerticalGesture.NONE
        }
    }
}

/** Tactile vertical gesture outcomes on the full-screen turntable deck. */
enum class DeckVerticalGesture {
    NONE,
    CLOSE_PLAYER,
    SHOW_LYRICS,
    OPEN_QUEUE
}
