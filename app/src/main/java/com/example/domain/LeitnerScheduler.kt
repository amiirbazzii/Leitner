package com.example.domain

import com.example.model.Flashcard

sealed interface DueStatus {
    data object DueNow : DueStatus
    data class DueInHours(val hours: Long) : DueStatus
    data class DueInDays(val days: Long) : DueStatus
}

/**
 * Pure, deterministic 5-Box Leitner spaced-repetition scheduling engine.
 *
 * Interval schedule:
 * - Box 1: immediately due (0 days)
 * - Box 2: +1 day
 * - Box 3: +3 days
 * - Box 4: +7 days
 * - Box 5: +14 days (capped)
 */
object LeitnerScheduler {
    const val MIN_BOX: Int = 1
    const val MAX_BOX: Int = 5
    const val MILLIS_PER_HOUR: Long = 60L * 60L * 1000L
    const val MILLIS_PER_DAY: Long = 24L * MILLIS_PER_HOUR

    fun intervalForBox(boxLevel: Int): Long = when (boxLevel.coerceIn(MIN_BOX, MAX_BOX)) {
        1 -> 0L
        2 -> 1L * MILLIS_PER_DAY
        3 -> 3L * MILLIS_PER_DAY
        4 -> 7L * MILLIS_PER_DAY
        5 -> 14L * MILLIS_PER_DAY
        else -> 0L
    }

    /**
     * Computes a compact human-readable due status relative to [now].
     * Uses day rounding for intervals >= 12 hours so freshly promoted cards display
     * crisp labels ("In 1d", "In 3d", "In 7d", "In 14d").
     */
    fun computeDueStatus(nextReviewAt: Long, now: Long): DueStatus {
        val remainingMillis = nextReviewAt - now
        if (remainingMillis <= 0L) return DueStatus.DueNow
        if (remainingMillis < 12L * MILLIS_PER_HOUR) {
            val hours = ((remainingMillis + MILLIS_PER_HOUR - 1L) / MILLIS_PER_HOUR).coerceAtLeast(1L)
            return DueStatus.DueInHours(hours)
        }
        val days = ((remainingMillis + MILLIS_PER_DAY - 1L) / MILLIS_PER_DAY).coerceAtLeast(1L)
        return DueStatus.DueInDays(days)
    }

    /**
     * Creates a new flashcard starting in Box 1 and immediately due for review.
     */
    fun createNewCard(
        word: String,
        explanation: String,
        createdAt: Long,
        id: Long = 0L,
    ): Flashcard = Flashcard(
        id = id,
        word = word,
        explanation = explanation,
        boxLevel = MIN_BOX,
        nextReviewAt = createdAt,
        createdAt = createdAt,
        lastReviewedAt = null,
    )

    /**
     * Swipe Right ("I know it"):
     * Promotes the card by one box (capped at Box 5) and schedules its next due timestamp.
     */
    fun scheduleKnown(card: Flashcard, now: Long): Flashcard {
        val currentBox = card.boxLevel.coerceIn(MIN_BOX, MAX_BOX)
        val newBox = (currentBox + 1).coerceAtMost(MAX_BOX)
        val nextReviewAt = now + intervalForBox(newBox)
        return card.copy(
            boxLevel = newBox,
            nextReviewAt = nextReviewAt,
            lastReviewedAt = now,
        )
    }

    /**
     * Swipe Left ("Keep reviewing"):
     * Resets the card back to Box 1 and keeps it immediately due.
     */
    fun scheduleKeepReviewing(card: Flashcard, now: Long): Flashcard {
        return card.copy(
            boxLevel = MIN_BOX,
            nextReviewAt = now,
            lastReviewedAt = now,
        )
    }
}
