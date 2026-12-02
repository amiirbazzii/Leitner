package com.example.data.repository

import com.example.data.local.FlashcardDao
import com.example.data.local.FlashcardEntity
import com.example.data.local.ReviewLogDao
import com.example.data.local.ReviewLogEntity
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.domain.LeitnerScheduler
import com.example.model.Flashcard
import com.example.model.SampleFlashcards
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Emitted whenever a card is added, edited, deleted, restored, or imported so active review
 * sessions stay smoothly synchronized without jarring full-list reloads.
 */
sealed interface CardMutationEvent {
    data class Added(val card: Flashcard) : CardMutationEvent
    data class Updated(val card: Flashcard, val wasResetToBox1: Boolean) : CardMutationEvent
    data class Deleted(val cardId: Long) : CardMutationEvent
    data class Restored(val card: Flashcard) : CardMutationEvent
    data object DeckReloaded : CardMutationEvent
}

interface FlashcardRepository {
    val cardEvents: SharedFlow<CardMutationEvent>
    fun observeDueCards(now: Long): Flow<List<Flashcard>>
    fun observeAllCards(): Flow<List<Flashcard>>
    fun observeTotalCount(): Flow<Int>
    fun observeReviewLogsSince(sinceEpochMillis: Long): Flow<List<ReviewLogEntity>>
    fun observeTotalReviewsCount(): Flow<Int>
    suspend fun seedInitialCardsIfEmpty()
    suspend fun getDueCardsSnapshot(now: Long): List<Flashcard>
    suspend fun getDueCardsForBoxSnapshot(boxLevel: Int, now: Long): List<Flashcard>
    suspend fun getAllCardsForBoxSnapshot(boxLevel: Int): List<Flashcard>
    suspend fun getAllCardsForPracticeAhead(): List<Flashcard>
    suspend fun markCardKnown(card: Flashcard, now: Long): Flashcard
    suspend fun markCardKeepReviewing(card: Flashcard, now: Long): Flashcard
    suspend fun addCard(word: String, explanation: String, now: Long? = null): Flashcard
    suspend fun updateCardContent(
        id: Long,
        word: String,
        explanation: String,
        resetToBox1: Boolean,
        now: Long? = null,
    ): Flashcard?
    suspend fun deleteCardById(id: Long)
    suspend fun restoreCard(card: Flashcard): Flashcard
    suspend fun importBackupCards(cards: List<Flashcard>, replaceExisting: Boolean): Int
}

class RoomFlashcardRepository(
    private val flashcardDao: FlashcardDao,
    private val reviewLogDao: ReviewLogDao,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : FlashcardRepository {

    private val _cardEvents = MutableSharedFlow<CardMutationEvent>(extraBufferCapacity = 16)
    override val cardEvents: SharedFlow<CardMutationEvent> = _cardEvents.asSharedFlow()

    override fun observeDueCards(now: Long): Flow<List<Flashcard>> =
        flashcardDao.observeDueCards(now).map { entities ->
            entities.map(FlashcardEntity::toDomain)
        }

    override fun observeAllCards(): Flow<List<Flashcard>> =
        flashcardDao.observeAllCards().map { entities ->
            entities.map(FlashcardEntity::toDomain)
        }

    override fun observeTotalCount(): Flow<Int> = flashcardDao.observeTotalCount()

    override fun observeReviewLogsSince(sinceEpochMillis: Long): Flow<List<ReviewLogEntity>> =
        reviewLogDao.observeLogsSince(sinceEpochMillis)

    override fun observeTotalReviewsCount(): Flow<Int> = reviewLogDao.observeTotalReviewsCount()

    override suspend fun seedInitialCardsIfEmpty() {
        if (flashcardDao.getCardCount() > 0) return

        val now = clock()
        val seedCount = SampleFlashcards.demoDeck.size
        val seedEntities = SampleFlashcards.demoDeck.mapIndexed { index, sample ->
            val createdAt = now - ((seedCount - index) * 1_000L)
            LeitnerScheduler.createNewCard(
                word = sample.word,
                explanation = sample.explanation,
                createdAt = createdAt,
                id = 0L,
            ).toEntity()
        }
        flashcardDao.insertCards(seedEntities)
    }

    override suspend fun getDueCardsSnapshot(now: Long): List<Flashcard> =
        flashcardDao.observeDueCards(now)
            .first()
            .map(FlashcardEntity::toDomain)

    override suspend fun getDueCardsForBoxSnapshot(boxLevel: Int, now: Long): List<Flashcard> =
        flashcardDao.observeDueCardsForBox(boxLevel = boxLevel, now = now)
            .first()
            .map(FlashcardEntity::toDomain)

    override suspend fun getAllCardsForBoxSnapshot(boxLevel: Int): List<Flashcard> =
        flashcardDao.observeCardsForBox(boxLevel = boxLevel)
            .first()
            .map(FlashcardEntity::toDomain)

    override suspend fun getAllCardsForPracticeAhead(): List<Flashcard> =
        flashcardDao.observeAllCards()
            .first()
            .map(FlashcardEntity::toDomain)
            .sortedWith(
                compareBy<Flashcard> { it.boxLevel }
                    .thenBy { it.nextReviewAt }
                    .thenBy { it.createdAt },
            )

    override suspend fun markCardKnown(card: Flashcard, now: Long): Flashcard {
        val updated = LeitnerScheduler.scheduleKnown(card, now)
        flashcardDao.updateCard(updated.toEntity())
        reviewLogDao.insertLog(
            ReviewLogEntity(
                cardId = card.id,
                isKnown = true,
                previousBox = card.boxLevel,
                newBox = updated.boxLevel,
                reviewedAt = now,
            ),
        )
        return updated
    }

    override suspend fun markCardKeepReviewing(card: Flashcard, now: Long): Flashcard {
        val updated = LeitnerScheduler.scheduleKeepReviewing(card, now)
        flashcardDao.updateCard(updated.toEntity())
        reviewLogDao.insertLog(
            ReviewLogEntity(
                cardId = card.id,
                isKnown = false,
                previousBox = card.boxLevel,
                newBox = updated.boxLevel,
                reviewedAt = now,
            ),
        )
        return updated
    }

    override suspend fun addCard(word: String, explanation: String, now: Long?): Flashcard {
        val timestamp = now ?: clock()
        val newCard = LeitnerScheduler.createNewCard(
            word = word.trim(),
            explanation = explanation.trim(),
            createdAt = timestamp,
            id = 0L,
        )
        val generatedId = flashcardDao.insertCard(newCard.toEntity())
        val savedCard = newCard.copy(id = generatedId)
        _cardEvents.tryEmit(CardMutationEvent.Added(savedCard))
        return savedCard
    }

    override suspend fun updateCardContent(
        id: Long,
        word: String,
        explanation: String,
        resetToBox1: Boolean,
        now: Long?,
    ): Flashcard? {
        val existing = flashcardDao.getCardById(id)?.toDomain() ?: return null
        val timestamp = now ?: clock()
        val updated = existing.copy(
            word = word.trim(),
            explanation = explanation.trim(),
            boxLevel = if (resetToBox1) LeitnerScheduler.MIN_BOX else existing.boxLevel,
            nextReviewAt = if (resetToBox1) timestamp else existing.nextReviewAt,
        )
        flashcardDao.updateCard(updated.toEntity())
        _cardEvents.tryEmit(CardMutationEvent.Updated(updated, wasResetToBox1 = resetToBox1))
        return updated
    }

    override suspend fun deleteCardById(id: Long) {
        flashcardDao.deleteCardById(id)
        _cardEvents.tryEmit(CardMutationEvent.Deleted(id))
    }

    override suspend fun restoreCard(card: Flashcard): Flashcard {
        flashcardDao.insertCard(card.toEntity())
        _cardEvents.tryEmit(CardMutationEvent.Restored(card))
        return card
    }

    override suspend fun importBackupCards(cards: List<Flashcard>, replaceExisting: Boolean): Int {
        if (cards.isEmpty()) return 0

        if (replaceExisting) {
            flashcardDao.deleteAllCards()
            val entities = cards.map { card -> card.copy(id = 0L).toEntity() }
            flashcardDao.insertCards(entities)
            _cardEvents.tryEmit(CardMutationEvent.DeckReloaded)
            return entities.size
        }

        val existingByWord = flashcardDao.observeAllCards()
            .first()
            .associateBy { it.word.trim().lowercase() }

        var affected = 0
        cards.forEach { incoming ->
            val key = incoming.word.trim().lowercase()
            val existing = existingByWord[key]
            if (existing != null) {
                flashcardDao.updateCard(
                    existing.copy(
                        word = incoming.word.trim(),
                        explanation = incoming.explanation.trim(),
                        boxLevel = incoming.boxLevel,
                        nextReviewAt = incoming.nextReviewAt,
                        lastReviewedAt = incoming.lastReviewedAt,
                    ),
                )
            } else {
                flashcardDao.insertCard(incoming.copy(id = 0L).toEntity())
            }
            affected++
        }
        _cardEvents.tryEmit(CardMutationEvent.DeckReloaded)
        return affected
    }
}
