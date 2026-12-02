package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "review_logs")
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val cardId: Long,
    val isKnown: Boolean,
    val previousBox: Int,
    val newBox: Int,
    val reviewedAt: Long,
)
