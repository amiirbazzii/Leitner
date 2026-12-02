package com.example.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.CardMutationEvent
import com.example.data.repository.FlashcardRepository
import com.example.domain.LeitnerScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReviewViewModel(
    private val repository: FlashcardRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewSessionUiState())
    val uiState: StateFlow<ReviewSessionUiState> = _uiState.asStateFlow()

    init {
        observeLiveBoxCounts()
        observeCardMutations()
        initializeSession()
    }

    private fun observeLiveBoxCounts() {
        viewModelScope.launch {
            repository.observeAllCards().collect { allCards ->
                val now = clock()
                val counts = (LeitnerScheduler.MIN_BOX..LeitnerScheduler.MAX_BOX).associateWith { level ->
                    allCards.count { it.boxLevel == level }
                }
                val dueCounts = (LeitnerScheduler.MIN_BOX..LeitnerScheduler.MAX_BOX).associateWith { level ->
                    allCards.count { it.boxLevel == level && it.nextReviewAt <= now }
                }
                _uiState.update { state ->
                    state.copy(
                        boxCounts = counts,
                        boxDueCounts = dueCounts,
                    )
                }
            }
        }
    }

    private fun observeCardMutations() {
        viewModelScope.launch {
            repository.cardEvents.collect { event ->
                when (event) {
                    is CardMutationEvent.Added -> handleCardAdded(event.card)
                    is CardMutationEvent.Updated -> handleCardUpdated(event.card, event.wasResetToBox1)
                    is CardMutationEvent.Deleted -> handleCardDeleted(event.cardId)
                    is CardMutationEvent.Restored -> handleCardRestored(event.card)
                    CardMutationEvent.DeckReloaded -> reloadCurrentScope()
                }
            }
        }
    }

    private fun initializeSession() {
        viewModelScope.launch {
            repository.seedInitialCardsIfEmpty()
            val now = clock()
            val allCards = repository.observeAllCards().first()
            val firstDueBox = (LeitnerScheduler.MIN_BOX..LeitnerScheduler.MAX_BOX).firstOrNull { level ->
                allCards.any { it.boxLevel == level && it.nextReviewAt <= now }
            } ?: LeitnerScheduler.MIN_BOX

            loadScopeInternal(
                targetScope = ReviewScope.Box(firstDueBox),
                reviewAhead = false,
            )
        }
    }

    fun onSelectBox(boxLevel: Int) {
        val clamped = boxLevel.coerceIn(LeitnerScheduler.MIN_BOX, LeitnerScheduler.MAX_BOX)
        viewModelScope.launch {
            loadScopeInternal(
                targetScope = ReviewScope.Box(clamped),
                reviewAhead = false,
            )
        }
    }

    fun onSetReviewScope(scope: ReviewScope) {
        viewModelScope.launch {
            loadScopeInternal(
                targetScope = scope,
                reviewAhead = scope is ReviewScope.AllCards,
            )
        }
    }

    /**
     * Enables Review Ahead for the currently selected box, loading every card in that box
     * regardless of [Flashcard.nextReviewAt].
     */
    fun onReviewAllInSelectedBox() {
        val targetBox = _uiState.value.selectedBox
        viewModelScope.launch {
            loadScopeInternal(
                targetScope = ReviewScope.Box(targetBox),
                reviewAhead = true,
            )
        }
    }

    private suspend fun reloadCurrentScope() {
        val currentState = _uiState.value
        loadScopeInternal(
            targetScope = currentState.scope,
            reviewAhead = currentState.isReviewAheadMode,
        )
    }

    private suspend fun loadScopeInternal(
        targetScope: ReviewScope,
        reviewAhead: Boolean,
    ) {
        val now = clock()
        val cards = when (targetScope) {
            is ReviewScope.Box -> {
                if (reviewAhead) {
                    repository.getAllCardsForBoxSnapshot(targetScope.level)
                } else {
                    repository.getDueCardsForBoxSnapshot(targetScope.level, now)
                }
            }
            ReviewScope.AllDue -> repository.getDueCardsSnapshot(now)
            ReviewScope.AllCards -> repository.getAllCardsForPracticeAhead()
        }

        val resolvedSelectedBox = when (targetScope) {
            is ReviewScope.Box -> targetScope.level
            else -> _uiState.value.selectedBox
        }

        _uiState.update { state ->
            state.copy(
                isLoading = false,
                scope = targetScope,
                selectedBox = resolvedSelectedBox,
                isReviewAheadMode = reviewAhead || targetScope is ReviewScope.AllCards,
                queue = cards,
                totalSessionCards = cards.size,
                knownCount = 0,
                reviewedAttempts = 0,
                cardInstanceKey = state.cardInstanceKey + 1L,
            )
        }
    }

    private fun matchesCurrentScope(card: Flashcard, scope: ReviewScope): Boolean = when (scope) {
        is ReviewScope.Box -> card.boxLevel == scope.level
        ReviewScope.AllDue, ReviewScope.AllCards -> true
    }

    private fun handleCardAdded(card: Flashcard) {
        _uiState.update { state ->
            if (state.isLoading || state.queue.any { it.id == card.id }) return@update state
            if (!matchesCurrentScope(card, state.scope)) return@update state

            if (state.queue.isEmpty()) {
                state.copy(
                    queue = listOf(card),
                    totalSessionCards = 1,
                    knownCount = 0,
                    reviewedAttempts = 0,
                    cardInstanceKey = state.cardInstanceKey + 1L,
                )
            } else {
                state.copy(
                    queue = state.queue + card,
                    totalSessionCards = state.totalSessionCards + 1,
                )
            }
        }
    }

    private fun handleCardUpdated(card: Flashcard, wasResetToBox1: Boolean) {
        _uiState.update { state ->
            if (state.isLoading) return@update state
            val indexInQueue = state.queue.indexOfFirst { it.id == card.id }
            val stillInScope = matchesCurrentScope(card, state.scope)

            when {
                indexInQueue >= 0 && stillInScope -> state.copy(
                    queue = state.queue.map { existing ->
                        if (existing.id == card.id) card else existing
                    },
                )
                indexInQueue >= 0 && !stillInScope -> {
                    val updatedQueue = state.queue.filterNot { it.id == card.id }
                    val updatedTotal = (state.totalSessionCards - 1).coerceAtLeast(state.knownCount)
                    state.copy(
                        queue = updatedQueue,
                        totalSessionCards = updatedTotal,
                        cardInstanceKey = if (indexInQueue == 0) state.cardInstanceKey + 1L else state.cardInstanceKey,
                    )
                }
                indexInQueue == -1 && wasResetToBox1 && stillInScope -> {
                    if (state.queue.isEmpty()) {
                        state.copy(
                            queue = listOf(card),
                            totalSessionCards = 1,
                            knownCount = 0,
                            reviewedAttempts = 0,
                            cardInstanceKey = state.cardInstanceKey + 1L,
                        )
                    } else {
                        state.copy(
                            queue = state.queue + card,
                            totalSessionCards = state.totalSessionCards + 1,
                        )
                    }
                }
                else -> state
            }
        }
    }

    private fun handleCardDeleted(cardId: Long) {
        _uiState.update { state ->
            if (state.isLoading) return@update state
            val index = state.queue.indexOfFirst { it.id == cardId }
            if (index == -1) return@update state

            val updatedQueue = state.queue.filterNot { it.id == cardId }
            val wasTopCard = index == 0
            val updatedTotal = (state.totalSessionCards - 1).coerceAtLeast(state.knownCount)

            state.copy(
                queue = updatedQueue,
                totalSessionCards = updatedTotal,
                cardInstanceKey = if (wasTopCard) state.cardInstanceKey + 1L else state.cardInstanceKey,
            )
        }
    }

    private fun handleCardRestored(card: Flashcard) {
        val isDueNow = card.nextReviewAt <= clock()
        _uiState.update { state ->
            if (state.isLoading || state.queue.any { it.id == card.id }) return@update state
            if (!matchesCurrentScope(card, state.scope)) return@update state
            if (!isDueNow && !state.isReviewAheadMode) return@update state

            if (state.queue.isEmpty()) {
                state.copy(
                    queue = listOf(card),
                    totalSessionCards = 1,
                    knownCount = 0,
                    reviewedAttempts = 0,
                    cardInstanceKey = state.cardInstanceKey + 1L,
                )
            } else {
                state.copy(
                    queue = state.queue + card,
                    totalSessionCards = state.totalSessionCards + 1,
                )
            }
        }
    }

    fun onAddCard(word: String, explanation: String) {
        viewModelScope.launch {
            repository.addCard(word = word, explanation = explanation, now = clock())
        }
    }

    /**
     * Swipe Right ("I know it"):
     * Removes the card from the active queue and promotes it to (boxLevel + 1).coerceAtMost(5)
     * in Room, updating live boxCounts in real time.
     */
    fun onCardMarkedKnown() {
        val currentCard = _uiState.value.activeCard ?: return
        val now = clock()

        _uiState.update { state ->
            if (state.queue.isEmpty()) return@update state
            state.copy(
                queue = state.queue.drop(1),
                knownCount = state.knownCount + 1,
                reviewedAttempts = state.reviewedAttempts + 1,
                cardInstanceKey = state.cardInstanceKey + 1L,
            )
        }

        viewModelScope.launch {
            repository.markCardKnown(currentCard, now)
        }
    }

    /**
     * Swipe Left ("Keep reviewing"):
     * Resets the card to Box 1 in Room (updating boxCounts live).
     * - When reviewing Box 1 (or AllDue/AllCards): re-queues the demoted card at the back of the session.
     * - When reviewing Boxes 2..5: removes it from the current box's session since it has moved to Box 1.
     */
    fun onCardKeepReviewing() {
        val currentState = _uiState.value
        val currentCard = currentState.activeCard ?: return
        val now = clock()
        val demotedCard = LeitnerScheduler.scheduleKeepReviewing(currentCard, now)

        val movesOutOfCurrentBox = currentState.scope is ReviewScope.Box &&
            currentState.scope.level > LeitnerScheduler.MIN_BOX

        _uiState.update { state ->
            if (state.queue.isEmpty()) return@update state
            if (movesOutOfCurrentBox) {
                val updatedTotal = (state.totalSessionCards - 1).coerceAtLeast(state.knownCount)
                state.copy(
                    queue = state.queue.drop(1),
                    totalSessionCards = updatedTotal,
                    reviewedAttempts = state.reviewedAttempts + 1,
                    cardInstanceKey = state.cardInstanceKey + 1L,
                )
            } else {
                state.copy(
                    queue = state.queue.drop(1) + demotedCard,
                    reviewedAttempts = state.reviewedAttempts + 1,
                    cardInstanceKey = state.cardInstanceKey + 1L,
                )
            }
        }

        viewModelScope.launch {
            repository.markCardKeepReviewing(currentCard, now)
        }
    }

    companion object {
        fun factory(repository: FlashcardRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ReviewViewModel::class.java)) {
                        return ReviewViewModel(repository = repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
