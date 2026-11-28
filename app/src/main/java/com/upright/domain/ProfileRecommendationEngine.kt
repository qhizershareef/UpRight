package com.upright.domain

enum class AgeBracket(val label: String) {
    UNDER_25("Under 25"),
    AGE_25_44("25–44"),
    AGE_45_64("45–64"),
    AGE_65_PLUS("65+")
}

enum class LifestyleType(val label: String) {
    DESK_SEDENTARY("Desk / Sedentary"),
    MIXED_STUDENT("Mixed / Student"),
    ACTIVE_MOBILE("Active / On Feet")
}

enum class OptionalGender(val label: String) {
    UNSPECIFIED("Prefer not to say"),
    FEMALE("Female"),
    MALE("Male"),
    NON_BINARY("Non-binary")
}

/**
 * Result produced purely locally from optional onboarding profile selections.
 */
data class ProfileRecommendation(
    val strictnessLevel: StrictnessLevel,
    val dailyStepGoal: Int,
    val headline: String,
    val rationale: String
)

/**
 * Pure Kotlin recommendation engine suggesting comfortable strictness and step targets
 * locally on-device from optional age and lifestyle context.
 */
object ProfileRecommendationEngine {

    fun recommend(
        ageBracket: AgeBracket?,
        lifestyle: LifestyleType?,
        gender: OptionalGender = OptionalGender.UNSPECIFIED
    ): ProfileRecommendation {
        // Optional gender stays local only and does not restrict comfort or movement defaults.
        @Suppress("UNUSED_VARIABLE")
        val unusedGender = gender

        if (ageBracket == AgeBracket.AGE_65_PLUS) {
            val stepGoal = if (lifestyle == LifestyleType.ACTIVE_MOBILE) 5_500 else 4_000
            return ProfileRecommendation(
                strictnessLevel = StrictnessLevel.LOW,
                dailyStepGoal = stepGoal,
                headline = "Recommended: Low Strictness (Gentle & Dismissible)",
                rationale = "Comfortable angle tolerance (35°), 90m walking prompts, and one-tap dismissible breaks."
            )
        }

        return when (lifestyle) {
            LifestyleType.DESK_SEDENTARY -> {
                if (ageBracket == AgeBracket.UNDER_25 || ageBracket == AgeBracket.AGE_25_44) {
                    ProfileRecommendation(
                        strictnessLevel = StrictnessLevel.HIGH,
                        dailyStepGoal = 6_000,
                        headline = "Recommended: High Strictness (Anti-Slouch & 45m Breaks)",
                        rationale = "Helps desk workers break prolonged sitting every 45m with posture awareness and stretch prompts."
                    )
                } else {
                    ProfileRecommendation(
                        strictnessLevel = StrictnessLevel.MEDIUM,
                        dailyStepGoal = 6_000,
                        headline = "Recommended: Medium Strictness (Balanced)",
                        rationale = "Hourly 2m movement breaks with snooze support and balanced 40° posture checks."
                    )
                }
            }

            LifestyleType.ACTIVE_MOBILE -> ProfileRecommendation(
                strictnessLevel = StrictnessLevel.LOW,
                dailyStepGoal = 8_000,
                headline = "Recommended: Low Strictness (Light Awareness)",
                rationale = "You already stay active—keeps posture checks subtle without interrupting busy movement."
            )

            LifestyleType.MIXED_STUDENT, null -> ProfileRecommendation(
                strictnessLevel = StrictnessLevel.MEDIUM,
                dailyStepGoal = 6_500,
                headline = "Recommended: Medium Strictness (Balanced)",
                rationale = "Balanced everyday ergonomics with hourly walk reminders and optional snoozes."
            )
        }
    }
}

/**
 * Pure Kotlin helper evaluating whether the current local day & minute fall within
 * an active weekday/work-hour monitoring schedule (Mon=1 .. Sun=7, ISO weekday order).
 */
object WorkScheduleEvaluator {

    fun isWithinActiveWorkSchedule(
        enabled: Boolean,
        isoDayOfWeek: Int,
        minuteOfDay: Int,
        startMinute: Int,
        endMinute: Int,
        includeWeekends: Boolean = false
    ): Boolean {
        if (!enabled) return true
        val isWeekend = isoDayOfWeek == 6 || isoDayOfWeek == 7
        if (!includeWeekends && isWeekend) return false

        val normalizedMinute = ((minuteOfDay % 1440) + 1440) % 1440
        val start = ((startMinute % 1440) + 1440) % 1440
        val end = ((endMinute % 1440) + 1440) % 1440

        if (start == end) return true
        return if (start < end) {
            normalizedMinute in start until end
        } else {
            normalizedMinute >= start || normalizedMinute < end
        }
    }
}
