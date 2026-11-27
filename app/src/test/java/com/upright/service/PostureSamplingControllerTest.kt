package com.upright.service

import com.upright.domain.EvaluationResult
import com.upright.domain.EvaluatorState
import com.upright.domain.GravityVector
import com.upright.domain.MobilityConfig
import com.upright.domain.MobilityEvaluation
import com.upright.domain.MobilityTracker
import com.upright.domain.PostureConfig
import com.upright.domain.PostureEvaluator
import com.upright.domain.SensorMath
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostureSamplingControllerTest {

    private class FakeSensorSampler(
        var nextSample: SensorSample?
    ) : PostureSensorSampler {
        var callCount = 0
            private set

        override suspend fun sample(): SensorSample? {
            callCount += 1
            return nextSample
        }
    }

    private fun gravitySample(gy: Float, gz: Float, steps: Float? = null): SensorSample {
        val gravity = GravityVector(0f, gy, gz)
        return SensorSample(
            gravity = gravity,
            pitchDegrees = SensorMath.calculatePitchDegrees(gravity),
            isLandscape = false,
            source = SensorSource.ROTATION_VECTOR,
            stepCount = steps
        )
    }

    @Test
    fun `stepOnce skips sampling when screen is locked`() = runTest {
        var now = 1_000L
        val sampler = FakeSensorSampler(gravitySample(3.0f, 9.3f))
        val states = mutableListOf<EvaluatorState>()
        var alertCount = 0

        val controller = PostureSamplingController(
            evaluator = PostureEvaluator(timeProvider = { now }),
            sensorSampler = sampler,
            isDeviceUnlockedProvider = { false },
            timeProvider = { now },
            onSampleEvaluated = { _, _, _, _ -> },
            onStateChanged = { state, _ -> states += state },
            onAlertTriggered = { _, _ -> alertCount += 1 }
        )

        controller.onScreenOff()
        val sampled = controller.stepOnce()

        assertFalse(sampled)
        assertEquals(0, sampler.callCount)
        assertEquals(0, alertCount)
        assertEquals(EvaluatorState.IDLE_PAUSED, states.last())
    }

    @Test
    fun `stepOnce recovers automatically when device reports unlocked after missed broadcast`() = runTest {
        var now = 1_000L
        var unlocked = false
        val sampler = FakeSensorSampler(gravitySample(3.0f, 9.3f))

        val controller = PostureSamplingController(
            evaluator = PostureEvaluator(timeProvider = { now }),
            sensorSampler = sampler,
            isDeviceUnlockedProvider = { unlocked },
            timeProvider = { now },
            onSampleEvaluated = { _, _, _, _ -> },
            onStateChanged = { _, _ -> },
            onAlertTriggered = { _, _ -> }
        )

        controller.onScreenOff()
        assertFalse(controller.stepOnce())
        assertEquals(0, sampler.callCount)

        unlocked = true
        now += 10_000L
        assertTrue(controller.stepOnce())
        assertEquals(1, sampler.callCount)
    }

    @Test
    fun `auto pause window skips sensor polling and pauses mobility`() = runTest {
        val sampler = FakeSensorSampler(gravitySample(3.0f, 9.3f))
        var autoPausedStateSeen = false
        val mobilityEvents = mutableListOf<MobilityEvaluation>()

        val controller = PostureSamplingController(
            evaluator = PostureEvaluator(timeProvider = { 1_000L }),
            sensorSampler = sampler,
            isAutoPauseWindowActive = { true },
            onSampleEvaluated = { _, _, _, _ -> },
            onStateChanged = { state, isAutoPaused ->
                if (state == EvaluatorState.MANUAL_PAUSED && isAutoPaused) {
                    autoPausedStateSeen = true
                }
            },
            onAlertTriggered = { _, _ -> },
            onMobilityEvent = { eval, _ -> mobilityEvents += eval }
        )

        assertFalse(controller.stepOnce())
        assertEquals(0, sampler.callCount)
        assertTrue(autoPausedStateSeen)
        assertEquals(0, mobilityEvents.last().sedentaryElapsedMinutes)
    }

    @Test
    fun `screen off over 60 seconds resets accumulated concerning window on unlock`() = runTest {
        var now = 10_000L
        val config = PostureConfig(
            samplingIntervalSeconds = 10,
            windowDurationMinutes = 1,
            alertRatioThreshold = 0.65f,
            screenOffResetSeconds = 60
        )
        val sampler = FakeSensorSampler(gravitySample(3.0f, 9.3f))
        val results = mutableListOf<EvaluationResult>()

        val controller = PostureSamplingController(
            evaluator = PostureEvaluator(config = config, timeProvider = { now }),
            sensorSampler = sampler,
            configProvider = { config },
            timeProvider = { now },
            onSampleEvaluated = { _, result, _, _ -> results += result },
            onStateChanged = { _, _ -> },
            onAlertTriggered = { _, _ -> }
        )

        repeat(3) {
            now += 10_000L
            assertTrue(controller.stepOnce())
        }
        assertEquals(3, results.last().concerningCount)

        controller.onScreenOff()
        now += 65_000L
        controller.onScreenUnlocked()

        now += 10_000L
        assertTrue(controller.stepOnce())
        assertEquals(1, results.last().concerningCount)
        assertFalse(results.last().shouldTriggerAlert)
    }

    @Test
    fun `two consecutive alerts without correction escalate to lying down prompt`() = runTest {
        var now = 0L
        val config = PostureConfig(
            samplingIntervalSeconds = 10,
            windowDurationMinutes = 1,
            alertRatioThreshold = 0.65f,
            cooldownMinutes = 1
        )
        val sampler = FakeSensorSampler(gravitySample(3.0f, 9.3f))
        val promptFlags = mutableListOf<Boolean>()

        val controller = PostureSamplingController(
            evaluator = PostureEvaluator(config = config, timeProvider = { now }),
            sensorSampler = sampler,
            configProvider = { config },
            currentHourOfDayProvider = { 14 },
            timeProvider = { now },
            onSampleEvaluated = { _, _, _, _ -> },
            onStateChanged = { _, _ -> },
            onAlertTriggered = { _, shouldPrompt -> promptFlags += shouldPrompt }
        )

        repeat(4) {
            now += 10_000L
            controller.stepOnce()
        }
        now += 70_000L
        repeat(4) {
            now += 10_000L
            controller.stepOnce()
        }

        assertEquals(listOf(false, true), promptFlags)
    }

    @Test
    fun `late night alert immediately escalates to lying down prompt`() = runTest {
        var now = 0L
        val config = PostureConfig(
            samplingIntervalSeconds = 10,
            windowDurationMinutes = 1,
            alertRatioThreshold = 0.65f,
            cooldownMinutes = 5
        )
        val sampler = FakeSensorSampler(gravitySample(3.0f, 9.3f))
        val promptFlags = mutableListOf<Boolean>()

        val controller = PostureSamplingController(
            evaluator = PostureEvaluator(config = config, timeProvider = { now }),
            sensorSampler = sampler,
            configProvider = { config },
            currentHourOfDayProvider = { 22 },
            timeProvider = { now },
            onSampleEvaluated = { _, _, _, _ -> },
            onStateChanged = { _, _ -> },
            onAlertTriggered = { _, shouldPrompt -> promptFlags += shouldPrompt }
        )

        repeat(4) {
            now += 10_000L
            controller.stepOnce()
        }

        assertEquals(listOf(true), promptFlags)
    }

    @Test
    fun `sedentary mobility threshold triggers walk break through controller`() = runTest {
        var now = 0L
        val mobilityConfig = MobilityConfig(sedentaryLimitMinutes = 45, enforceLockOverlay = true)
        val sampler = FakeSensorSampler(gravitySample(8.5f, 4.9f, steps = 100f))
        val mobilityEvents = mutableListOf<MobilityEvaluation>()

        val controller = PostureSamplingController(
            evaluator = PostureEvaluator(timeProvider = { now }),
            sensorSampler = sampler,
            mobilityTracker = MobilityTracker(timeProvider = { now }),
            mobilityConfigProvider = { mobilityConfig },
            timeProvider = { now },
            onSampleEvaluated = { _, _, _, _ -> },
            onStateChanged = { _, _ -> },
            onAlertTriggered = { _, _ -> },
            onMobilityEvent = { eval, _ -> mobilityEvents += eval }
        )

        assertTrue(controller.stepOnce())
        now += 45 * 60_000L
        assertTrue(controller.stepOnce())

        assertTrue(mobilityEvents.last().shouldStartWalkBreak)
        assertTrue(mobilityEvents.last().isWalkBreakActive)
    }
}
