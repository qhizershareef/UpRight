package com.upright.domain

/**
 * Configuration for Phase 6 visual comfort and ambient lighting micro-habits.
 */
data class WellnessConfig(
    val eyeStrainEnabled: Boolean = true,
    val eyeStrainIntervalMinutes: Int = 20,
    val eyeStrainResetScreenOffMinutes: Int = 5,
    val lowLightGuardEnabled: Boolean = true,
    val lowLightThresholdLux: Float = 5.0f,
    val lowLightConsecutiveSamples: Int = 3,
    val lowLightCooldownMinutes: Int = 30
)

/**
 * Snapshot emitted after each poll to surface eye-rest and dark-room reminders.
 */
data class WellnessEvaluation(
    val continuousScreenMinutes: Int,
    val shouldTriggerEyeBreakNudge: Boolean = false,
    val shouldTriggerLowLightNudge: Boolean = false,
    val ambientLux: Float? = null
)

/**
 * Ergonomic micro-stretch prompt displayed during timed walk breaks.
 */
data class StretchCue(
    val title: String,
    val instruction: String
)

/**
 * Cycles calming desk-friendly posture resets across break intervals.
 */
object WalkBreakStretchGuide {
    private val cues = listOf(
        StretchCue(
            title = "Chin Tucks",
            instruction = "Gently glide your chin straight back toward your neck for 5s, relax, and repeat."
        ),
        StretchCue(
            title = "Shoulder Rolls",
            instruction = "Roll both shoulders slowly up, back, and down to release upper-back tightness."
        ),
        StretchCue(
            title = "Neck Side-Stretch",
            instruction = "Tilt one ear gently toward your shoulder for 15s while keeping shoulders relaxed, then switch."
        ),
        StretchCue(
            title = "Chest Opener",
            instruction = "Draw your shoulder blades back and open your arms wide to counter forward slouch."
        )
    )

    fun cueForBreakProgress(elapsedSeconds: Int): StretchCue {
        val safeElapsed = elapsedSeconds.coerceAtLeast(0)
        val index = (safeElapsed / 30) % cues.size
        return cues[index]
    }
}

/**
 * Pure Kotlin tracker for 20-20-20 continuous screen rest reminders and low-light downward tilt guards.
 */
class WellnessMicroHabitTracker(
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private var continuousStartMillis: Long? = null
    private var screenOffAtMillis: Long? = null
    private var lowLightTiltedStreak: Int = 0
    private var lowLightCooldownUntilMillis: Long? = null

    fun onScreenOff() {
        screenOffAtMillis = timeProvider()
        lowLightTiltedStreak = 0
    }

    fun onScreenOn(config: WellnessConfig) {
        val now = timeProvider()
        val offAt = screenOffAtMillis
        screenOffAtMillis = null
        if (offAt != null && (now - offAt) >= config.eyeStrainResetScreenOffMinutes * 60_000L) {
            continuousStartMillis = now
        }
    }

    fun reset() {
        continuousStartMillis = null
        screenOffAtMillis = null
        lowLightTiltedStreak = 0
        lowLightCooldownUntilMillis = null
    }

    fun evaluate(
        ambientLux: Float?,
        isTiltedDownward: Boolean,
        isContextExcludedOrPaused: Boolean,
        config: WellnessConfig
    ): WellnessEvaluation {
        val now = timeProvider()
        if (isContextExcludedOrPaused) {
            lowLightTiltedStreak = 0
            continuousStartMillis = null
            return WellnessEvaluation(
                continuousScreenMinutes = 0,
                ambientLux = ambientLux
            )
        }

        var triggerEyeBreak = false
        var continuousMinutes = 0
        if (config.eyeStrainEnabled) {
            val start = continuousStartMillis ?: now.also { continuousStartMillis = it }
            val elapsedMillis = (now - start).coerceAtLeast(0L)
            continuousMinutes = (elapsedMillis / 60_000L).toInt()
            val intervalMillis = config.eyeStrainIntervalMinutes.coerceAtLeast(1) * 60_000L
            if (elapsedMillis >= intervalMillis) {
                triggerEyeBreak = true
                continuousStartMillis = now
            }
        } else {
            continuousStartMillis = null
        }

        var triggerLowLight = false
        if (config.lowLightGuardEnabled) {
            val inCooldown = lowLightCooldownUntilMillis?.let { now < it } ?: false
            if (inCooldown) {
                lowLightTiltedStreak = 0
            } else if (isTiltedDownward && ambientLux != null && ambientLux >= 0f && ambientLux < config.lowLightThresholdLux) {
                lowLightTiltedStreak += 1
                if (lowLightTiltedStreak >= config.lowLightConsecutiveSamples.coerceAtLeast(1)) {
                    triggerLowLight = true
                    lowLightTiltedStreak = 0
                    lowLightCooldownUntilMillis = now + config.lowLightCooldownMinutes.coerceAtLeast(1) * 60_000L
                }
            } else {
                lowLightTiltedStreak = 0
            }
        } else {
            lowLightTiltedStreak = 0
        }

        return WellnessEvaluation(
            continuousScreenMinutes = continuousMinutes,
            shouldTriggerEyeBreakNudge = triggerEyeBreak,
            shouldTriggerLowLightNudge = triggerLowLight,
            ambientLux = ambientLux
        )
    }
}
