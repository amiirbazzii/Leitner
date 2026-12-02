package com.example.testutil

import com.example.data.local.ReviewLogEntity
import com.example.data.repository.CardMutationEvent
import com.example.data.repository.FlashcardRepository
import com.example.domain.LeitnerScheduler
import com.example.model.Flashcard
import com.example.model.SampleFlashcards
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map

class FakeFlashcardRepository(
    initialCards: List<Flashcard> = emptyList(),
    initialLogs: List<ReviewLogEntity> = emptyList(),
    private val clock: () -> Long = { 1_700_000_000_000L },
) : FlashcardRepository {

    private val cardsFlow = MutableStateFlow(initialCards)
    private val logsFlow = MutableStateFlow(initialLogs)
    private val _cardEvents = MutableSharedFlow<CardMutationEvent>(extraBufferCapacity = 16)
    override val cardEvents: SharedFlow<CardMutationEvent> = _cardEvents.asSharedFlow()

    private var nextId = (initialCards.maxOfOrNull { it.id } ?: 0L) + 1L
    private var nextLogId = (initialLogs.maxOfOrNull { it.id } ?: 0L) + 1L

    fun getCardById(id: Long): Flashcard? = cardsFlow.value.firstOrNull { it.id == id }

    override fun observeDueCards(now: Long): Flow<List<Flashcard>> =
        cardsFlow.map { cards ->
            cards.filter { it.nextReviewAt <= now }
                .sortedWith(
                    compareBy<Flashcard> { it.boxLevel }
                        .thenBy { it.nextReviewAt }
                        .thenBy { it.createdAt },
                )
        }

    override fun observeAllCards(): Flow<List<Flashcard>> =
        cardsFlow.map { cards -> cards.sortedByDescending { it.createdAt } }

    override fun observeTotalCount(): Flow<Int> = cardsFlow.map { it.size }

    override fun observeReviewLogsSince(sinceEpochMillis: Long): Flow<List<ReviewLogEntity>> =
        logsFlow.map { logs -> logs.filter { it.reviewedAt >= sinceEpochMillis } }

    override fun observeTotalReviewsCount(): Flow<Int> = logsFlow.map { it.size }

    override suspend fun seedInitialCardsIfEmpty() {
        if (cardsFlow.value.isNotEmpty()) return
        cardsFlow.value = SampleFlashcards.demoDeck.mapIndexed { index, card ->
            LeitnerScheduler.createNewCard(
                word = card.word,
                explanation = card.explanation,
                createdAt = 1_000L + index,
                id = index + 1L,
            )
        }
        nextId = cardsFlow.value.size + 1L
    }

    override suspend fun getDueCardsSnapshot(now: Long): List<Flashcard> =
        cardsFlow.value
            .filter { it.nextReviewAt <= now }
            .sortedWith(
                compareBy<Flashcard> { it.boxLevel }
                    .thenBy { it.nextReviewAt }
                    .thenBy { it.createdAt },
            )

    override suspend fun getDueCardsForBoxSnapshot(boxLevel: Int, now: Long): List<Flashcard> =
        cardsFlow.value
            .filter { it.boxLevel == boxLevel && it.nextReviewAt <= now }
            .sortedWith(
                compareBy<Flashcard> { it.nextReviewAt }
                    .thenBy { it.createdAt },
            )

    override suspend fun getAllCardsForBoxSnapshot(boxLevel: Int): List<Flashcard> =
        cardsFlow.value
            .filter { it.boxLevel == boxLevel }
            .sortedWith(
                compareBy<Flashcard> { it.nextReviewAt }
                    .thenBy { it.createdAt },
            )

    override suspend fun getAllCardsForPracticeAhead(): List<Flashcard> =
        cardsFlow.value
            .sortedWith(
                compareBy<Flashcard> { it.boxLevel }
                    .thenBy { it.nextReviewAt }
                    .thenBy { it.createdAt },
            )

    override suspend fun markCardKnown(card: Flashcard, now: Long): Flashcard {
        val updated = LeitnerScheduler.scheduleKnown(card, now)
        cardsFlow.value = cardsFlow.value.map { if (it.id == updated.id) updated else it }
        logsFlow.value = logsFlow.value + ReviewLogEntity(
            id = nextLogId++,
            cardId = card.id,
            isKnown = true,
            previousBox = card.boxLevel,
            newBox = updated.boxLevel,
            reviewedAt = now,
        )
        return updated
    }

    override suspend fun markCardKeepReviewing(card: Flashcard, now: Long): Flashcard {
        val updated = LeitnerScheduler.scheduleKeepReviewing(card, now)
        cardsFlow.value = cardsFlow.value.map { if (it.id == updated.id) updated else it }
        logsFlow.value = logsFlow.value + ReviewLogEntity(
            id = nextLogId++,
            cardId = card.id,
            isKnown = false,
            previousBox = card.boxLevel,
            newBox = updated.boxLevel,
            reviewedAt = now,
        )
        return updated
    }

    override suspend fun addCard(word: String, explanation: String, now: Long?): Flashcard {
        val timestamp = now ?: clock()
        val id = nextId++
        val saved = LeitnerScheduler.createNewCard(
            word = word.trim(),
            explanation = explanation.trim(),
            createdAt = timestamp,
            id = id,
        )
        cardsFlow.value = cardsFlow.value + saved
        _cardEvents.tryEmit(CardMutationEvent.Added(saved))
        return saved
    }

    override suspend fun updateCardContent(
        id: Long,
        word: String,
        explanation: String,
        resetToBox1: Boolean,
        now: Long?,
    ): Flashcard? {
        val existing = getCardById(id) ?: return null
        val timestamp = now ?: clock()
        val updated = existing.copy(
            word = word.trim(),
            explanation = explanation.trim(),
            boxLevel = if (resetToBox1) LeitnerScheduler.MIN_BOX else existing.boxLevel,
            nextReviewAt = if (resetToBox1) timestamp else existing.nextReviewAt,
        )
        cardsFlow.value = cardsFlow.value.map { if (it.id == id) updated else it }
        _cardEvents.tryEmit(CardMutationEvent.Updated(updated, wasResetToBox1 = resetToBox1))
        return updated
    }

    override suspend fun deleteCardById(id: Long) {
        cardsFlow.value = cardsFlow.value.filterNot { it.id == id }
        _cardEvents.tryEmit(CardMutationEvent.Deleted(id))
    }

    override suspend fun restoreCard(card: Flashcard): Flashcard {
        cardsFlow.value = cardsFlow.value.filterNot { it.id == card.id } + card
        _cardEvents.tryEmit(CardMutationEvent.Restored(card))
        return card
    }

    override suspend fun importBackupCards(cards: List<Flashcard>, replaceExisting: Boolean): Int {
        if (cards.isEmpty()) return 0
        if (replaceExisting) {
            cardsFlow.value = cards.map { it.copy(id = nextId++) }
            _cardEvents.tryEmit(CardMutationEvent.DeckReloaded)
            return cards.size
        }

        val current = cardsFlow.value.toMutableList()
        cards.forEach { incoming ->
            val index = current.indexOfFirst { it.word.equals(incoming.word.trim(), ignoreCase = true) }
            if (index >= 0) {
                current[index] = current[index].copy(
                    word = incoming.word.trim(),
                    explanation = incoming.explanation.trim(),
                    boxLevel = incoming.boxLevel,
                    nextReviewAt = incoming.nextReviewAt,
                    lastReviewedAt = incoming.lastReviewedAt,
                )
            } else {
                current.add(incoming.copy(id = nextId++))
            }
        }
        cardsFlow.value = current
        _cardEvents.tryEmit(CardMutationEvent.DeckReloaded)
        return cards.size
    }
}
