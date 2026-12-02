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
    fun `initial load seeds empty repository into Box 1 and populates boxCounts`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(clock = { fixedNow })
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(ReviewScope.Box(1), state.scope)
        assertEquals(1, state.selectedBox)
        assertEquals(6, state.totalDeckCount)
        assertEquals(6, state.boxCounts[1])
        assertEquals(0, state.boxCounts[2])
        assertEquals(6, state.boxDueCounts[1])
        assertEquals(6, state.totalSessionCards)
        assertEquals(6, state.queue.size)
        assertEquals(1, state.activeCard?.boxLevel)
    }

    @Test
    fun `initial load selects first box that has due cards`() = runTest(testDispatcher) {
        val futureTime = fixedNow + 5L * LeitnerScheduler.MILLIS_PER_DAY
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Alpha", "یک", boxLevel = 1, nextReviewAt = futureTime, createdAt = fixedNow),
                Flashcard(2L, "Beta", "دو", boxLevel = 3, nextReviewAt = fixedNow, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(3, state.selectedBox)
        assertEquals(ReviewScope.Box(3), state.scope)
        assertEquals(listOf(2L), state.queue.map { it.id })
        assertEquals(1, state.boxCounts[1])
        assertEquals(1, state.boxCounts[3])
        assertEquals(0, state.boxDueCounts[1])
        assertEquals(1, state.boxDueCounts[3])
    }

    @Test
    fun `selecting boxes switches active deck and distinguishes caught-up vs empty states`() = runTest(testDispatcher) {
        val futureTime = fixedNow + 3L * LeitnerScheduler.MILLIS_PER_DAY
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "DueBox1", "یک", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "FutureBox2", "دو", boxLevel = 2, nextReviewAt = futureTime, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.selectedBox)
        assertEquals(1, viewModel.uiState.value.queue.size)

        // Box 2 has 1 card scheduled in the future -> caught-up state
        viewModel.onSelectBox(2)
        advanceUntilIdle()

        val box2State = viewModel.uiState.value
        assertEquals(2, box2State.selectedBox)
        assertTrue(box2State.isSessionComplete)
        assertTrue(box2State.isSelectedBoxCaughtUp)
        assertFalse(box2State.isSelectedBoxEmpty)
        assertEquals(1, box2State.selectedBoxTotalCount)

        // Review Ahead loads the future card in Box 2
        viewModel.onReviewAllInSelectedBox()
        advanceUntilIdle()

        val reviewAheadState = viewModel.uiState.value
        assertFalse(reviewAheadState.isSessionComplete)
        assertTrue(reviewAheadState.isReviewAheadMode)
        assertEquals(listOf(2L), reviewAheadState.queue.map { it.id })

        // Box 4 has 0 cards -> empty state
        viewModel.onSelectBox(4)
        advanceUntilIdle()

        val box4State = viewModel.uiState.value
        assertEquals(4, box4State.selectedBox)
        assertTrue(box4State.isSessionComplete)
        assertTrue(box4State.isSelectedBoxEmpty)
        assertFalse(box4State.isSelectedBoxCaughtUp)
    }

    @Test
    fun `swipe right promotes card in Room and reactively updates boxCounts`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Ephemeral", "گذرا", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "Resilient", "تاب‌آور", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.boxCounts[1])
        assertEquals(0, viewModel.uiState.value.boxCounts[2])

        viewModel.onCardMarkedKnown()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.queue.size)
        assertEquals(2L, state.activeCard?.id)
        assertEquals(1, state.knownCount)
        assertEquals(1, state.boxCounts[1])
        assertEquals(1, state.boxCounts[2])

        val persisted = repo.getCardById(1L)
        assertEquals(2, persisted?.boxLevel)
        assertEquals(fixedNow + LeitnerScheduler.MILLIS_PER_DAY, persisted?.nextReviewAt)
    }

    @Test
    fun `swipe left in Box 1 re-queues card at back of Box 1 session`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Pragmatic", "عمل‌گرا", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "Meticulous", "دقیق", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow + 1),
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
        assertEquals(2, state.boxCounts[1])
    }

    @Test
    fun `swipe left in Box 3 resets card to Box 1 and removes it from Box 3 session`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Pragmatic", "عمل‌گرا", boxLevel = 3, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "Meticulous", "دقیق", boxLevel = 3, nextReviewAt = fixedNow, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.selectedBox)
        assertEquals(2, viewModel.uiState.value.boxCounts[3])
        assertEquals(0, viewModel.uiState.value.boxCounts[1])

        viewModel.onCardKeepReviewing()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.queue.size)
        assertEquals(2L, state.activeCard?.id)
        assertEquals(1, state.boxCounts[1])
        assertEquals(1, state.boxCounts[3])

        val persisted = repo.getCardById(1L)
        assertEquals(1, persisted?.boxLevel)
        assertEquals(fixedNow, persisted?.nextReviewAt)
    }

    @Test
    fun `onSetReviewScope supports AllDue and AllCards modes`() = runTest(testDispatcher) {
        val futureTime = fixedNow + 7L * LeitnerScheduler.MILLIS_PER_DAY
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "DueOne", "یک", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "FutureTwo", "دو", boxLevel = 4, nextReviewAt = futureTime, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        viewModel.onSetReviewScope(ReviewScope.AllDue)
        advanceUntilIdle()
        assertEquals(listOf(1L), viewModel.uiState.value.queue.map { it.id })
        assertFalse(viewModel.uiState.value.isReviewAheadMode)

        viewModel.onSetReviewScope(ReviewScope.AllCards)
        advanceUntilIdle()
        assertEquals(listOf(1L, 2L), viewModel.uiState.value.queue.map { it.id })
        assertTrue(viewModel.uiState.value.isReviewAheadMode)
    }

    @Test
    fun `adding a card appends to Box 1 session and updates boxCounts`() = runTest(testDispatcher) {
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
        assertEquals(2, state.boxCounts[1])
        assertEquals("Lucid", state.queue.last().word)
        assertEquals("شفاف و روشن", state.queue.last().explanation)
    }

    @Test
    fun `editing a card with resetToBox1 moves it out of Box 2 session into Box 1`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "Ephemeral", "گذرا", boxLevel = 2, nextReviewAt = fixedNow, createdAt = fixedNow),
                Flashcard(2L, "Resilient", "تاب‌آور", boxLevel = 2, nextReviewAt = fixedNow, createdAt = fixedNow + 1),
            ),
            clock = { fixedNow },
        )
        val viewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.selectedBox)

        repo.updateCardContent(
            id = 1L,
            word = "Ephemeral (adj)",
            explanation = "گذرا و موقتی",
            resetToBox1 = true,
            now = fixedNow,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(2L), state.queue.map { it.id })
        assertEquals(1, state.boxCounts[1])
        assertEquals(1, state.boxCounts[2])
    }

    @Test
    fun `deleting and restoring a due card syncs active box session immediately`() = runTest(testDispatcher) {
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
        assertEquals(1, afterDelete.boxCounts[1])
        assertEquals(keyBeforeDelete + 1L, afterDelete.cardInstanceKey)

        // Undo deletion
        repo.restoreCard(card1)
        advanceUntilIdle()

        val afterRestore = viewModel.uiState.value
        assertEquals(2, afterRestore.queue.size)
        assertEquals(2, afterRestore.totalSessionCards)
        assertEquals(2, afterRestore.boxCounts[1])
        assertTrue(afterRestore.queue.any { it.id == card1.id })
    }
}
