package com.upright.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.upright.domain.SampleClassification
import kotlinx.coroutines.flow.Flow
import kotlin.math.max

@Dao
interface DailySummaryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(summary: DailySummaryEntity)

    @Query("SELECT * FROM daily_summaries WHERE dayKey = :dayKey LIMIT 1")
    suspend fun getForDay(dayKey: Int): DailySummaryEntity?

    @Query("SELECT * FROM daily_summaries WHERE dayKey = :dayKey LIMIT 1")
    fun observeForDay(dayKey: Int): Flow<DailySummaryEntity?>

    @Query("SELECT * FROM daily_summaries ORDER BY dayKey DESC LIMIT :limit")
    fun observeRecentDays(limit: Int = 14): Flow<List<DailySummaryEntity>>

    @Query("SELECT * FROM daily_summaries ORDER BY dayKey ASC")
    suspend fun getAllSummaries(): List<DailySummaryEntity>

    @Transaction
    suspend fun recordSample(
        dayKey: Int,
        classification: SampleClassification,
        pitchDegrees: Float,
        intervalSeconds: Int,
        stepsDelta: Int,
        sedentaryMinutes: Int
    ) {
        val current = getForDay(dayKey) ?: DailySummaryEntity(dayKey = dayKey)
        val isActiveSample = classification != SampleClassification.IGNORED
        val updated = current.copy(
            goodSamples = current.goodSamples + if (classification == SampleClassification.GOOD) 1 else 0,
            concerningSamples = current.concerningSamples + if (classification == SampleClassification.CONCERNING) 1 else 0,
            ignoredSamples = current.ignoredSamples + if (classification == SampleClassification.IGNORED) 1 else 0,
            monitoringSeconds = current.monitoringSeconds + intervalSeconds.coerceAtLeast(0),
            pitchSumDegrees = current.pitchSumDegrees + if (isActiveSample) pitchDegrees.toDouble() else 0.0,
            pitchSampleCount = current.pitchSampleCount + if (isActiveSample) 1 else 0,
            stepsObserved = current.stepsObserved + stepsDelta.coerceAtLeast(0),
            peakSedentaryMinutes = max(current.peakSedentaryMinutes, sedentaryMinutes.coerceAtLeast(0))
        )
        upsert(updated)
    }
}
