package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrictnessLevelTest {

    @Test
    fun `strictness presets tighten posture and mobility enforcement from LOW to HIGH`() {
        val low = StrictnessProfiles.presetFor(StrictnessLevel.LOW)
        val medium = StrictnessProfiles.presetFor(StrictnessLevel.MEDIUM)
        val high = StrictnessProfiles.presetFor(StrictnessLevel.HIGH)

        assertTrue(low.neutralPitchDegrees < medium.neutralPitchDegrees)
        assertTrue(medium.neutralPitchDegrees < high.neutralPitchDegrees)
        assertTrue(low.nudgeTriggerSeconds > medium.nudgeTriggerSeconds)
        assertTrue(medium.nudgeTriggerSeconds > high.nudgeTriggerSeconds)
        assertTrue(low.sedentaryLimitMinutes > medium.sedentaryLimitMinutes)
        assertTrue(medium.sedentaryLimitMinutes > high.sedentaryLimitMinutes)

        assertTrue(low.enforceLockOverlay)
        assertEquals(0, low.walkDismissHoldSeconds)
        assertTrue(low.allowSnoozeOnBreak)
        assertTrue(medium.enforceLockOverlay)
        assertTrue(medium.allowSnoozeOnBreak)
        assertEquals(5, medium.walkDismissHoldSeconds)
        assertTrue(high.enforceLockOverlay)
        assertFalse(high.allowSnoozeOnBreak)
        assertEquals(10, high.walkDismissHoldSeconds)
        assertEquals(3, high.walkBreakMinutes)
    }
}
