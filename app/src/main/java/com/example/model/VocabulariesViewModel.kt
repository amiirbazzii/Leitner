package com.example.model

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.FlashcardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class VocabularyFilter {
    ALL,
    DUE_NOW,
    BOX_1,
    BOX_2,
    BOX_3,
    BOX_4,
    BOX_5,
}

@Immutable
data class VocabulariesUiState(
    val cards: List<Flashcard> = emptyList(),
    val totalCount: Int = 0,
    val dueCount: Int = 0,
    val searchQuery: String = "",
    val selectedFilter: VocabularyFilter = VocabularyFilter.ALL,
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() || selectedFilter != VocabularyFilter.ALL
}

class VocabulariesViewModel(
    private val repository: FlashcardRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(VocabularyFilter.ALL)

    val uiState: StateFlow<VocabulariesUiState> = combine(
        repository.observeAllCards(),
        searchQuery,
        selectedFilter,
    ) { allCards, query, filter ->
        val now = clock()
        val trimmedQuery = query.trim()
        val dueCount = allCards.count { it.nextReviewAt <= now }

        val filtered = allCards.filter { card ->
            val matchesFilter = when (filter) {
                VocabularyFilter.ALL -> true
                VocabularyFilter.DUE_NOW -> card.nextReviewAt <= now
                VocabularyFilter.BOX_1 -> card.boxLevel == 1
                VocabularyFilter.BOX_2 -> card.boxLevel == 2
                VocabularyFilter.BOX_3 -> card.boxLevel == 3
                VocabularyFilter.BOX_4 -> card.boxLevel == 4
                VocabularyFilter.BOX_5 -> card.boxLevel == 5
            }

            val matchesSearch = trimmedQuery.isEmpty() ||
                card.word.contains(trimmedQuery, ignoreCase = true) ||
                card.explanation.contains(trimmedQuery, ignoreCase = true)

            matchesFilter && matchesSearch
        }

        VocabulariesUiState(
            cards = filtered,
            totalCount = allCards.size,
            dueCount = dueCount,
            searchQuery = query,
            selectedFilter = filter,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VocabulariesUiState(),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterSelected(filter: VocabularyFilter) {
        selectedFilter.value = filter
    }

    fun onClearFilters() {
        searchQuery.value = ""
        selectedFilter.value = VocabularyFilter.ALL
    }

    fun onAddCard(word: String, explanation: String) {
        viewModelScope.launch {
            repository.addCard(word = word, explanation = explanation, now = clock())
        }
    }

    fun onUpdateCard(
        id: Long,
        word: String,
        explanation: String,
        resetToBox1: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateCardContent(
                id = id,
                word = word,
                explanation = explanation,
                resetToBox1 = resetToBox1,
                now = clock(),
            )
        }
    }

    fun onDeleteCard(card: Flashcard) {
        viewModelScope.launch {
            repository.deleteCardById(card.id)
        }
    }

    fun onRestoreCard(card: Flashcard) {
        viewModelScope.launch {
            repository.restoreCard(card)
        }
    }

    companion object {
        fun factory(repository: FlashcardRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(VocabulariesViewModel::class.java)) {
                        return VocabulariesViewModel(repository = repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
