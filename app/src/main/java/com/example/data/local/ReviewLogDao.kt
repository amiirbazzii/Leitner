package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewLogDao {

    @Query("SELECT * FROM review_logs WHERE reviewedAt >= :sinceEpochMillis ORDER BY reviewedAt ASC")
    fun observeLogsSince(sinceEpochMillis: Long): Flow<List<ReviewLogEntity>>

    @Query("SELECT COUNT(*) FROM review_logs")
    fun observeTotalReviewsCount(): Flow<Int>

    @Insert
    suspend fun insertLog(log: ReviewLogEntity): Long
}
