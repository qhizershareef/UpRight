package com.upright.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.upright.domain.DailySummaryRecord
import com.upright.domain.PausePatternRecord
import com.upright.domain.PostureEventRecord

@Entity(tableName = "posture_events")
data class PostureEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val eventType: String,
    val averagePitchDegrees: Float,
    val windowDurationSeconds: Int
) {
    fun toDomain(): PostureEventRecord = PostureEventRecord(
        timestampMillis = timestampMillis,
        eventType = eventType,
        averagePitchDegrees = averagePitchDegrees,
        windowDurationSeconds = windowDurationSeconds
    )
}

@Entity(tableName = "pause_patterns")
data class PausePatternEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val dayOfWeek: Int,
    val minuteOfDay: Int,
    val pauseDurationMinutes: Int
) {
    fun toDomain(): PausePatternRecord = PausePatternRecord(
        timestampMillis = timestampMillis,
        dayOfWeek = dayOfWeek,
        minuteOfDay = minuteOfDay,
        pauseDurationMinutes = pauseDurationMinutes
    )
}

@Entity(tableName = "daily_summaries")
data class DailySummaryEntity(
    @PrimaryKey val dayKey: Int,
    val goodSamples: Int = 0,
    val concerningSamples: Int = 0,
    val ignoredSamples: Int = 0,
    val monitoringSeconds: Int = 0,
    val pitchSumDegrees: Double = 0.0,
    val pitchSampleCount: Int = 0,
    val stepsObserved: Int = 0,
    val peakSedentaryMinutes: Int = 0
) {
    fun toDomain(): DailySummaryRecord = DailySummaryRecord(
        dayKey = dayKey,
        goodSamples = goodSamples,
        concerningSamples = concerningSamples,
        ignoredSamples = ignoredSamples,
        monitoringSeconds = monitoringSeconds,
        pitchSumDegrees = pitchSumDegrees,
        pitchSampleCount = pitchSampleCount,
        stepsObserved = stepsObserved,
        peakSedentaryMinutes = peakSedentaryMinutes
    )
}
