package com.example.model

import com.example.data.local.ReviewLogEntity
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
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedNow = 1_700_050_000_000L
    private val day = LeitnerScheduler.MILLIS_PER_DAY
    private val utc = TimeZone.getTimeZone("UTC")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `buildStatsUiState computes box distribution, weighted mastery, and 7-day activity`() {
        val cards = listOf(
            Flashcard(1L, "One", "یک", boxLevel = 1, nextReviewAt = fixedNow - 100L, createdAt = fixedNow),
            Flashcard(2L, "Two", "دو", boxLevel = 3, nextReviewAt = fixedNow + day, createdAt = fixedNow),
            Flashcard(3L, "Three", "سه", boxLevel = 5, nextReviewAt = fixedNow + 14 * day, createdAt = fixedNow),
        )
        // Weights: Box 1 = 0, Box 3 = 50, Box 5 = 100 -> average = 50%
        val logs = listOf(
            ReviewLogEntity(1L, 1L, isKnown = true, previousBox = 1, newBox = 2, reviewedAt = fixedNow - 1_000L),
            ReviewLogEntity(2L, 2L, isKnown = false, previousBox = 2, newBox = 1, reviewedAt = fixedNow - 500L),
            ReviewLogEntity(3L, 3L, isKnown = true, previousBox = 4, newBox = 5, reviewedAt = fixedNow - (2 * day)),
        )

        val state = StatsViewModel.buildStatsUiState(
            allCards = cards,
            recentLogs = logs,
            totalSwipes = 12,
            now = fixedNow,
            timeZone = utc,
        )

        assertEquals(3, state.totalCards)
        assertEquals(1, state.dueNowCount)
        assertEquals(50, state.masteryPercent)
        assertEquals(12, state.totalLifetimeSwipes)

        assertEquals(1, state.boxDistribution[0].count) // Box 1
        assertEquals(0, state.boxDistribution[1].count) // Box 2
        assertEquals(1, state.boxDistribution[2].count) // Box 3
        assertEquals(0, state.boxDistribution[3].count) // Box 4
        assertEquals(1, state.boxDistribution[4].count) // Box 5

        assertEquals(7, state.dailyActivity.size)
        assertTrue(state.hasRecentActivity)
        val todayPoint = state.dailyActivity.last()
        assertEquals(1, todayPoint.knownCount)
        assertEquals(1, todayPoint.reviewCount)
        assertEquals(2, todayPoint.totalCount)
    }

    @Test
    fun `importing backup cards triggers ReviewViewModel deck reload`() = runTest(testDispatcher) {
        val repo = FakeFlashcardRepository(
            initialCards = listOf(
                Flashcard(1L, "OldWord", "قدیمی", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow),
            ),
            clock = { fixedNow },
        )
        val reviewViewModel = ReviewViewModel(repository = repo, clock = { fixedNow })
        val statsViewModel = StatsViewModel(repository = repo, clock = { fixedNow }, timeZone = utc)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            statsViewModel.uiState.collect()
        }
        advanceUntilIdle()
        assertEquals("OldWord", reviewViewModel.uiState.value.activeCard?.word)

        val importedCards = listOf(
            Flashcard(0L, "RestoredA", "بازیابی اول", boxLevel = 1, nextReviewAt = fixedNow, createdAt = fixedNow),
            Flashcard(0L, "RestoredB", "بازیابی دوم", boxLevel = 4, nextReviewAt = fixedNow + 7 * day, createdAt = fixedNow),
        )
        statsViewModel.importCards(importedCards, replaceExisting = true)
        advanceUntilIdle()

        assertEquals(2, statsViewModel.uiState.value.totalCards)
        assertEquals(1, statsViewModel.uiState.value.dueNowCount)
        assertFalse(reviewViewModel.uiState.value.isSessionComplete)
        assertEquals("RestoredA", reviewViewModel.uiState.value.activeCard?.word)

        collectJob.cancel()
    }
}
