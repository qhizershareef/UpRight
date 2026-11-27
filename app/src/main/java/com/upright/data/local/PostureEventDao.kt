package com.upright.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PostureEventDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: PostureEventEntity): Long

    @Query(
        "SELECT * FROM posture_events " +
            "WHERE timestampMillis >= :sinceMillis " +
            "ORDER BY timestampMillis DESC"
    )
    fun observeEventsSince(sinceMillis: Long): Flow<List<PostureEventEntity>>

    @Query("SELECT * FROM posture_events ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 50): Flow<List<PostureEventEntity>>

    @Query("SELECT * FROM posture_events ORDER BY timestampMillis DESC LIMIT :limit")
    suspend fun getRecentEventsSnapshot(limit: Int = 2000): List<PostureEventEntity>

    @Query("DELETE FROM posture_events WHERE timestampMillis < :olderThanMillis")
    suspend fun deleteOlderThan(olderThanMillis: Long)
}
