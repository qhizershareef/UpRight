package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternAnalyzerTest {

    private val dayMillis = 86_400_000L

    @Test
    fun `detects cluster of 3 days within plus or minus 30 minutes across 7 days`() {
        val now = 10 * dayMillis
        val analyzer = PatternAnalyzer(timeProvider = { now })

        val records = listOf(
            PausePatternRecord(timestampMillis = now - 5 * dayMillis, dayOfWeek = 1, minuteOfDay = 22 * 60 + 20, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 3 * dayMillis, dayOfWeek = 3, minuteOfDay = 22 * 60 + 30, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 1 * dayMillis, dayOfWeek = 5, minuteOfDay = 22 * 60 + 40, pauseDurationMinutes = 60)
        )

        val suggestion = analyzer.findAutoPauseSuggestion(records)
        assertNotNull(suggestion)
        assertEquals(3, suggestion!!.matchingDaysCount)
        assertEquals(22 * 60 + 30, suggestion.suggestedStartMinute)
        assertEquals(7 * 60, suggestion.suggestedEndMinute)
    }

    @Test
    fun `midnight wrap-around clusters 23_45 and 00_10 within 30 minutes`() {
        val now = 10 * dayMillis
        val analyzer = PatternAnalyzer(timeProvider = { now })

        val records = listOf(
            PausePatternRecord(timestampMillis = now - 4 * dayMillis, dayOfWeek = 1, minuteOfDay = 23 * 60 + 45, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 2 * dayMillis, dayOfWeek = 3, minuteOfDay = 0 * 60 + 10, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 1 * dayMillis, dayOfWeek = 4, minuteOfDay = 23 * 60 + 55, pauseDurationMinutes = 60)
        )

        val suggestion = analyzer.findAutoPauseSuggestion(records)
        assertNotNull(suggestion)
        assertEquals(3, suggestion!!.matchingDaysCount)
        assertTrue(PatternAnalyzer.circularMinuteDistance(suggestion.suggestedStartMinute, 23 * 60 + 57) <= 5)
        assertEquals(7 * 60, suggestion.suggestedEndMinute)
    }

    @Test
    fun `sparse events spread across different times do not trigger suggestion`() {
        val now = 10 * dayMillis
        val analyzer = PatternAnalyzer(timeProvider = { now })

        val records = listOf(
            PausePatternRecord(timestampMillis = now - 5 * dayMillis, dayOfWeek = 1, minuteOfDay = 13 * 60, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 3 * dayMillis, dayOfWeek = 3, minuteOfDay = 18 * 60, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 1 * dayMillis, dayOfWeek = 5, minuteOfDay = 23 * 60, pauseDurationMinutes = 60)
        )

        assertNull(analyzer.findAutoPauseSuggestion(records))
    }

    @Test
    fun `multiple pauses on the same night count as a single day`() {
        val now = 10 * dayMillis
        val analyzer = PatternAnalyzer(timeProvider = { now })

        val records = listOf(
            PausePatternRecord(timestampMillis = now - 2 * dayMillis, dayOfWeek = 2, minuteOfDay = 22 * 60 + 30, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 2 * dayMillis + 1_800_000L, dayOfWeek = 2, minuteOfDay = 23 * 60, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 1 * dayMillis, dayOfWeek = 3, minuteOfDay = 22 * 60 + 35, pauseDurationMinutes = 60)
        )

        assertNull(analyzer.findAutoPauseSuggestion(records))
    }

    @Test
    fun `events older than 7 days are excluded`() {
        val now = 20 * dayMillis
        val analyzer = PatternAnalyzer(timeProvider = { now })

        val records = listOf(
            PausePatternRecord(timestampMillis = now - 9 * dayMillis, dayOfWeek = 1, minuteOfDay = 22 * 60 + 30, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 8 * dayMillis, dayOfWeek = 2, minuteOfDay = 22 * 60 + 30, pauseDurationMinutes = 60),
            PausePatternRecord(timestampMillis = now - 1 * dayMillis, dayOfWeek = 6, minuteOfDay = 22 * 60 + 30, pauseDurationMinutes = 60)
        )

        assertNull(analyzer.findAutoPauseSuggestion(records))
    }

    @Test
    fun `isWithinAutoPauseWindow handles overnight and daytime ranges`() {
        // Overnight: 10:30 PM (1350) to 7:00 AM (420)
        assertTrue(PatternAnalyzer.isWithinAutoPauseWindow(23 * 60 + 15, 22 * 60 + 30, 7 * 60))
        assertTrue(PatternAnalyzer.isWithinAutoPauseWindow(2 * 60, 22 * 60 + 30, 7 * 60))
        assertFalse(PatternAnalyzer.isWithinAutoPauseWindow(14 * 60, 22 * 60 + 30, 7 * 60))
        assertFalse(PatternAnalyzer.isWithinAutoPauseWindow(7 * 60, 22 * 60 + 30, 7 * 60))

        // Same-day: 1:00 PM (780) to 3:00 PM (900)
        assertTrue(PatternAnalyzer.isWithinAutoPauseWindow(13 * 60 + 30, 13 * 60, 15 * 60))
        assertFalse(PatternAnalyzer.isWithinAutoPauseWindow(15 * 60 + 1, 13 * 60, 15 * 60))

        // Disabled
        assertFalse(PatternAnalyzer.isWithinAutoPauseWindow(23 * 60, null, null))
    }
}
