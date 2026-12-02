package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class Flashcard(
    val id: Long,
    val word: String,
    val explanation: String,
    val boxLevel: Int = 1,
    val nextReviewAt: Long = 0L,
    val createdAt: Long = 0L,
    val lastReviewedAt: Long? = null,
)
