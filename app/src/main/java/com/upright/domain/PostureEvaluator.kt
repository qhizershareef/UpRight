package com.upright.domain

import kotlin.math.ceil

/**
 * Classification for an individual posture sample.
 */
enum class SampleClassification {
    GOOD,
    CONCERNING,
    IGNORED
}

/**
 * Operating state of [PostureEvaluator].
 */
enum class EvaluatorState {
    MONITORING,
    IDLE_PAUSED,
    COOLDOWN,
    MANUAL_PAUSED
}

/**
 * Sliding-window and threshold settings matching SPEC.md defaults.
 * When [nudgeTriggerSeconds] is provided, [concerningCountThreshold] and
 * [windowSampleCapacity] derive directly from the requested `n`-second trigger target.
 */
data class PostureConfig(
    val neutralPitchThresholdDegrees: Float = 40.0f,
    val samplingIntervalSeconds: Int = 10,
    val windowDurationMinutes: Int = 5,
    val nudgeTriggerSeconds: Int? = null,
    val alertRatioThreshold: Float = 0.65f,
    val cooldownMinutes: Int = 5,
    val screenOffResetSeconds: Int = 60,
    val consecutiveGoodForCorrection: Int = 3
) {
    private val safeSamplingInterval: Int
        get() = samplingIntervalSeconds.coerceAtLeast(1)

    val concerningCountThreshold: Int
        get() = if (nudgeTriggerSeconds != null) {
            ceil(nudgeTriggerSeconds.coerceAtLeast(safeSamplingInterval).toDouble() / safeSamplingInterval)
                .toInt()
                .coerceAtLeast(1)
        } else {
            ceil(windowSampleCapacity * alertRatioThreshold).toInt().coerceAtLeast(1)
        }

    val windowSampleCapacity: Int
        get() = if (nudgeTriggerSeconds != null) {
            val triggerCount = ceil(
                nudgeTriggerSeconds.coerceAtLeast(safeSamplingInterval).toDouble() / safeSamplingInterval
            ).toInt().coerceAtLeast(1)
            ceil(triggerCount / alertRatioThreshold.coerceIn(0.4f, 0.95f).toDouble())
                .toInt()
                .coerceAtLeast(triggerCount)
        } else {
            ((windowDurationMinutes * 60) / safeSamplingInterval).coerceAtLeast(1)
        }

    val effectiveWindowDurationSeconds: Int
        get() = windowSampleCapacity * safeSamplingInterval
}

/**
 * Outcome emitted after evaluating a single sample.
 */
data class EvaluationResult(
    val classification: SampleClassification,
    val state: EvaluatorState,
    val pitchDegrees: Float,
    val ignoreReason: IgnoreReason? = null,
    val shouldTriggerAlert: Boolean = false,
    val postureCorrected: Boolean = false,
    val averageWindowPitchDegrees: Float = pitchDegrees,
    val concerningCount: Int = 0,
    val concerningThreshold: Int = 20,
    val windowCapacity: Int = 30,
    val windowDurationSeconds: Int = 300
)

/**
 * Pure Kotlin sliding-window posture evaluator with context filtering, cooldowns,
 * manual pauses, and screen-off forgiveness.
 */
class PostureEvaluator(
    private var config: PostureConfig = PostureConfig(),
    private val contextFilter: ContextFilter = ContextFilter(),
    private val timeProvider: () -> Long
) {
    private data class BufferedSample(
        val classification: SampleClassification,
        val pitchDegrees: Float
    )

    private val window = ArrayDeque<BufferedSample>()
    private var cooldownUntilMillis: Long? = null
    private var manualPauseUntilMillis: Long? = null
    private var screenOffAtMillis: Long? = null
    private var isScreenOff: Boolean = false
    private var awaitingCorrectionAfterAlert: Boolean = false
    private var consecutiveGoodCount: Int = 0
    private var lastActiveGravity: GravityVector? = null
    private var stationaryStreak: Int = 0
    private val stationaryDeltaCeiling: Float = 0.035f

    fun updateConfig(newConfig: PostureConfig) {
        config = newConfig
        trimWindowToCapacity()
    }

    fun onScreenOff() {
        isScreenOff = true
        screenOffAtMillis = timeProvider()
        lastActiveGravity = null
        stationaryStreak = 0
    }

    fun onScreenOn() {
        isScreenOff = false
        val offAt = screenOffAtMillis
        screenOffAtMillis = null
        if (offAt != null) {
            val offDurationMillis = timeProvider() - offAt
            if (offDurationMillis > config.screenOffResetSeconds * 1000L) {
                window.clear()
                consecutiveGoodCount = 0
            }
        }
    }

    fun pauseManually(durationMillis: Long) {
        manualPauseUntilMillis = timeProvider() + durationMillis.coerceAtLeast(0L)
        window.clear()
        consecutiveGoodCount = 0
        stationaryStreak = 0
    }

    fun resumeManually() {
        manualPauseUntilMillis = null
    }

    fun manualPauseRemainingMillis(nowMillis: Long = timeProvider()): Long {
        val until = manualPauseUntilMillis ?: return 0L
        return (until - nowMillis).coerceAtLeast(0L)
    }

    fun cooldownRemainingMillis(nowMillis: Long = timeProvider()): Long {
        val until = cooldownUntilMillis ?: return 0L
        return (until - nowMillis).coerceAtLeast(0L)
    }

    fun reset() {
        window.clear()
        cooldownUntilMillis = null
        manualPauseUntilMillis = null
        screenOffAtMillis = null
        isScreenOff = false
        awaitingCorrectionAfterAlert = false
        consecutiveGoodCount = 0
        lastActiveGravity = null
        stationaryStreak = 0
    }

    fun currentState(nowMillis: Long = timeProvider()): EvaluatorState {
        val manualUntil = manualPauseUntilMillis
        if (manualUntil != null) {
            if (nowMillis < manualUntil) return EvaluatorState.MANUAL_PAUSED
            manualPauseUntilMillis = null
        }

        if (isScreenOff) {
            return EvaluatorState.IDLE_PAUSED
        }

        val cooldownUntil = cooldownUntilMillis
        if (cooldownUntil != null) {
            if (nowMillis < cooldownUntil) return EvaluatorState.COOLDOWN
            cooldownUntilMillis = null
        }

        return EvaluatorState.MONITORING
    }

    fun evaluateRotationVector(
        x: Float,
        y: Float,
        z: Float,
        w: Float? = null,
        isLandscape: Boolean = false,
        movementDelta: Float? = null
    ): EvaluationResult {
        val gravity = SensorMath.gravityFromRotationVector(x, y, z, w)
        return evaluateGravity(
            gravity = gravity,
            isLandscape = isLandscape,
            movementDelta = movementDelta
        )
    }

    fun evaluateGravity(
        gravity: GravityVector,
        isLandscape: Boolean = false,
        movementDelta: Float? = null
    ): EvaluationResult {
        val now = timeProvider()
        val pitch = SensorMath.calculatePitchDegrees(gravity)
        val effectiveMovementDelta = movementDelta
            ?: lastActiveGravity?.let { ContextFilter.computeMovementDelta(it, gravity) }
        lastActiveGravity = gravity
        stationaryStreak = if (effectiveMovementDelta != null && effectiveMovementDelta <= stationaryDeltaCeiling) {
            stationaryStreak + 1
        } else {
            0
        }

        val stateBeforeSample = currentState(now)
        if (stateBeforeSample == EvaluatorState.MANUAL_PAUSED || stateBeforeSample == EvaluatorState.IDLE_PAUSED) {
            return EvaluationResult(
                classification = SampleClassification.IGNORED,
                state = stateBeforeSample,
                pitchDegrees = pitch,
                concerningCount = currentConcerningCount(),
                concerningThreshold = config.concerningCountThreshold,
                windowCapacity = config.windowSampleCapacity,
                windowDurationSeconds = config.effectiveWindowDurationSeconds
            )
        }

        val contextResult = contextFilter.evaluate(
            ContextSample(
                gravity = gravity,
                pitchDegrees = pitch,
                isLandscape = isLandscape,
                movementDelta = effectiveMovementDelta,
                stationaryStreak = stationaryStreak
            )
        )

        if (stateBeforeSample == EvaluatorState.COOLDOWN) {
            val postureCorrected = if (contextResult is ContextEvaluation.Active &&
                pitch >= config.neutralPitchThresholdDegrees
            ) {
                recordGoodSampleAndCheckCorrection()
            } else {
                consecutiveGoodCount = 0
                false
            }
            return EvaluationResult(
                classification = SampleClassification.IGNORED,
                state = EvaluatorState.COOLDOWN,
                pitchDegrees = pitch,
                ignoreReason = (contextResult as? ContextEvaluation.Ignored)?.reason,
                postureCorrected = postureCorrected,
                concerningCount = 0,
                concerningThreshold = config.concerningCountThreshold,
                windowCapacity = config.windowSampleCapacity,
                windowDurationSeconds = config.effectiveWindowDurationSeconds
            )
        }

        if (contextResult is ContextEvaluation.Ignored) {
            consecutiveGoodCount = 0
            appendToWindow(BufferedSample(SampleClassification.IGNORED, pitch))
            return EvaluationResult(
                classification = SampleClassification.IGNORED,
                state = EvaluatorState.IDLE_PAUSED,
                pitchDegrees = pitch,
                ignoreReason = contextResult.reason,
                concerningCount = currentConcerningCount(),
                concerningThreshold = config.concerningCountThreshold,
                windowCapacity = config.windowSampleCapacity,
                windowDurationSeconds = config.effectiveWindowDurationSeconds
            )
        }

        val classification = if (pitch >= config.neutralPitchThresholdDegrees) {
            SampleClassification.GOOD
        } else {
            SampleClassification.CONCERNING
        }

        val postureCorrected = if (classification == SampleClassification.GOOD) {
            recordGoodSampleAndCheckCorrection()
        } else {
            consecutiveGoodCount = 0
            false
        }

        appendToWindow(BufferedSample(classification, pitch))
        val concerningSamples = window.filter { it.classification == SampleClassification.CONCERNING }
        val concerningCount = concerningSamples.size

        if (concerningCount >= config.concerningCountThreshold) {
            val avgConcerningPitch = concerningSamples
                .map { it.pitchDegrees }
                .average()
                .toFloat()

            window.clear()
            cooldownUntilMillis = now + config.cooldownMinutes * 60_000L
            awaitingCorrectionAfterAlert = true
            consecutiveGoodCount = 0

            return EvaluationResult(
                classification = classification,
                state = EvaluatorState.COOLDOWN,
                pitchDegrees = pitch,
                shouldTriggerAlert = true,
                postureCorrected = false,
                averageWindowPitchDegrees = avgConcerningPitch,
                concerningCount = concerningCount,
                concerningThreshold = config.concerningCountThreshold,
                windowCapacity = config.windowSampleCapacity,
                windowDurationSeconds = config.effectiveWindowDurationSeconds
            )
        }

        return EvaluationResult(
            classification = classification,
            state = EvaluatorState.MONITORING,
            pitchDegrees = pitch,
            postureCorrected = postureCorrected,
            concerningCount = concerningCount,
            concerningThreshold = config.concerningCountThreshold,
            windowCapacity = config.windowSampleCapacity,
            windowDurationSeconds = config.effectiveWindowDurationSeconds
        )
    }

    private fun recordGoodSampleAndCheckCorrection(): Boolean {
        consecutiveGoodCount += 1
        if (awaitingCorrectionAfterAlert && consecutiveGoodCount >= config.consecutiveGoodForCorrection) {
            awaitingCorrectionAfterAlert = false
            return true
        }
        return false
    }

    private fun appendToWindow(sample: BufferedSample) {
        window.addLast(sample)
        trimWindowToCapacity()
    }

    private fun trimWindowToCapacity() {
        val maxCap = config.windowSampleCapacity
        while (window.size > maxCap) {
            window.removeFirst()
        }
    }

    private fun currentConcerningCount(): Int =
        window.count { it.classification == SampleClassification.CONCERNING }
}
