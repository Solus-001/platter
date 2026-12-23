package dev.platter.vinyl

import dev.platter.vinyl.model.RpmSpeed
import dev.platter.vinyl.ui.turntable.DeckVerticalGesture
import dev.platter.vinyl.ui.turntable.TurntableMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class TurntableMathTest {

    @Test
    fun effectiveRpm_andAngularVelocity_withPitchBounds() {
        assertEquals(33.333f, TurntableMath.effectiveRpm(RpmSpeed.RPM_33, 0f), 0.001f)
        assertEquals(45.0f, TurntableMath.effectiveRpm(RpmSpeed.RPM_45, 0f), 0.001f)

        // 1 RPM = 6 deg/sec => 33.333 RPM = 200 deg/sec, 45 RPM = 270 deg/sec
        assertEquals(200.0f, TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_33, 0f), 0.01f)
        assertEquals(270.0f, TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_45, 0f), 0.01f)

        // Pitch -8%..+8%
        assertEquals(200.0f * 0.92f, TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_33, -8f), 0.02f)
        assertEquals(200.0f * 1.08f, TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_33, 8f), 0.02f)
        assertEquals(270.0f * 1.08f, TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_45, 8f), 0.02f)

        // Beyond -8%..+8% must clamp
        assertEquals(
            TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_33, -8f),
            TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_33, -25f),
            0.001f
        )
        assertEquals(
            TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_45, 8f),
            TurntableMath.angularVelocityDegPerSec(RpmSpeed.RPM_45, 50f),
            0.001f
        )
    }

    @Test
    fun tonearmAngleInterpolation_parkedOuterMidInnerAndInverse() {
        assertEquals(
            TurntableMath.PARKED_ANGLE_DEG,
            TurntableMath.tonearmAngleForProgress(0.5f, isPlaying = false),
            0.001f
        )
        assertEquals(
            TurntableMath.OUTER_GROOVE_ANGLE_DEG,
            TurntableMath.tonearmAngleForProgress(0f, isPlaying = true),
            0.001f
        )
        assertEquals(
            TurntableMath.INNER_GROOVE_ANGLE_DEG,
            TurntableMath.tonearmAngleForProgress(1f, isPlaying = true),
            0.001f
        )

        val midAngle = TurntableMath.tonearmAngleForProgress(0.5f, isPlaying = true)
        assertEquals(
            (TurntableMath.OUTER_GROOVE_ANGLE_DEG + TurntableMath.INNER_GROOVE_ANGLE_DEG) / 2f,
            midAngle,
            0.001f
        )

        // Clamping out-of-range progress
        assertEquals(
            TurntableMath.OUTER_GROOVE_ANGLE_DEG,
            TurntableMath.tonearmAngleForProgress(-0.3f, isPlaying = true),
            0.001f
        )
        assertEquals(
            TurntableMath.INNER_GROOVE_ANGLE_DEG,
            TurntableMath.tonearmAngleForProgress(1.8f, isPlaying = true),
            0.001f
        )

        // Needle dropped while paused still tracks groove
        assertEquals(midAngle, TurntableMath.tonearmAngleForProgress(0.5f, isPlaying = false, isNeedleDropped = true), 0.001f)

        // Inverse mapping
        assertEquals(0f, TurntableMath.progressForTonearmAngle(TurntableMath.PARKED_ANGLE_DEG), 0.001f)
        assertEquals(0f, TurntableMath.progressForTonearmAngle(TurntableMath.OUTER_GROOVE_ANGLE_DEG), 0.001f)
        assertEquals(0.5f, TurntableMath.progressForTonearmAngle(midAngle), 0.001f)
        assertEquals(1f, TurntableMath.progressForTonearmAngle(TurntableMath.INNER_GROOVE_ANGLE_DEG), 0.001f)
        assertEquals(1f, TurntableMath.progressForTonearmAngle(65f), 0.001f)
    }

    @Test
    fun polarScratchDelta_handlesPiWrapAroundSmoothly() {
        val pi = PI.toFloat()
        // Crossing from +pi - 0.1 to -pi + 0.1 is a small clockwise move of +0.2 rad
        val cwDelta = TurntableMath.normalizeAngleDeltaRad((-pi + 0.1f) - (pi - 0.1f))
        assertEquals(0.2f, cwDelta, 0.001f)

        // Crossing from -pi + 0.1 to +pi - 0.1 is a small counter-clockwise move of -0.2 rad
        val ccwDelta = TurntableMath.normalizeAngleDeltaRad((pi - 0.1f) - (-pi + 0.1f))
        assertEquals(-0.2f, ccwDelta, 0.001f)

        val msCw = TurntableMath.scratchDeltaMs(pi - 0.1f, -pi + 0.1f, msPerRevolution = 2400f)
        val msCcw = TurntableMath.scratchDeltaMs(-pi + 0.1f, pi - 0.1f, msPerRevolution = 2400f)
        assertTrue("Expected positive forward scratch delta, got $msCw", msCw > 0L && msCw < 200L)
        assertTrue("Expected negative rewind scratch delta, got $msCcw", msCcw < 0L && msCcw > -200L)
        assertEquals(0L, msCw + msCcw)

        // Quarter turn clockwise
        val quarter = TurntableMath.scratchDeltaMs(0f, pi / 2f, msPerRevolution = 2400f)
        assertEquals(600L, quarter)

        // Polar angle sanity
        assertEquals(0f, TurntableMath.polarAngleRad(1f, 0f), 0.001f)
        assertEquals(pi / 2f, TurntableMath.polarAngleRad(0f, 1f), 0.001f)
        assertTrue(abs(abs(TurntableMath.polarAngleRad(-1f, 0f)) - pi) < 0.001f)
    }

    @Test
    fun dropToSeekGrooveRadius_clampsBounds() {
        val outer = 100f
        val inner = 40f

        assertEquals(0f, TurntableMath.progressForGrooveRadius(120f, outer, inner), 0.001f)
        assertEquals(0f, TurntableMath.progressForGrooveRadius(100f, outer, inner), 0.001f)
        assertEquals(0.5f, TurntableMath.progressForGrooveRadius(70f, outer, inner), 0.001f)
        assertEquals(1f, TurntableMath.progressForGrooveRadius(40f, outer, inner), 0.001f)
        assertEquals(1f, TurntableMath.progressForGrooveRadius(10f, outer, inner), 0.001f)
        // Degenerate radius span returns 0f safely
        assertEquals(0f, TurntableMath.progressForGrooveRadius(50f, 40f, 40f), 0.001f)
    }

    @Test
    fun normalizeDegreesAndFormatTimecode() {
        assertEquals(0f, TurntableMath.normalizeDegrees360(360f), 0.001f)
        assertEquals(270f, TurntableMath.normalizeDegrees360(-90f), 0.001f)
        assertEquals(45f, TurntableMath.normalizeDegrees360(765f), 0.001f)

        assertEquals("0:00", TurntableMath.formatTimecode(-500L))
        assertEquals("0:42", TurntableMath.formatTimecode(42_000L))
        assertEquals("3:54", TurntableMath.formatTimecode(234_000L))
        assertEquals("1:02:05", TurntableMath.formatTimecode(3_725_000L))
    }

    @Test
    fun classifyDeckVerticalGesture_coversCloseLyricsQueueAndBelowThreshold() {
        val width = 412f
        val height = 915f
        val threshold = 80f

        // Below threshold -> NONE
        assertEquals(
            DeckVerticalGesture.NONE,
            TurntableMath.classifyDeckVerticalGesture(200f, 500f, width, height, totalDragY = 40f, thresholdPx = threshold)
        )
        assertEquals(
            DeckVerticalGesture.NONE,
            TurntableMath.classifyDeckVerticalGesture(200f, 500f, width, height, totalDragY = -79f, thresholdPx = threshold)
        )

        // Swipe down anywhere -> CLOSE_PLAYER
        assertEquals(
            DeckVerticalGesture.CLOSE_PLAYER,
            TurntableMath.classifyDeckVerticalGesture(200f, 300f, width, height, totalDragY = 120f, thresholdPx = threshold)
        )

        // Swipe up outside bottom-right corner -> SHOW_LYRICS
        assertEquals(
            DeckVerticalGesture.SHOW_LYRICS,
            TurntableMath.classifyDeckVerticalGesture(200f, 650f, width, height, totalDragY = -120f, thresholdPx = threshold)
        )
        assertEquals(
            DeckVerticalGesture.SHOW_LYRICS,
            TurntableMath.classifyDeckVerticalGesture(350f, 400f, width, height, totalDragY = -120f, thresholdPx = threshold)
        )

        // Swipe up from bottom-right corner (x >= 60%, y >= 65%) -> OPEN_QUEUE
        assertEquals(
            DeckVerticalGesture.OPEN_QUEUE,
            TurntableMath.classifyDeckVerticalGesture(width * 0.65f, height * 0.70f, width, height, totalDragY = -120f, thresholdPx = threshold)
        )
        assertEquals(
            DeckVerticalGesture.OPEN_QUEUE,
            TurntableMath.classifyDeckVerticalGesture(width * 0.60f, height * 0.65f, width, height, totalDragY = -80f, thresholdPx = threshold)
        )
    }
}
