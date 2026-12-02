package com.example.model

import androidx.compose.runtime.Immutable
import com.example.domain.LeitnerScheduler

@Immutable
data class ReviewSessionUiState(
    val isLoading: Boolean = true,
    val scope: ReviewScope = ReviewScope.Box(LeitnerScheduler.MIN_BOX),
    val selectedBox: Int = LeitnerScheduler.MIN_BOX,
    val boxCounts: Map<Int, Int> = emptyBoxMap(),
    val boxDueCounts: Map<Int, Int> = emptyBoxMap(),
    val isReviewAheadMode: Boolean = false,
    val queue: List<Flashcard> = emptyList(),
    val totalSessionCards: Int = 0,
    val knownCount: Int = 0,
    val reviewedAttempts: Int = 0,
    val cardInstanceKey: Long = 0L,
) {
    val activeCard: Flashcard?
        get() = queue.firstOrNull()

    val nextCard: Flashcard?
        get() = queue.getOrNull(1)

    val thirdCard: Flashcard?
        get() = queue.getOrNull(2)

    val totalDeckCount: Int
        get() = boxCounts.values.sum()

    val selectedBoxTotalCount: Int
        get() = boxCounts[selectedBox] ?: 0

    val selectedBoxDueCount: Int
        get() = boxDueCounts[selectedBox] ?: 0

    val isSessionComplete: Boolean
        get() = !isLoading && queue.isEmpty()

    val isSelectedBoxEmpty: Boolean
        get() = isSessionComplete && selectedBoxTotalCount == 0

    val isSelectedBoxCaughtUp: Boolean
        get() = isSessionComplete && selectedBoxTotalCount > 0

    val currentPosition: Int
        get() = if (totalSessionCards == 0) 0 else (knownCount + 1).coerceAtMost(totalSessionCards)

    companion object {
        fun emptyBoxMap(): Map<Int, Int> =
            (LeitnerScheduler.MIN_BOX..LeitnerScheduler.MAX_BOX).associateWith { 0 }
    }
}
