package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostureStatsTest {

    @Test
    fun `computes daily alert, correction, lying-down counts and longest comfortable session`() {
        val base = 1_000_000L
        val events = listOf(
            PostureEventRecord(base + 10 * 60_000L, PostureEventTypes.ALERT_TRIGGERED, 28f, 300),
            PostureEventRecord(base + 11 * 60_000L, PostureEventTypes.POSTURE_CORRECTED, 52f, 300),
            PostureEventRecord(base + 56 * 60_000L, PostureEventTypes.ALERT_TRIGGERED, 30f, 300),
            PostureEventRecord(base + 60 * 60_000L, PostureEventTypes.LYING_DOWN_PAUSE, 25f, 0),
            PostureEventRecord(base + 65 * 60_000L, PostureEventTypes.WALK_BREAK_COMPLETED, 0f, 120)
        )

        val summaryRecord = DailySummaryRecord(
            dayKey = 20261126,
            goodSamples = 80,
            concerningSamples = 20,
            ignoredSamples = 10,
            monitoringSeconds = 1100,
            pitchSumDegrees = 5200.0,
            pitchSampleCount = 100,
            stepsObserved = 420,
            peakSedentaryMinutes = 34
        )

        val summary = PostureStatsCalculator.computeDailyStats(
            eventsToday = events,
            currentActiveSessionMinutes = 12,
            summaryRecord = summaryRecord
        )

        assertEquals(2, summary.alertsToday)
        assertEquals(1, summary.correctionsToday)
        assertEquals(1, summary.lyingDownPausesToday)
        assertEquals(1, summary.walkBreaksToday)
        assertEquals(45, summary.longestComfortableSessionMinutes)
        assertEquals(80, summary.comfortablePercent)
        assertNotNull(summary.upRightScore)
        assertTrue(summary.upRightScore!! in 75..85)
        assertEquals(52.0f, summary.averagePitchDegrees!!, 0.01f)
        assertEquals(18, summary.monitoringMinutes)
        assertEquals(420, summary.stepsObserved)
        assertEquals(34, summary.peakSedentaryMinutes)
        assertEquals(50, summary.correctionRatePercent)
    }

    @Test
    fun `empty summary leaves score and percentages null instead of fabricating zero`() {
        val summary = PostureStatsCalculator.computeDailyStats(eventsToday = emptyList())
        assertNull(summary.upRightScore)
        assertNull(summary.comfortablePercent)
        assertNull(summary.averagePitchDegrees)
        assertNull(summary.correctionRatePercent)
    }
}
