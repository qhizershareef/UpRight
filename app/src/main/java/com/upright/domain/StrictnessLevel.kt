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
        summary = "Relaxed posture angle (35°), 4 min nudge, 90 min full-screen break (dismissible)"
    ),
    MEDIUM(
        label = "Medium",
        summary = "Balanced angle (40°), 2 min nudge + hourly 2m break (Hold 5s / Snooze)"
    ),
    HIGH(
        label = "High",
        summary = "Upright angle (45°), 35s nudge + enforced 3m break every 45m (Hold 10s)"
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
    val allowSnoozeOnBreak: Boolean,
    val walkDismissHoldSeconds: Int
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
            enforceLockOverlay = true,
            allowSnoozeOnBreak = true,
            walkDismissHoldSeconds = 0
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
            allowSnoozeOnBreak = true,
            walkDismissHoldSeconds = 5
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
            allowSnoozeOnBreak = false,
            walkDismissHoldSeconds = 10
        )
    }
}
