package com.upright.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure Kotlin representation of a stored "Lying Down" pause event.
 */
data class PausePatternRecord(
    val timestampMillis: Long,
    val dayOfWeek: Int,
    val minuteOfDay: Int,
    val pauseDurationMinutes: Int
)

/**
 * Recurring auto-pause schedule suggestion surfaced on the dashboard when
 * a user pauses around a similar time on 3+ days within 7 days.
 */
data class AutoPauseSuggestion(
    val suggestedStartMinute: Int,
    val suggestedEndMinute: Int,
    val matchingDaysCount: Int,
    val sampleCount: Int
)

/**
 * Pure Kotlin analyzer for recurring lying-down pause patterns and auto-pause windows.
 */
class PatternAnalyzer(
    private val lookbackDays: Int = 7,
    private val clusterRadiusMinutes: Int = 30,
    private val minDistinctDays: Int = 3,
    private val minSessionSeparationMillis: Long = 6 * 3_600_000L,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {

    fun findAutoPauseSuggestion(records: List<PausePatternRecord>): AutoPauseSuggestion? {
        if (records.isEmpty()) return null

        val now = timeProvider()
        val windowStartMillis = now - lookbackDays * MILLIS_PER_DAY
        val recentRecords = records
            .filter { it.timestampMillis in windowStartMillis..now }
            .sortedBy { it.timestampMillis }

        if (recentRecords.size < minDistinctDays) return null

        var bestCluster: List<PausePatternRecord> = emptyList()
        var bestDistinctDayCount = 0

        for (anchor in recentRecords) {
            val cluster = recentRecords.filter { candidate ->
                circularMinuteDistance(anchor.minuteOfDay, candidate.minuteOfDay) <= clusterRadiusMinutes
            }
            val distinctSessions = countDistinctSessions(cluster)
            if (distinctSessions >= minDistinctDays &&
                (distinctSessions > bestDistinctDayCount ||
                    (distinctSessions == bestDistinctDayCount && cluster.size > bestCluster.size))
            ) {
                bestCluster = cluster
                bestDistinctDayCount = distinctSessions
            }
        }

        if (bestDistinctDayCount < minDistinctDays || bestCluster.isEmpty()) {
            return null
        }

        val centerMinute = circularMeanMinute(bestCluster.map { it.minuteOfDay })
        val endMinute = suggestEndMinute(centerMinute)

        return AutoPauseSuggestion(
            suggestedStartMinute = centerMinute,
            suggestedEndMinute = endMinute,
            matchingDaysCount = bestDistinctDayCount,
            sampleCount = bestCluster.size
        )
    }

    private fun countDistinctSessions(sortedCluster: List<PausePatternRecord>): Int {
        if (sortedCluster.isEmpty()) return 0
        var count = 0
        var lastSessionTimestamp: Long? = null
        for (record in sortedCluster) {
            val prev = lastSessionTimestamp
            if (prev == null || (record.timestampMillis - prev) >= minSessionSeparationMillis) {
                count += 1
                lastSessionTimestamp = record.timestampMillis
            }
        }
        return count
    }

    companion object {
        const val MINUTES_PER_DAY = 1_440
        private const val MILLIS_PER_DAY = 86_400_000L
        private const val DEFAULT_MORNING_END_MINUTE = 7 * 60 // 7:00 AM

        fun circularMinuteDistance(minuteA: Int, minuteB: Int): Int {
            val a = normalizeMinute(minuteA)
            val b = normalizeMinute(minuteB)
            val direct = abs(a - b)
            return min(direct, MINUTES_PER_DAY - direct)
        }

        fun circularMeanMinute(minutes: List<Int>): Int {
            if (minutes.isEmpty()) return 0
            var sinSum = 0.0
            var cosSum = 0.0
            for (minute in minutes) {
                val angle = (normalizeMinute(minute).toDouble() / MINUTES_PER_DAY) * 2.0 * PI
                sinSum += sin(angle)
                cosSum += cos(angle)
            }
            val meanAngle = atan2(sinSum, cosSum)
            val normalizedAngle = if (meanAngle < 0) meanAngle + 2.0 * PI else meanAngle
            val rawMinute = ((normalizedAngle / (2.0 * PI)) * MINUTES_PER_DAY).roundToInt()
            return normalizeMinute(rawMinute)
        }

        fun suggestEndMinute(startMinute: Int): Int {
            val normalized = normalizeMinute(startMinute)
            return if (normalized >= 18 * 60 || normalized < 5 * 60) {
                DEFAULT_MORNING_END_MINUTE
            } else {
                (normalized + 8 * 60) % MINUTES_PER_DAY
            }
        }

        fun isWithinAutoPauseWindow(
            minuteOfDay: Int,
            startMinute: Int?,
            endMinute: Int?
        ): Boolean {
            if (startMinute == null || endMinute == null) return false
            val current = normalizeMinute(minuteOfDay)
            val start = normalizeMinute(startMinute)
            val end = normalizeMinute(endMinute)
            if (start == end) return false

            return if (start < end) {
                current in start until end
            } else {
                current >= start || current < end
            }
        }

        fun normalizeMinute(minute: Int): Int =
            ((minute % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
    }
}
