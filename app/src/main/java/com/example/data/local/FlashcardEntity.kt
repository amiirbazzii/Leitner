package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.Flashcard

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val word: String,
    val explanation: String,
    val boxLevel: Int = 1,
    val nextReviewAt: Long,
    val createdAt: Long,
    val lastReviewedAt: Long? = null,
)

fun FlashcardEntity.toDomain(): Flashcard = Flashcard(
    id = id,
    word = word,
    explanation = explanation,
    boxLevel = boxLevel,
    nextReviewAt = nextReviewAt,
    createdAt = createdAt,
    lastReviewedAt = lastReviewedAt,
)

fun Flashcard.toEntity(): FlashcardEntity = FlashcardEntity(
    id = id,
    word = word,
    explanation = explanation,
    boxLevel = boxLevel,
    nextReviewAt = nextReviewAt,
    createdAt = createdAt,
    lastReviewedAt = lastReviewedAt,
)
