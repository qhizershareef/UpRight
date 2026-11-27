package com.upright.domain

/**
 * Configuration for sedentary detection and walking break enforcement.
 */
data class MobilityConfig(
    val enabled: Boolean = true,
    val strictnessLevel: StrictnessLevel = StrictnessLevel.MEDIUM,
    val sedentaryLimitMinutes: Int = 60,
    val walkBreakMinutes: Int = 2,
    val walkBreakStepGoal: Int = 120,
    val enforceLockOverlay: Boolean = true,
    val allowSnoozeOnBreak: Boolean = true,
    val mobilityStepThreshold: Int = 25,
    val screenOffResetMinutes: Int = 20
)

/**
 * Snapshot returned after updating [MobilityTracker] on each poll or action.
 */
data class MobilityEvaluation(
    val sedentaryElapsedSeconds: Int,
    val sedentaryElapsedMinutes: Int,
    val sedentaryLimitMinutes: Int,
    val isWalkBreakActive: Boolean,
    val walkBreakRemainingSeconds: Int,
    val walkBreakStepsWalked: Int,
    val walkBreakStepGoal: Int,
    val enforceLockOverlay: Boolean,
    val allowSnoozeOnBreak: Boolean,
    val shouldStartWalkBreak: Boolean = false,
    val shouldNotifyWalkNudge: Boolean = false,
    val walkBreakCompleted: Boolean = false
)

/**
 * Pure Kotlin sedentary and walking-break state tracker.
 * Uses hardware step-counter deltas (TYPE_STEP_COUNTER) from periodic one-shot polls
 * rather than hand/tilt movement deltas so holding or tilting the phone while sitting
 * still accurately accumulates stationary time. Respects sleep/auto-pause schedules
 * and prolonged screen-off resets.
 */
class MobilityTracker(
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private var sedentaryStartMillis: Long? = null
    private var screenOffAtMillis: Long? = null
    private var baselineSteps: Float? = null
    private var lastObservedSteps: Float? = null

    private var snoozedUntilMillis: Long? = null
    private var walkBreakStartedAtMillis: Long? = null
    private var walkBreakUntilMillis: Long? = null
    private var walkBreakStartSteps: Float? = null

    fun onScreenOff() {
        screenOffAtMillis = timeProvider()
    }

    fun onScreenOn(config: MobilityConfig) {
        val now = timeProvider()
        val offAt = screenOffAtMillis
        screenOffAtMillis = null
        if (offAt != null && (now - offAt) >= config.screenOffResetMinutes * 60_000L) {
            if (!isBreakActive(now)) {
                resetSedentaryWindow(now, lastObservedSteps)
            }
        }
    }

    fun startWalkBreak(config: MobilityConfig): MobilityEvaluation {
        val now = timeProvider()
        walkBreakStartedAtMillis = now
        walkBreakUntilMillis = now + config.walkBreakMinutes.coerceAtLeast(1) * 60_000L
        walkBreakStartSteps = lastObservedSteps
        sedentaryStartMillis = null
        snoozedUntilMillis = null
        return buildSnapshot(now, config, shouldStart = true)
    }

    fun snoozeWalkBreak(snoozeMinutes: Int = 10) {
        val now = timeProvider()
        walkBreakStartedAtMillis = null
        walkBreakUntilMillis = null
        walkBreakStartSteps = null
        snoozedUntilMillis = now + snoozeMinutes.coerceAtLeast(1) * 60_000L
    }

    fun completeWalkBreakEarly() {
        val now = timeProvider()
        walkBreakStartedAtMillis = null
        walkBreakUntilMillis = null
        walkBreakStartSteps = null
        resetSedentaryWindow(now, lastObservedSteps)
    }

    fun markUserWalkedNow() {
        val now = timeProvider()
        snoozedUntilMillis = null
        walkBreakStartedAtMillis = null
        walkBreakUntilMillis = null
        walkBreakStartSteps = null
        resetSedentaryWindow(now, lastObservedSteps)
    }

    fun reset() {
        sedentaryStartMillis = null
        screenOffAtMillis = null
        baselineSteps = null
        lastObservedSteps = null
        snoozedUntilMillis = null
        walkBreakStartedAtMillis = null
        walkBreakUntilMillis = null
        walkBreakStartSteps = null
    }

    fun evaluate(
        stepCount: Float?,
        movementDelta: Float?,
        isSleepOrAutoPaused: Boolean,
        config: MobilityConfig
    ): MobilityEvaluation {
        val now = timeProvider()

        if (stepCount != null && stepCount >= 0f) {
            if (lastObservedSteps != null && stepCount < lastObservedSteps!!) {
                baselineSteps = stepCount
                walkBreakStartSteps = if (isBreakActive(now)) stepCount else null
            }
            lastObservedSteps = stepCount
        }

        if (!config.enabled || isSleepOrAutoPaused) {
            reset()
            return buildSnapshot(now, config)
        }

        val breakUntil = walkBreakUntilMillis
        if (breakUntil != null) {
            if (stepCount != null && walkBreakStartSteps == null) {
                walkBreakStartSteps = stepCount
            }
            val stepsWalked = computeStepsWalkedInBreak(stepCount)
            val reachedGoalBySteps =
                stepCount != null && stepsWalked >= config.walkBreakStepGoal
            if (now >= breakUntil || reachedGoalBySteps) {
                walkBreakStartedAtMillis = null
                walkBreakUntilMillis = null
                walkBreakStartSteps = null
                resetSedentaryWindow(now, stepCount)
                return buildSnapshot(now, config, completed = true)
            }
            return buildSnapshot(now, config)
        }

        val snoozeUntil = snoozedUntilMillis
        if (snoozeUntil != null && now < snoozeUntil) {
            return buildSnapshot(now, config)
        }
        if (snoozeUntil != null && now >= snoozeUntil) {
            snoozedUntilMillis = null
            if (config.enforceLockOverlay) {
                return startWalkBreak(config)
            }
        }

        if (sedentaryStartMillis == null) {
            resetSedentaryWindow(now, stepCount)
            return buildSnapshot(now, config)
        }

        // Only reset sedentary timer on verified step-counter walking progress.
        // Hand-held phone tilting while sitting must NOT reset stationary duration.
        if (stepCount != null) {
            val base = baselineSteps
            if (base == null) {
                baselineSteps = stepCount
            } else if ((stepCount - base) >= config.mobilityStepThreshold) {
                resetSedentaryWindow(now, stepCount)
                return buildSnapshot(now, config)
            }
        }

        val elapsedMillis = (now - (sedentaryStartMillis ?: now)).coerceAtLeast(0L)
        val limitMillis = config.sedentaryLimitMinutes.coerceAtLeast(1) * 60_000L

        if (elapsedMillis >= limitMillis) {
            return if (config.enforceLockOverlay) {
                startWalkBreak(config)
            } else {
                resetSedentaryWindow(now, stepCount)
                buildSnapshot(now, config, shouldNudge = true)
            }
        }

        return buildSnapshot(now, config)
    }

    private fun isBreakActive(nowMillis: Long): Boolean {
        val until = walkBreakUntilMillis ?: return false
        return nowMillis < until
    }

    private fun resetSedentaryWindow(nowMillis: Long, currentSteps: Float?) {
        sedentaryStartMillis = nowMillis
        baselineSteps = currentSteps
    }

    private fun computeStepsWalkedInBreak(currentSteps: Float?): Int {
        val start = walkBreakStartSteps ?: return 0
        val current = currentSteps ?: return 0
        return (current - start).toInt().coerceAtLeast(0)
    }

    private fun buildSnapshot(
        nowMillis: Long,
        config: MobilityConfig,
        shouldStart: Boolean = false,
        shouldNudge: Boolean = false,
        completed: Boolean = false
    ): MobilityEvaluation {
        val breakUntil = walkBreakUntilMillis
        val isBreak = breakUntil != null && nowMillis < breakUntil
        val remainingSec = if (isBreak) {
            (((breakUntil - nowMillis) + 999L) / 1_000L).toInt().coerceAtLeast(0)
        } else {
            0
        }
        val elapsedSec = sedentaryStartMillis?.let { start ->
            ((nowMillis - start) / 1_000L).toInt().coerceAtLeast(0)
        } ?: 0

        return MobilityEvaluation(
            sedentaryElapsedSeconds = elapsedSec,
            sedentaryElapsedMinutes = elapsedSec / 60,
            sedentaryLimitMinutes = config.sedentaryLimitMinutes,
            isWalkBreakActive = isBreak,
            walkBreakRemainingSeconds = remainingSec,
            walkBreakStepsWalked = computeStepsWalkedInBreak(lastObservedSteps),
            walkBreakStepGoal = config.walkBreakStepGoal,
            enforceLockOverlay = config.enforceLockOverlay,
            allowSnoozeOnBreak = config.allowSnoozeOnBreak,
            shouldStartWalkBreak = shouldStart,
            shouldNotifyWalkNudge = shouldNudge,
            walkBreakCompleted = completed
        )
    }
}
