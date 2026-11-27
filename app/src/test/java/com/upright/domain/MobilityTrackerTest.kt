package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MobilityTrackerTest {

    @Test
    fun `sedentary timer triggers enforced walk break on medium and high strictness`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val preset = StrictnessProfiles.presetFor(StrictnessLevel.MEDIUM)
        val config = MobilityConfig(
            enabled = true,
            strictnessLevel = StrictnessLevel.MEDIUM,
            sedentaryLimitMinutes = preset.sedentaryLimitMinutes,
            walkBreakMinutes = preset.walkBreakMinutes,
            walkBreakStepGoal = preset.walkBreakStepGoal,
            enforceLockOverlay = preset.enforceLockOverlay,
            allowSnoozeOnBreak = preset.allowSnoozeOnBreak
        )

        // Initialize at t = 0 with 100 steps
        val init = tracker.evaluate(stepCount = 100f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        assertFalse(init.shouldStartWalkBreak)

        // Advance 59 minutes with < 25 steps -> not triggered yet
        now += 59 * 60_000L
        val beforeLimit = tracker.evaluate(stepCount = 110f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        assertFalse(beforeLimit.shouldStartWalkBreak)
        assertEquals(59, beforeLimit.sedentaryElapsedMinutes)

        // Reach 60 minutes -> starts walk break
        now += 60_000L
        val triggered = tracker.evaluate(stepCount = 110f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        assertTrue(triggered.shouldStartWalkBreak)
        assertTrue(triggered.isWalkBreakActive)
        assertTrue(triggered.enforceLockOverlay)
        assertEquals(120, triggered.walkBreakRemainingSeconds)
    }

    @Test
    fun `low strictness opens full-screen dismissible walk break by default`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val preset = StrictnessProfiles.presetFor(StrictnessLevel.LOW)
        val config = MobilityConfig(
            enabled = true,
            strictnessLevel = StrictnessLevel.LOW,
            sedentaryLimitMinutes = preset.sedentaryLimitMinutes,
            walkBreakMinutes = preset.walkBreakMinutes,
            enforceLockOverlay = preset.enforceLockOverlay,
            dismissHoldSeconds = preset.walkDismissHoldSeconds
        )

        tracker.evaluate(stepCount = 0f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        now += 90 * 60_000L
        val eval = tracker.evaluate(stepCount = 5f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)

        assertTrue(eval.shouldStartWalkBreak)
        assertTrue(eval.isWalkBreakActive)
        assertTrue(eval.enforceLockOverlay)
        assertEquals(0, eval.dismissHoldSeconds)
    }

    @Test
    fun `disabling full-screen break overlay emits soft walk nudge instead`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(
            enabled = true,
            strictnessLevel = StrictnessLevel.LOW,
            sedentaryLimitMinutes = 90,
            walkBreakMinutes = 2,
            enforceLockOverlay = false
        )

        tracker.evaluate(stepCount = 0f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        now += 90 * 60_000L
        val eval = tracker.evaluate(stepCount = 5f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)

        assertTrue(eval.shouldNotifyWalkNudge)
        assertFalse(eval.shouldStartWalkBreak)
        assertFalse(eval.isWalkBreakActive)
    }

    @Test
    fun `walking 25 or more steps resets sedentary elapsed timer`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(sedentaryLimitMinutes = 60, mobilityStepThreshold = 25)

        tracker.evaluate(stepCount = 500f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        now += 40 * 60_000L
        tracker.evaluate(stepCount = 510f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)

        now += 5 * 60_000L
        val afterWalk = tracker.evaluate(stepCount = 535f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        assertEquals(0, afterWalk.sedentaryElapsedMinutes)
        assertFalse(afterWalk.shouldStartWalkBreak)
    }

    @Test
    fun `hand-held phone tilts while sitting do not reset stationary duration`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(sedentaryLimitMinutes = 60, mobilityStepThreshold = 25)

        tracker.evaluate(stepCount = 500f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        repeat(6) {
            now += 60_000L
            tracker.evaluate(stepCount = 502f, movementDelta = 1.8f, isSleepOrAutoPaused = false, config = config)
        }

        val afterSittingWithTilts = tracker.evaluate(
            stepCount = 502f,
            movementDelta = 1.5f,
            isSleepOrAutoPaused = false,
            config = config
        )
        assertEquals(6, afterSittingWithTilts.sedentaryElapsedMinutes)
        assertEquals(360, afterSittingWithTilts.sedentaryElapsedSeconds)
    }

    @Test
    fun `sleep or auto-pause timeline clears sedentary tracking`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(sedentaryLimitMinutes = 45)

        tracker.evaluate(stepCount = 100f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        now += 40 * 60_000L

        val duringSleep = tracker.evaluate(stepCount = 100f, movementDelta = 0.01f, isSleepOrAutoPaused = true, config = config)
        assertEquals(0, duringSleep.sedentaryElapsedMinutes)
        assertFalse(duringSleep.shouldStartWalkBreak)

        now += 10 * 60_000L
        val afterSleep = tracker.evaluate(stepCount = 100f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        assertEquals(0, afterSleep.sedentaryElapsedMinutes)
    }

    @Test
    fun `prolonged screen off resets sedentary timer`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(sedentaryLimitMinutes = 60, screenOffResetMinutes = 20)

        tracker.evaluate(stepCount = 100f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        now += 50 * 60_000L
        tracker.evaluate(stepCount = 100f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)

        tracker.onScreenOff()
        now += 25 * 60_000L
        tracker.onScreenOn(config)

        val afterScreenOn = tracker.evaluate(stepCount = 100f, movementDelta = 0.02f, isSleepOrAutoPaused = false, config = config)
        assertEquals(0, afterScreenOn.sedentaryElapsedMinutes)
    }

    @Test
    fun `walk break completes when timer expires or step goal is met`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(
            sedentaryLimitMinutes = 60,
            walkBreakMinutes = 2,
            walkBreakStepGoal = 120,
            enforceLockOverlay = true
        )

        tracker.evaluate(stepCount = 1000f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        now += 60 * 60_000L
        val started = tracker.evaluate(stepCount = 1000f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        assertTrue(started.isWalkBreakActive)

        now += 60_000L
        val midBreak = tracker.evaluate(stepCount = 1060f, movementDelta = 0.5f, isSleepOrAutoPaused = false, config = config)
        assertTrue(midBreak.isWalkBreakActive)
        assertEquals(60, midBreak.walkBreakStepsWalked)
        assertEquals(60, midBreak.walkBreakRemainingSeconds)

        // Reach 120 steps early -> completes break
        now += 30_000L
        val completed = tracker.evaluate(stepCount = 1125f, movementDelta = 0.6f, isSleepOrAutoPaused = false, config = config)
        assertFalse(completed.isWalkBreakActive)
        assertTrue(completed.walkBreakCompleted)
        assertEquals(0, completed.sedentaryElapsedMinutes)
    }

    @Test
    fun `walk break crossing limit while locked delays until unlock grace finishes when still stationary`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(
            sedentaryLimitMinutes = 60,
            enforceLockOverlay = true,
            screenOffResetMinutes = 20,
            unlockGraceSeconds = 30
        )

        tracker.evaluate(stepCount = 200f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        now += 50 * 60_000L
        tracker.evaluate(stepCount = 204f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)

        // Lock for 15m (< 20m reset), so total stationary reaches 65m while locked
        tracker.onScreenOff()
        now += 15 * 60_000L
        tracker.onScreenOn(config)

        // Immediate unlock poll sits inside 30s grace window (no sudden break overlay)
        val atUnlock = tracker.evaluate(stepCount = 205f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        assertFalse(atUnlock.shouldStartWalkBreak)
        assertFalse(atUnlock.isWalkBreakActive)
        assertEquals(65, atUnlock.sedentaryElapsedMinutes)

        // Still inside grace window at +20s
        now += 20_000L
        val midGrace = tracker.evaluate(stepCount = 206f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        assertFalse(midGrace.shouldStartWalkBreak)

        // Once 30s grace elapses with no sufficient walking, delayed walk break begins
        now += 15_000L
        val afterGrace = tracker.evaluate(stepCount = 206f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        assertTrue(afterGrace.shouldStartWalkBreak)
        assertTrue(afterGrace.isWalkBreakActive)
    }

    @Test
    fun `steps walked while screen off cancel pending delayed walk break upon unlock`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(
            sedentaryLimitMinutes = 60,
            mobilityStepThreshold = 25,
            screenOffResetMinutes = 20,
            unlockGraceSeconds = 30
        )

        tracker.evaluate(stepCount = 100f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        now += 55 * 60_000L
        tracker.evaluate(stepCount = 105f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)

        tracker.onScreenOff()
        now += 10 * 60_000L
        tracker.onScreenOn(config)

        // User walked 40 steps while phone was locked
        val onUnlockAfterWalk = tracker.evaluate(stepCount = 140f, movementDelta = 0.2f, isSleepOrAutoPaused = false, config = config)
        assertFalse(onUnlockAfterWalk.shouldStartWalkBreak)
        assertEquals(0, onUnlockAfterWalk.sedentaryElapsedMinutes)

        now += 35_000L
        val afterGrace = tracker.evaluate(stepCount = 142f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        assertFalse(afterGrace.shouldStartWalkBreak)
    }

    @Test
    fun `locking and unlocking during active walk break pauses timer and re-opens dialog`() {
        var now = 0L
        val tracker = MobilityTracker(timeProvider = { now })
        val config = MobilityConfig(
            sedentaryLimitMinutes = 60,
            walkBreakMinutes = 2,
            walkBreakStepGoal = 120,
            enforceLockOverlay = true,
            dismissHoldSeconds = 10
        )

        tracker.evaluate(stepCount = 300f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        now += 60 * 60_000L
        val started = tracker.evaluate(stepCount = 300f, movementDelta = 0.01f, isSleepOrAutoPaused = false, config = config)
        assertTrue(started.isWalkBreakActive)
        assertEquals(120, started.walkBreakRemainingSeconds)
        assertEquals(10, started.dismissHoldSeconds)

        // Advance 30s -> 90s remaining, then lock phone for 5 minutes without walking
        now += 30_000L
        tracker.onScreenOff()
        now += 5 * 60_000L
        tracker.onScreenOn(config)

        val resumed = tracker.resumeActiveBreakSnapshot(config)
        assertTrue(resumed != null && resumed.isWalkBreakActive)
        assertEquals(90, resumed!!.walkBreakRemainingSeconds)

        // Taking steps while locked still completes the active break on unlock
        val afterSteps = tracker.evaluate(stepCount = 430f, movementDelta = 0.5f, isSleepOrAutoPaused = false, config = config)
        assertFalse(afterSteps.isWalkBreakActive)
        assertTrue(afterSteps.walkBreakCompleted)
    }
}
