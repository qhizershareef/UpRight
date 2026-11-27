package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WellnessMicroHabitTrackerTest {

    @Test
    fun `20-20-20 guard triggers after configured continuous screen minutes and restarts window`() {
        var now = 1_000L
        val tracker = WellnessMicroHabitTracker { now }
        val config = WellnessConfig(eyeStrainIntervalMinutes = 20)

        val initial = tracker.evaluate(
            ambientLux = null,
            isTiltedDownward = false,
            isContextExcludedOrPaused = false,
            config = config
        )
        assertFalse(initial.shouldTriggerEyeBreakNudge)
        assertEquals(0, initial.continuousScreenMinutes)

        now += 19 * 60_000L
        val before = tracker.evaluate(
            ambientLux = null,
            isTiltedDownward = false,
            isContextExcludedOrPaused = false,
            config = config
        )
        assertFalse(before.shouldTriggerEyeBreakNudge)
        assertEquals(19, before.continuousScreenMinutes)

        now += 60_000L
        val atThreshold = tracker.evaluate(
            ambientLux = null,
            isTiltedDownward = false,
            isContextExcludedOrPaused = false,
            config = config
        )
        assertTrue(atThreshold.shouldTriggerEyeBreakNudge)

        // Immediately afterwards, next cycle starts cleanly without re-firing.
        now += 10_000L
        val afterReset = tracker.evaluate(
            ambientLux = null,
            isTiltedDownward = false,
            isContextExcludedOrPaused = false,
            config = config
        )
        assertFalse(afterReset.shouldTriggerEyeBreakNudge)
        assertEquals(0, afterReset.continuousScreenMinutes)
    }

    @Test
    fun `prolonged screen off resets eye timer while brief screen off preserves progress`() {
        var now = 0L
        val tracker = WellnessMicroHabitTracker { now }
        val config = WellnessConfig(
            eyeStrainIntervalMinutes = 20,
            eyeStrainResetScreenOffMinutes = 5
        )

        tracker.evaluate(ambientLux = null, isTiltedDownward = false, isContextExcludedOrPaused = false, config = config)
        now += 15 * 60_000L
        tracker.onScreenOff()
        now += 2 * 60_000L // Brief 2-minute lock
        tracker.onScreenOn(config)

        now += 5 * 60_000L // Elapsed since initial start is now 22m
        val afterBriefOff = tracker.evaluate(
            ambientLux = null,
            isTiltedDownward = false,
            isContextExcludedOrPaused = false,
            config = config
        )
        assertTrue(afterBriefOff.shouldTriggerEyeBreakNudge)

        tracker.onScreenOff()
        now += 6 * 60_000L // Prolonged 6-minute lock resets eye timer
        tracker.onScreenOn(config)

        val afterLongOff = tracker.evaluate(
            ambientLux = null,
            isTiltedDownward = false,
            isContextExcludedOrPaused = false,
            config = config
        )
        assertFalse(afterLongOff.shouldTriggerEyeBreakNudge)
        assertEquals(0, afterLongOff.continuousScreenMinutes)
    }

    @Test
    fun `low-light tilt guard requires consecutive dim tilted samples and honors cooldown`() {
        var now = 10_000L
        val tracker = WellnessMicroHabitTracker { now }
        val config = WellnessConfig(
            eyeStrainEnabled = false,
            lowLightGuardEnabled = true,
            lowLightThresholdLux = 5.0f,
            lowLightConsecutiveSamples = 3,
            lowLightCooldownMinutes = 30
        )

        // Two dim tilted polls do not trigger yet
        assertFalse(tracker.evaluate(2.0f, true, false, config).shouldTriggerLowLightNudge)
        assertFalse(tracker.evaluate(3.5f, true, false, config).shouldTriggerLowLightNudge)

        // Upright posture resets streak
        assertFalse(tracker.evaluate(2.0f, false, false, config).shouldTriggerLowLightNudge)

        // Now 3 consecutive dim tilted polls trigger once
        assertFalse(tracker.evaluate(4.0f, true, false, config).shouldTriggerLowLightNudge)
        assertFalse(tracker.evaluate(2.5f, true, false, config).shouldTriggerLowLightNudge)
        assertTrue(tracker.evaluate(1.2f, true, false, config).shouldTriggerLowLightNudge)

        // Inside 30m cooldown it remains suppressed
        now += 10 * 60_000L
        repeat(3) {
            assertFalse(tracker.evaluate(1.0f, true, false, config).shouldTriggerLowLightNudge)
        }

        // After 30m cooldown elapses it can trigger again after 3 consecutive samples
        now += 25 * 60_000L
        assertFalse(tracker.evaluate(1.0f, true, false, config).shouldTriggerLowLightNudge)
        assertFalse(tracker.evaluate(1.0f, true, false, config).shouldTriggerLowLightNudge)
        assertTrue(tracker.evaluate(1.0f, true, false, config).shouldTriggerLowLightNudge)
    }

    @Test
    fun `paused or excluded context suppresses eye and low-light alerts`() {
        var now = 0L
        val tracker = WellnessMicroHabitTracker { now }
        val config = WellnessConfig()

        now = 25 * 60_000L
        val eval = tracker.evaluate(
            ambientLux = 0.5f,
            isTiltedDownward = true,
            isContextExcludedOrPaused = true,
            config = config
        )
        assertFalse(eval.shouldTriggerEyeBreakNudge)
        assertFalse(eval.shouldTriggerLowLightNudge)
        assertEquals(0, eval.continuousScreenMinutes)
    }

    @Test
    fun `stretch guide rotates through distinct cues across break intervals`() {
        val titles = listOf(0, 30, 60, 90).map { WalkBreakStretchGuide.cueForBreakProgress(it).title }
        assertEquals(4, titles.distinct().size)
        assertEquals(titles.first(), WalkBreakStretchGuide.cueForBreakProgress(120).title)
    }
}
