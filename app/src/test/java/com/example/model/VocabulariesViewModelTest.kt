package com.example.model

import com.example.domain.LeitnerScheduler
import com.example.testutil.FakeFlashcardRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
class VocabulariesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedNow = 1_700_000_000_000L
    private val day = LeitnerScheduler.MILLIS_PER_DAY

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `search filters cards case-insensitively across English words and Persian explanations`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(initialCards = sampleDeck(), clock = { fixedNow })
        val viewModel = VocabulariesViewModel(repository = repo, clock = { fixedNow })

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.cards.size)

        // Search English word (case-insensitive)
        viewModel.onSearchQueryChange("ephem")
        advanceUntilIdle()
        assertEquals(listOf("Ephemeral"), viewModel.uiState.value.cards.map { it.word })

        // Search Persian explanation
        viewModel.onSearchQueryChange("تاب‌آور")
        advanceUntilIdle()
        assertEquals(listOf("Resilient"), viewModel.uiState.value.cards.map { it.word })

        viewModel.onClearFilters()
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.cards.size)
        assertFalse(viewModel.uiState.value.hasActiveFilters)

        collectJob.cancel()
    }

    @Test
    fun `box and due filters narrow cards accurately`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(initialCards = sampleDeck(), clock = { fixedNow })
        val viewModel = VocabulariesViewModel(repository = repo, clock = { fixedNow })

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.onFilterSelected(VocabularyFilter.DUE_NOW)
        advanceUntilIdle()
        assertEquals(listOf("Ephemeral"), viewModel.uiState.value.cards.map { it.word })

        viewModel.onFilterSelected(VocabularyFilter.BOX_3)
        advanceUntilIdle()
        assertEquals(listOf("Pragmatic"), viewModel.uiState.value.cards.map { it.word })

        viewModel.onFilterSelected(VocabularyFilter.BOX_5)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.cards.isEmpty())
        assertTrue(viewModel.uiState.value.hasActiveFilters)

        collectJob.cancel()
    }

    @Test
    fun `updateCard preserves box level unless resetToBox1 is requested`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(initialCards = sampleDeck(), clock = { fixedNow })
        val viewModel = VocabulariesViewModel(repository = repo, clock = { fixedNow })

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        // Edit without resetting box
        viewModel.onUpdateCard(
            id = 3L,
            word = "Pragmatic (adj)",
            explanation = "عمل‌گرا و واقع‌گرا",
            resetToBox1 = false,
        )
        advanceUntilIdle()

        val keptBoxCard = repo.getCardById(3L)!!
        assertEquals("Pragmatic (adj)", keptBoxCard.word)
        assertEquals(3, keptBoxCard.boxLevel)
        assertEquals(fixedNow + 3L * day, keptBoxCard.nextReviewAt)

        // Edit WITH resetToBox1 = true
        viewModel.onUpdateCard(
            id = 3L,
            word = "Pragmatic",
            explanation = "عمل‌گرا",
            resetToBox1 = true,
        )
        advanceUntilIdle()

        val resetCard = repo.getCardById(3L)!!
        assertEquals(1, resetCard.boxLevel)
        assertEquals(fixedNow, resetCard.nextReviewAt)

        collectJob.cancel()
    }

    @Test
    fun `delete and restore preserves exact card metadata for Undo`() = runTest(testDispatcher) {
        val original = Flashcard(
            id = 3L,
            word = "Pragmatic",
            explanation = "عمل‌گرا",
            boxLevel = 3,
            nextReviewAt = fixedNow + 3L * day,
            createdAt = fixedNow - 10_000L,
            lastReviewedAt = fixedNow - 1_000L,
        )
        val repo = FakeFlashcardRepository(initialCards = listOf(original), clock = { fixedNow })
        val viewModel = VocabulariesViewModel(repository = repo, clock = { fixedNow })

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.onDeleteCard(original)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.cards.isEmpty())
        assertEquals(0, viewModel.uiState.value.totalCount)

        viewModel.onRestoreCard(original)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.totalCount)
        assertEquals(original, repo.getCardById(original.id))

        collectJob.cancel()
    }

    private fun sampleDeck(): List<Flashcard> = listOf(
        Flashcard(
            id = 1L,
            word = "Ephemeral",
            explanation = "گذرا و زودگذر",
            boxLevel = 1,
            nextReviewAt = fixedNow,
            createdAt = fixedNow - 3_000L,
        ),
        Flashcard(
            id = 2L,
            word = "Resilient",
            explanation = "تاب‌آور و انعطاف‌پذیر",
            boxLevel = 2,
            nextReviewAt = fixedNow + 1L * day,
            createdAt = fixedNow - 2_000L,
        ),
        Flashcard(
            id = 3L,
            word = "Pragmatic",
            explanation = "عمل‌گرا",
            boxLevel = 3,
            nextReviewAt = fixedNow + 3L * day,
            createdAt = fixedNow - 1_000L,
        ),
    )
}
