package com.upright.domain

/**
 * Global behavior strictness governing both neck posture sensitivity and
 * hourly walking / mobility break enforcement.
 */
enum class StrictnessLevel(
    val label: String,
    val summary: String
) {
    LOW(
        label = "Low",
        summary = "Relaxed posture angle (35°), 4 min nudge trigger, 90 min walk reminder only"
    ),
    MEDIUM(
        label = "Medium",
        summary = "Balanced angle (40°), 2 min nudge trigger + hourly 2m walk break (with snooze)"
    ),
    HIGH(
        label = "High",
        summary = "Upright angle (45°), 35s nudge trigger + enforced 3m walk break every 45m"
    )
}

data class StrictnessPreset(
    val neutralPitchDegrees: Float,
    val samplingIntervalSeconds: Int,
    val nudgeTriggerSeconds: Int,
    val alertRatioThreshold: Float,
    val cooldownMinutes: Int,
    val sedentaryLimitMinutes: Int,
    val walkBreakMinutes: Int,
    val walkBreakStepGoal: Int,
    val enforceLockOverlay: Boolean,
    val allowSnoozeOnBreak: Boolean
)

object StrictnessProfiles {

    fun presetFor(level: StrictnessLevel): StrictnessPreset = when (level) {
        StrictnessLevel.LOW -> StrictnessPreset(
            neutralPitchDegrees = 35.0f,
            samplingIntervalSeconds = 15,
            nudgeTriggerSeconds = 240,
            alertRatioThreshold = 0.75f,
            cooldownMinutes = 8,
            sedentaryLimitMinutes = 90,
            walkBreakMinutes = 2,
            walkBreakStepGoal = 100,
            enforceLockOverlay = false,
            allowSnoozeOnBreak = true
        )

        StrictnessLevel.MEDIUM -> StrictnessPreset(
            neutralPitchDegrees = 40.0f,
            samplingIntervalSeconds = 10,
            nudgeTriggerSeconds = 120,
            alertRatioThreshold = 0.65f,
            cooldownMinutes = 5,
            sedentaryLimitMinutes = 60,
            walkBreakMinutes = 2,
            walkBreakStepGoal = 120,
            enforceLockOverlay = true,
            allowSnoozeOnBreak = true
        )

        StrictnessLevel.HIGH -> StrictnessPreset(
            neutralPitchDegrees = 45.0f,
            samplingIntervalSeconds = 5,
            nudgeTriggerSeconds = 35,
            alertRatioThreshold = 0.55f,
            cooldownMinutes = 3,
            sedentaryLimitMinutes = 45,
            walkBreakMinutes = 3,
            walkBreakStepGoal = 200,
            enforceLockOverlay = true,
            allowSnoozeOnBreak = false
        )
    }
}
