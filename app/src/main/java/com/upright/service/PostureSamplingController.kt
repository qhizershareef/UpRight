package com.upright.service

import com.upright.domain.ContextFilter
import com.upright.domain.EvaluationResult
import com.upright.domain.EvaluatorState
import com.upright.domain.GravityVector
import com.upright.domain.MobilityConfig
import com.upright.domain.MobilityEvaluation
import com.upright.domain.MobilityTracker
import com.upright.domain.PostureConfig
import com.upright.domain.PostureEvaluator
import kotlinx.coroutines.delay

/**
 * Pure coroutine coordinator managing periodic one-shot sampling, screen-state transitions,
 * auto-pause schedules, lying-down prompt escalation, and hourly walking breaks.
 */
class PostureSamplingController(
    private val evaluator: PostureEvaluator,
    private val sensorSampler: PostureSensorSampler,
    private val mobilityTracker: MobilityTracker = MobilityTracker(),
    private val configProvider: () -> PostureConfig = { PostureConfig() },
    private val mobilityConfigProvider: () -> MobilityConfig = { MobilityConfig() },
    private val isAutoPauseWindowActive: () -> Boolean = { false },
    private val isDeviceUnlockedProvider: () -> Boolean = { true },
    private val currentHourOfDayProvider: () -> Int = { 12 },
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val delayMillis: suspend (Long) -> Unit = { delay(it) },
    private val onSampleEvaluated: suspend (SensorSample, EvaluationResult, MobilityEvaluation, Long) -> Unit,
    private val onStateChanged: (EvaluatorState, Boolean) -> Unit,
    private val onAlertTriggered: suspend (EvaluationResult, Boolean) -> Unit,
    private val onMobilityEvent: suspend (MobilityEvaluation, Long) -> Unit = { _, _ -> }
) {
    @Volatile
    var isScreenUnlocked: Boolean = true
        private set

    var consecutiveAlertsWithoutCorrection: Int = 0
        private set

    private var lastGravityForMobility: GravityVector? = null

    fun onScreenOff() {
        isScreenUnlocked = false
        lastGravityForMobility = null
        evaluator.onScreenOff()
        mobilityTracker.onScreenOff()
        onStateChanged(evaluator.currentState(), false)
    }

    fun onScreenUnlocked() {
        val wasLocked = !isScreenUnlocked
        isScreenUnlocked = true
        val mobilityConfig = mobilityConfigProvider()
        if (wasLocked) {
            evaluator.onScreenOn()
            mobilityTracker.onScreenOn(mobilityConfig)
        }
        val autoPaused = isAutoPauseWindowActive()
        val state = if (autoPaused) EvaluatorState.MANUAL_PAUSED else evaluator.currentState()
        onStateChanged(state, autoPaused)
    }

    fun pauseManually(durationMillis: Long) {
        consecutiveAlertsWithoutCorrection = 0
        evaluator.pauseManually(durationMillis)
        onStateChanged(EvaluatorState.MANUAL_PAUSED, false)
    }

    fun resumeManually() {
        consecutiveAlertsWithoutCorrection = 0
        evaluator.resumeManually()
        onStateChanged(EvaluatorState.MONITORING, false)
    }

    /**
     * Executes a single poll-and-evaluate step when unlocked and outside sleep/auto-pause schedule.
     */
    suspend fun stepOnce(): Boolean {
        val deviceUnlocked = isDeviceUnlockedProvider()
        if (!isScreenUnlocked && deviceUnlocked) {
            onScreenUnlocked()
        } else if (isScreenUnlocked && !deviceUnlocked) {
            onScreenOff()
        }

        if (!isScreenUnlocked) {
            onStateChanged(EvaluatorState.IDLE_PAUSED, false)
            return false
        }

        val mobilityConfig = mobilityConfigProvider()
        if (isAutoPauseWindowActive()) {
            val sleepEval = mobilityTracker.evaluate(
                stepCount = null,
                movementDelta = null,
                isSleepOrAutoPaused = true,
                config = mobilityConfig
            )
            onMobilityEvent(sleepEval, timeProvider())
            onStateChanged(EvaluatorState.MANUAL_PAUSED, true)
            return false
        }

        val config = configProvider()
        evaluator.updateConfig(config)

        if (evaluator.currentState() == EvaluatorState.MANUAL_PAUSED) {
            onStateChanged(EvaluatorState.MANUAL_PAUSED, false)
            return false
        }

        val sample = sensorSampler.sample() ?: return false
        if (!isScreenUnlocked) {
            onStateChanged(EvaluatorState.IDLE_PAUSED, false)
            return false
        }

        val now = timeProvider()
        val movementDelta = lastGravityForMobility?.let {
            ContextFilter.computeMovementDelta(it, sample.gravity)
        }
        lastGravityForMobility = sample.gravity

        val mobilityEval = mobilityTracker.evaluate(
            stepCount = sample.stepCount,
            movementDelta = movementDelta,
            isSleepOrAutoPaused = false,
            config = mobilityConfig
        )

        val result = evaluator.evaluateGravity(
            gravity = sample.gravity,
            isLandscape = sample.isLandscape
        )

        if (result.postureCorrected) {
            consecutiveAlertsWithoutCorrection = 0
        }

        onSampleEvaluated(sample, result, mobilityEval, now)
        onMobilityEvent(mobilityEval, now)

        if (result.shouldTriggerAlert && !mobilityEval.isWalkBreakActive) {
            consecutiveAlertsWithoutCorrection += 1
            val hour = currentHourOfDayProvider()
            val isLateNight = hour >= 21 || hour < 2
            val shouldPromptLyingDown = consecutiveAlertsWithoutCorrection >= 2 || isLateNight
            onAlertTriggered(result, shouldPromptLyingDown)
        }
        return true
    }

    /**
     * Runs the polling loop until the calling coroutine is cancelled.
     */
    suspend fun runLoop() {
        while (true) {
            stepOnce()
            val intervalMillis = configProvider().samplingIntervalSeconds.coerceAtLeast(1) * 1_000L
            delayMillis(intervalMillis)
        }
    }
}
