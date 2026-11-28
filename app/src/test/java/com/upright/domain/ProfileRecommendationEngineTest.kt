package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRecommendationEngineTest {

    @Test
    fun `older age bracket defaults to gentle low strictness regardless of sedentary routine`() {
        val rec = ProfileRecommendationEngine.recommend(
            ageBracket = AgeBracket.AGE_65_PLUS,
            lifestyle = LifestyleType.DESK_SEDENTARY,
            gender = OptionalGender.UNSPECIFIED
        )
        assertEquals(StrictnessLevel.LOW, rec.strictnessLevel)
        assertEquals(4_000, rec.dailyStepGoal)
    }

    @Test
    fun `younger desk sedentary lifestyle recommends high strictness`() {
        val rec = ProfileRecommendationEngine.recommend(
            ageBracket = AgeBracket.AGE_25_44,
            lifestyle = LifestyleType.DESK_SEDENTARY
        )
        assertEquals(StrictnessLevel.HIGH, rec.strictnessLevel)
        assertEquals(6_000, rec.dailyStepGoal)
    }

    @Test
    fun `active lifestyle recommends low strictness and higher step goal`() {
        val rec = ProfileRecommendationEngine.recommend(
            ageBracket = AgeBracket.UNDER_25,
            lifestyle = LifestyleType.ACTIVE_MOBILE
        )
        assertEquals(StrictnessLevel.LOW, rec.strictnessLevel)
        assertEquals(8_000, rec.dailyStepGoal)
    }

    @Test
    fun `skipped profile defaults cleanly to balanced medium preset`() {
        val rec = ProfileRecommendationEngine.recommend(null, null)
        assertEquals(StrictnessLevel.MEDIUM, rec.strictnessLevel)
        assertEquals(6_500, rec.dailyStepGoal)
    }

    @Test
    fun `work schedule pauses on weekends and outside daytime work hours when enabled`() {
        // Disabled -> always active
        assertTrue(
            WorkScheduleEvaluator.isWithinActiveWorkSchedule(
                enabled = false,
                isoDayOfWeek = 7,
                minuteOfDay = 23 * 60,
                startMinute = 9 * 60,
                endMinute = 18 * 60
            )
        )

        // Monday 10:30 inside 09:00-18:00 -> active
        assertTrue(
            WorkScheduleEvaluator.isWithinActiveWorkSchedule(
                enabled = true,
                isoDayOfWeek = 1,
                minuteOfDay = 10 * 60 + 30,
                startMinute = 9 * 60,
                endMinute = 18 * 60
            )
        )

        // Monday 20:00 outside 09:00-18:00 -> paused
        assertFalse(
            WorkScheduleEvaluator.isWithinActiveWorkSchedule(
                enabled = true,
                isoDayOfWeek = 1,
                minuteOfDay = 20 * 60,
                startMinute = 9 * 60,
                endMinute = 18 * 60
            )
        )

        // Saturday 11:00 inside work hours -> paused when weekends excluded
        assertFalse(
            WorkScheduleEvaluator.isWithinActiveWorkSchedule(
                enabled = true,
                isoDayOfWeek = 6,
                minuteOfDay = 11 * 60,
                startMinute = 9 * 60,
                endMinute = 18 * 60
            )
        )
    }
}
