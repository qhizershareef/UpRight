package com.upright.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PausePatternDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(pattern: PausePatternEntity): Long

    @Query(
        "SELECT * FROM pause_patterns " +
            "WHERE timestampMillis >= :sinceMillis " +
            "ORDER BY timestampMillis DESC"
    )
    fun observePatternsSince(sinceMillis: Long): Flow<List<PausePatternEntity>>

    @Query("SELECT * FROM pause_patterns WHERE timestampMillis >= :sinceMillis")
    suspend fun getPatternsSince(sinceMillis: Long): List<PausePatternEntity>

    @Query("DELETE FROM pause_patterns WHERE timestampMillis < :olderThanMillis")
    suspend fun deleteOlderThan(olderThanMillis: Long)
}
