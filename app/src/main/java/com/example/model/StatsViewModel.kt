package com.example.model

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.DeckBackupCodec
import com.example.data.local.ReviewLogEntity
import com.example.data.repository.FlashcardRepository
import com.example.domain.LeitnerScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@Immutable
data class BoxDistributionEntry(
    val boxLevel: Int,
    val count: Int,
    val fraction: Float,
)

@Immutable
data class DailyActivityPoint(
    val dayLabel: String,
    val knownCount: Int,
    val reviewCount: Int,
) {
    val totalCount: Int
        get() = knownCount + reviewCount
}

@Immutable
data class StatsUiState(
    val totalCards: Int = 0,
    val dueNowCount: Int = 0,
    val masteryPercent: Int = 0,
    val totalLifetimeSwipes: Int = 0,
    val boxDistribution: List<BoxDistributionEntry> = (1..5).map {
        BoxDistributionEntry(boxLevel = it, count = 0, fraction = 0f)
    },
    val dailyActivity: List<DailyActivityPoint> = emptyList(),
) {
    val hasRecentActivity: Boolean
        get() = dailyActivity.any { it.totalCount > 0 }
}

class StatsViewModel(
    private val repository: FlashcardRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val timeZone: TimeZone = TimeZone.getDefault(),
) : ViewModel() {

    private val sevenDayStartMillis: Long
        get() = startOfDayMillis(offsetDays = -6, now = clock(), timeZone = timeZone)

    val uiState: StateFlow<StatsUiState> = combine(
        repository.observeAllCards(),
        repository.observeReviewLogsSince(sevenDayStartMillis),
        repository.observeTotalReviewsCount(),
    ) { allCards, recentLogs, totalSwipes ->
        val now = clock()
        buildStatsUiState(
            allCards = allCards,
            recentLogs = recentLogs,
            totalSwipes = totalSwipes,
            now = now,
            timeZone = timeZone,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState(),
    )

    suspend fun exportDeckAsJson(): String? {
        val cards = repository.observeAllCards().first()
        if (cards.isEmpty()) return null
        return DeckBackupCodec.encode(cards = cards, exportedAt = clock())
    }

    fun parseBackupJson(rawJson: String): Result<List<Flashcard>> {
        return DeckBackupCodec.decode(rawJson = rawJson, fallbackNow = clock())
            .map { payload -> payload.cards }
    }

    suspend fun importCards(cards: List<Flashcard>, replaceExisting: Boolean): Int {
        return repository.importBackupCards(cards = cards, replaceExisting = replaceExisting)
    }

    companion object {
        fun buildStatsUiState(
            allCards: List<Flashcard>,
            recentLogs: List<ReviewLogEntity>,
            totalSwipes: Int,
            now: Long,
            timeZone: TimeZone = TimeZone.getDefault(),
        ): StatsUiState {
            val total = allCards.size
            val dueNow = allCards.count { it.nextReviewAt <= now }

            val countsByBox = (1..LeitnerScheduler.MAX_BOX).map { box ->
                allCards.count { it.boxLevel.coerceIn(LeitnerScheduler.MIN_BOX, LeitnerScheduler.MAX_BOX) == box }
            }
            val distribution = countsByBox.mapIndexed { index, count ->
                BoxDistributionEntry(
                    boxLevel = index + 1,
                    count = count,
                    fraction = if (total == 0) 0f else count.toFloat() / total.toFloat(),
                )
            }

            // Weighted mastery score: Box 1 = 0%, Box 2 = 25%, Box 3 = 50%, Box 4 = 75%, Box 5 = 100%
            val masteryPercent = if (total == 0) {
                0
            } else {
                val totalWeight = allCards.sumOf { card ->
                    (card.boxLevel.coerceIn(LeitnerScheduler.MIN_BOX, LeitnerScheduler.MAX_BOX) - 1) * 25
                }
                (totalWeight.toFloat() / total.toFloat()).roundToInt().coerceIn(0, 100)
            }

            val dayFormat = SimpleDateFormat("EEE", Locale.US).apply {
                this.timeZone = timeZone
            }
            val dailyPoints = (-6..0).map { dayOffset ->
                val dayStart = startOfDayMillis(offsetDays = dayOffset, now = now, timeZone = timeZone)
                val dayEnd = startOfDayMillis(offsetDays = dayOffset + 1, now = now, timeZone = timeZone)
                val logsForDay = recentLogs.filter { it.reviewedAt in dayStart until dayEnd }
                DailyActivityPoint(
                    dayLabel = dayFormat.format(Date(dayStart)),
                    knownCount = logsForDay.count { it.isKnown },
                    reviewCount = logsForDay.count { !it.isKnown },
                )
            }

            return StatsUiState(
                totalCards = total,
                dueNowCount = dueNow,
                masteryPercent = masteryPercent,
                totalLifetimeSwipes = totalSwipes,
                boxDistribution = distribution,
                dailyActivity = dailyPoints,
            )
        }

        private fun startOfDayMillis(offsetDays: Int, now: Long, timeZone: TimeZone): Long {
            val calendar = Calendar.getInstance(timeZone).apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, offsetDays)
            }
            return calendar.timeInMillis
        }

        fun factory(repository: FlashcardRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(StatsViewModel::class.java)) {
                        return StatsViewModel(repository = repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
