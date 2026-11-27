package com.upright.domain

import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostureEvaluatorTest {

    @Test
    fun `pitch math computes expected angles from gravity vector`() {
        val upright = SensorMath.calculatePitchDegrees(GravityVector(0f, 9.81f, 0f))
        assertEquals(90f, upright, 0.1f)

        val flat = SensorMath.calculatePitchDegrees(GravityVector(0f, 0f, 9.81f))
        assertEquals(0f, flat, 0.1f)

        val half = 9.81f / sqrt(2f)
        val fortyFive = SensorMath.calculatePitchDegrees(GravityVector(0f, half, half))
        assertEquals(45f, fortyFive, 0.1f)

        val downwardThirty = SensorMath.calculatePitchDegrees(
            GravityVector(0f, 9.81f * 0.5f, 9.81f * 0.8660254f)
        )
        assertEquals(30f, downwardThirty, 0.2f)
    }

    @Test
    fun `pitch math computes expected angles from rotation vector`() {
        val halfAngle = Math.toRadians(45.0)
        val qx = sin(halfAngle).toFloat()
        val uprightPitch = SensorMath.calculatePitchFromRotationVector(x = qx, y = 0f, z = 0f)
        assertEquals(90f, uprightPitch, 0.2f)

        val halfThirty = Math.toRadians(15.0)
        val tiltedPitch = SensorMath.calculatePitchFromRotationVector(
            x = sin(halfThirty).toFloat(),
            y = 0f,
            z = 0f
        )
        assertEquals(30f, tiltedPitch, 0.2f)

        val overheadGravity = SensorMath.gravityFromRotationVector(x = 1f, y = 0f, z = 0f, w = 0f)
        assertTrue(overheadGravity.gz < -5.0f)
    }

    @Test
    fun `rolling window accumulates concerning samples and triggers alert at threshold`() {
        var now = 1_000_000L
        val config = PostureConfig(
            neutralPitchThresholdDegrees = 40f,
            samplingIntervalSeconds = 10,
            windowDurationMinutes = 1,
            alertRatioThreshold = 0.65f,
            cooldownMinutes = 5
        )
        val evaluator = PostureEvaluator(config = config, timeProvider = { now })

        val badGravity = GravityVector(0f, 4.0f, 8.9f)
        val goodGravity = GravityVector(0f, 8.5f, 4.9f)

        repeat(2) {
            now += 10_000L
            val res = evaluator.evaluateGravity(goodGravity)
            assertFalse(res.shouldTriggerAlert)
        }
        repeat(3) {
            now += 10_000L
            val res = evaluator.evaluateGravity(badGravity)
            assertFalse(res.shouldTriggerAlert)
            assertEquals(SampleClassification.CONCERNING, res.classification)
        }

        now += 10_000L
        val triggerRes = evaluator.evaluateGravity(badGravity)
        assertTrue(triggerRes.shouldTriggerAlert)
        assertEquals(EvaluatorState.COOLDOWN, triggerRes.state)
        assertEquals(4, triggerRes.concerningCount)
        assertTrue(triggerRes.averageWindowPitchDegrees < 40f)
    }

    @Test
    fun `cooldown suppresses repeated alerts until cooldown period expires`() {
        var now = 0L
        val config = PostureConfig(
            samplingIntervalSeconds = 10,
            windowDurationMinutes = 1,
            alertRatioThreshold = 0.65f,
            cooldownMinutes = 5
        )
        val evaluator = PostureEvaluator(config = config, timeProvider = { now })
        val badGravity = GravityVector(0f, 3.0f, 9.3f)

        repeat(4) {
            now += 10_000L
            evaluator.evaluateGravity(badGravity)
        }
        assertEquals(EvaluatorState.COOLDOWN, evaluator.currentState())

        repeat(10) {
            now += 20_000L
            val res = evaluator.evaluateGravity(badGravity)
            assertFalse(res.shouldTriggerAlert)
            assertEquals(EvaluatorState.COOLDOWN, res.state)
        }

        now = 340_000L
        assertEquals(EvaluatorState.MONITORING, evaluator.currentState())

        repeat(3) {
            now += 10_000L
            assertFalse(evaluator.evaluateGravity(badGravity).shouldTriggerAlert)
        }
        now += 10_000L
        assertTrue(evaluator.evaluateGravity(badGravity).shouldTriggerAlert)
    }

    @Test
    fun `buffer resets after screen off longer than 60 seconds`() {
        var now = 100_000L
        val config = PostureConfig(
            samplingIntervalSeconds = 10,
            windowDurationMinutes = 1,
            alertRatioThreshold = 0.65f,
            screenOffResetSeconds = 60
        )
        val evaluator = PostureEvaluator(config = config, timeProvider = { now })
        val badGravity = GravityVector(0f, 3.5f, 9.1f)

        repeat(3) {
            now += 10_000L
            assertFalse(evaluator.evaluateGravity(badGravity).shouldTriggerAlert)
        }

        evaluator.onScreenOff()
        now += 30_000L
        evaluator.onScreenOn()

        evaluator.onScreenOff()
        now += 65_000L
        evaluator.onScreenOn()

        now += 10_000L
        val res = evaluator.evaluateGravity(badGravity)
        assertFalse(res.shouldTriggerAlert)
        assertEquals(1, res.concerningCount)
    }

    @Test
    fun `short screen off does not clear buffer`() {
        var now = 100_000L
        val config = PostureConfig(
            samplingIntervalSeconds = 10,
            windowDurationMinutes = 1,
            alertRatioThreshold = 0.65f,
            screenOffResetSeconds = 60
        )
        val evaluator = PostureEvaluator(config = config, timeProvider = { now })
        val badGravity = GravityVector(0f, 3.5f, 9.1f)

        repeat(3) {
            now += 10_000L
            evaluator.evaluateGravity(badGravity)
        }

        evaluator.onScreenOff()
        now += 45_000L
        evaluator.onScreenOn()

        now += 10_000L
        val res = evaluator.evaluateGravity(badGravity)
        assertTrue(res.shouldTriggerAlert)
        assertEquals(4, res.concerningCount)
    }

    @Test
    fun `posture correction emits once after alert when user holds upright posture`() {
        var now = 0L
        val config = PostureConfig(
            samplingIntervalSeconds = 10,
            windowDurationMinutes = 1,
            alertRatioThreshold = 0.65f,
            cooldownMinutes = 5,
            consecutiveGoodForCorrection = 3
        )
        val evaluator = PostureEvaluator(config = config, timeProvider = { now })
        val badGravity = GravityVector(0f, 3.5f, 9.1f)
        val goodGravity = GravityVector(0f, 8.8f, 4.2f)

        repeat(4) {
            now += 10_000L
            evaluator.evaluateGravity(badGravity)
        }

        now += 10_000L
        assertFalse(evaluator.evaluateGravity(goodGravity).postureCorrected)
        now += 10_000L
        assertFalse(evaluator.evaluateGravity(goodGravity).postureCorrected)
        now += 10_000L
        assertTrue(evaluator.evaluateGravity(goodGravity).postureCorrected)

        // Subsequent good samples should not re-emit correction for the same alert
        now += 10_000L
        assertFalse(evaluator.evaluateGravity(goodGravity).postureCorrected)
    }

    @Test
    fun `custom nudgeTriggerSeconds derives exact sample count threshold`() {
        val config = PostureConfig(
            samplingIntervalSeconds = 5,
            nudgeTriggerSeconds = 20,
            alertRatioThreshold = 0.65f
        )
        assertEquals(4, config.concerningCountThreshold)
        assertTrue(config.windowSampleCapacity >= 4)
    }
}
