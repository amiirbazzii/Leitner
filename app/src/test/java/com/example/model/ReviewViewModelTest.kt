package com.example.model

import com.example.domain.LeitnerScheduler
import com.example.testutil.FakeFlashcardRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedNow = 1_700_000_000_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial load seeds empty repository and exposes due cards`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(clock = { fixedNow })
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(6, state.totalDeckCount)
        assertEquals(6, state.totalSessionCards)
        assertEquals(6, state.queue.size)
        assertEquals(1, state.activeCard?.boxLevel)
    }

    @Test
    fun `swipe right removes card from session and persists promoted box`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Ephemeral", "گذرا", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "Resilient", "تاب‌آور", boxLevel = 2, nextReviewAt = fixedNow, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        viewModel.onCardMarkedKnown()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.queue.size)
        assertEquals(2L, state.activeCard?.id)
        assertEquals(1, state.knownCount)

        val persisted = repo.getCardById(1L)
        assertEquals(2, persisted?.boxLevel)
        assertEquals(fixedNow + LeitnerScheduler.MILLIS_PER_DAY, persisted?.nextReviewAt)
    }

    @Test
    fun `swipe left demotes card to Box 1 and moves updated card to back of queue`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Pragmatic", "عمل‌گرا", boxLevel = 3, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "Meticulous", "دقیق", boxLevel = 4, nextReviewAt = fixedNow, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        viewModel.onCardKeepReviewing()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.queue.size)
        assertEquals(2L, state.queue.first().id)
        assertEquals(1L, state.queue.last().id)
        assertEquals(1, state.queue.last().boxLevel)
        assertEquals(0, state.knownCount)

        val persisted = repo.getCardById(1L)
        assertEquals(1, persisted?.boxLevel)
        assertEquals(fixedNow, persisted?.nextReviewAt)
    }

    @Test
    fun `practice all cards loads future-scheduled cards for review ahead`() = runTest(testDispatcher) {
        val futureTime = fixedNow + 7L * LeitnerScheduler.MILLIS_PER_DAY
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Ephemeral", "گذرا", boxLevel = 4, nextReviewAt = futureTime, createdAt = fixedNow),
                Flashcard(2L, "Resilient", "تاب‌آور", boxLevel = 2, nextReviewAt = futureTime, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSessionComplete)
        assertEquals(2, viewModel.uiState.value.totalDeckCount)

        viewModel.onPracticeAllCards()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSessionComplete)
        assertTrue(state.isPracticeAheadMode)
        assertEquals(2, state.queue.size)
        assertEquals(2L, state.activeCard?.id)
    }

    @Test
    fun `adding a card appends it immediately to active review session`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Ephemeral", "گذرا", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        viewModel.onAddCard("  Lucid  ", "  شفاف و روشن  ")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.queue.size)
        assertEquals(2, state.totalSessionCards)
        assertEquals(2, state.totalDeckCount)
        assertEquals("Lucid", state.queue.last().word)
        assertEquals("شفاف و روشن", state.queue.last().explanation)
        assertEquals(1, state.queue.last().boxLevel)
    }

    @Test
    fun `editing a card updates active review queue in place`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Ephemeral", "گذرا", boxLevel = 2, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "Resilient", "تاب‌آور", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        val initialKey = viewModel.uiState.value.cardInstanceKey
        repo.updateCardContent(
            id = 1L,
            word = "Ephemeral (adj)",
            explanation = "گذرا و موقتی",
            resetToBox1 = true,
            now = fixedNow,
        )
        advanceUntilIdle()

        val updatedCard = viewModel.uiState.value.queue.first { it.id == 1L }
        assertEquals("Ephemeral (adj)", updatedCard.word)
        assertEquals("گذرا و موقتی", updatedCard.explanation)
        assertEquals(1, updatedCard.boxLevel)
        assertEquals(initialKey, viewModel.uiState.value.cardInstanceKey)
    }

    @Test
    fun `deleting and restoring a due card syncs active review queue immediately`() = runTest(testDispatcher) {
        val card1 = Flashcard(1L, "Ephemeral", "گذرا", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow)
        val card2 = Flashcard(2L, "Resilient", "تاب‌آور", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow + 1)
        val repo = FakeFlashcardRepository(initialCards = listOf(card1, card2), clock = { fixedNow })
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        val keyBeforeDelete = viewModel.uiState.value.cardInstanceKey
        repo.deleteCardById(card1.id)
        advanceUntilIdle()

        val afterDelete = viewModel.uiState.value
        assertEquals(1, afterDelete.queue.size)
        assertEquals(card2.id, afterDelete.activeCard?.id)
        assertEquals(1, afterDelete.totalSessionCards)
        assertEquals(keyBeforeDelete + 1L, afterDelete.cardInstanceKey)

        // Undo deletion
        repo.restoreCard(card1)
        advanceUntilIdle()

        val afterRestore = viewModel.uiState.value
        assertEquals(2, afterRestore.queue.size)
        assertEquals(2, afterRestore.totalSessionCards)
        assertTrue(afterRestore.queue.any { it.id == card1.id })
    }
}
