package com.upright.domain

import kotlin.math.roundToInt

/**
 * Pure Kotlin representation of a posture event for daily statistics calculation.
 */
data class PostureEventRecord(
    val timestampMillis: Long,
    val eventType: String,
    val averagePitchDegrees: Float,
    val windowDurationSeconds: Int
)

/**
 * Pure Kotlin representation of aggregated daily posture and mobility telemetry.
 */
data class DailySummaryRecord(
    val dayKey: Int,
    val goodSamples: Int = 0,
    val concerningSamples: Int = 0,
    val ignoredSamples: Int = 0,
    val monitoringSeconds: Int = 0,
    val pitchSumDegrees: Double = 0.0,
    val pitchSampleCount: Int = 0,
    val stepsObserved: Int = 0,
    val peakSedentaryMinutes: Int = 0
)

data class DailyStatsSummary(
    val alertsToday: Int = 0,
    val correctionsToday: Int = 0,
    val lyingDownPausesToday: Int = 0,
    val walkBreaksToday: Int = 0,
    val longestComfortableSessionMinutes: Int = 0,
    val upRightScore: Int? = null,
    val comfortablePercent: Int? = null,
    val averagePitchDegrees: Float? = null,
    val monitoringMinutes: Int = 0,
    val goodSamples: Int = 0,
    val concerningSamples: Int = 0,
    val ignoredSamples: Int = 0,
    val stepsObserved: Int = 0,
    val peakSedentaryMinutes: Int = 0,
    val correctionRatePercent: Int? = null
)

object PostureEventTypes {
    const val ALERT_TRIGGERED = "ALERT_TRIGGERED"
    const val POSTURE_CORRECTED = "POSTURE_CORRECTED"
    const val LYING_DOWN_PAUSE = "LYING_DOWN_PAUSE"
    const val WALK_BREAK_TRIGGERED = "WALK_BREAK_TRIGGERED"
    const val WALK_BREAK_COMPLETED = "WALK_BREAK_COMPLETED"
}

/**
 * Computes daily posture habit metrics, upright score, and breakdown percentages
 * from persisted events and aggregated sample summaries.
 */
object PostureStatsCalculator {

    fun computeDailyStats(
        eventsToday: List<PostureEventRecord>,
        currentActiveSessionMinutes: Int = 0,
        summaryRecord: DailySummaryRecord? = null
    ): DailyStatsSummary {
        var alerts = 0
        var corrections = 0
        var lyingDownPauses = 0
        var walkBreaks = 0

        val sorted = eventsToday.sortedBy { it.timestampMillis }
        var lastRecoveryTimestamp: Long? = null
        var longestGapMinutes = currentActiveSessionMinutes.coerceAtLeast(0)

        for (event in sorted) {
            when (event.eventType) {
                PostureEventTypes.ALERT_TRIGGERED -> {
                    alerts += 1
                    val start = lastRecoveryTimestamp
                    if (start != null && event.timestampMillis > start) {
                        val gapMin = ((event.timestampMillis - start) / 60_000L).toInt()
                        if (gapMin > longestGapMinutes) {
                            longestGapMinutes = gapMin
                        }
                    }
                    lastRecoveryTimestamp = null
                }

                PostureEventTypes.POSTURE_CORRECTED -> {
                    corrections += 1
                    if (lastRecoveryTimestamp == null) {
                        lastRecoveryTimestamp = event.timestampMillis
                    }
                }

                PostureEventTypes.LYING_DOWN_PAUSE -> {
                    lyingDownPauses += 1
                    lastRecoveryTimestamp = null
                }

                PostureEventTypes.WALK_BREAK_COMPLETED -> {
                    walkBreaks += 1
                }
            }
        }

        val good = summaryRecord?.goodSamples ?: 0
        val concerning = summaryRecord?.concerningSamples ?: 0
        val ignored = summaryRecord?.ignoredSamples ?: 0
        val activeSamples = good + concerning

        val comfortablePct = if (activeSamples > 0) {
            ((good.toFloat() / activeSamples.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            null
        }

        val score = if (activeSamples > 0) {
            val postureComponent = (good.toFloat() / activeSamples.toFloat()) * 90f
            val breakBonus = (walkBreaks * 4 + corrections * 2).coerceAtMost(10)
            (postureComponent + breakBonus).roundToInt().coerceIn(0, 100)
        } else {
            null
        }

        val avgPitch = if (summaryRecord != null && summaryRecord.pitchSampleCount > 0) {
            (summaryRecord.pitchSumDegrees / summaryRecord.pitchSampleCount).toFloat()
        } else {
            null
        }

        val correctionRate = if (alerts > 0) {
            ((corrections.toFloat() / alerts.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            null
        }

        return DailyStatsSummary(
            alertsToday = alerts,
            correctionsToday = corrections,
            lyingDownPausesToday = lyingDownPauses,
            walkBreaksToday = walkBreaks,
            longestComfortableSessionMinutes = longestGapMinutes,
            upRightScore = score,
            comfortablePercent = comfortablePct,
            averagePitchDegrees = avgPitch,
            monitoringMinutes = (summaryRecord?.monitoringSeconds ?: 0) / 60,
            goodSamples = good,
            concerningSamples = concerning,
            ignoredSamples = ignored,
            stepsObserved = summaryRecord?.stepsObserved ?: 0,
            peakSedentaryMinutes = summaryRecord?.peakSedentaryMinutes ?: 0,
            correctionRatePercent = correctionRate
        )
    }
}
