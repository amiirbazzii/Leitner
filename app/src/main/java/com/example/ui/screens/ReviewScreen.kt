package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ReviewSessionUiState
import com.example.model.ReviewViewModel
import com.example.model.SampleFlashcards
import com.example.ui.components.AddEditCardSheet
import com.example.ui.components.BoxStageStatusCard
import com.example.ui.components.LeitnerBoxStrip
import com.example.ui.components.ReviewTopHeader
import com.example.ui.components.SwipeableFlashcardDeck
import com.example.ui.theme.LeitnerTheme
import com.example.ui.theme.dotGridBackground
import kotlinx.coroutines.launch

@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel,
    isSpeaking: Boolean,
    onSpeakWord: (String) -> Boolean,
    onStopSpeaking: () -> Unit,
    onOpenVocabularies: () -> Unit,
    onOpenStats: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ReviewScreenContent(
        uiState = uiState,
        isSpeaking = isSpeaking,
        onSpeakWord = onSpeakWord,
        onSelectBox = { level ->
            onStopSpeaking()
            viewModel.onSelectBox(level)
        },
        onCardMarkedKnown = {
            onStopSpeaking()
            viewModel.onCardMarkedKnown()
        },
        onCardKeepReviewing = {
            onStopSpeaking()
            viewModel.onCardKeepReviewing()
        },
        onReviewAllInSelectedBox = {
            onStopSpeaking()
            viewModel.onReviewAllInSelectedBox()
        },
        onAddCard = viewModel::onAddCard,
        onOpenVocabularies = {
            onStopSpeaking()
            onOpenVocabularies()
        },
        onOpenStats = {
            onStopSpeaking()
            onOpenStats()
        },
    )
}

@Composable
fun ReviewScreenContent(
    uiState: ReviewSessionUiState,
    isSpeaking: Boolean,
    onSpeakWord: (String) -> Boolean,
    onSelectBox: (Int) -> Unit,
    onCardMarkedKnown: () -> Unit,
    onCardKeepReviewing: () -> Unit,
    onReviewAllInSelectedBox: () -> Unit,
    onAddCard: (word: String, explanation: String) -> Unit,
    onOpenVocabularies: () -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddCardSheet by remember { mutableStateOf(false) }
    val cardAddedTemplate = stringResource(R.string.snackbar_card_added)
    val ttsUnavailableMessage = stringResource(R.string.tts_unavailable)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = colors.cardStacked,
                    contentColor = colors.primaryInk,
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = colors.hairlineBorder,
                        shape = RoundedCornerShape(16.dp),
                    ),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // 1. Monochrome top bar (#1B1B1C) with bottom divider
            ReviewTopHeader(
                onOpenVocabularies = onOpenVocabularies,
                onAddWordClick = { showAddCardSheet = true },
                onOpenStats = onOpenStats,
            )

            // 2. Interactive horizontal Leitner Box strip (Box 1..5) over #1B1B1C dot-grid canvas
            LeitnerBoxStrip(
                selectedBox = uiState.selectedBox,
                boxCounts = uiState.boxCounts,
                onSelectBox = onSelectBox,
            )

            // 3. Full-bleed gesture-only flashcard stage below the boxes (#1B1B1C + 10% black tint + dot-grid)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .dotGridBackground(
                        backgroundColor = colors.canvas,
                        tintOverlay = colors.stageBlackTint,
                        dotColor = colors.dotGrid,
                    )
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 520.dp)
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = 24.dp,
                            bottom = 52.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val contentStage = when {
                        uiState.isLoading -> ReviewContentStage.LOADING
                        uiState.isSessionComplete -> ReviewContentStage.BOX_STATUS
                        else -> ReviewContentStage.ACTIVE_DECK
                    }
                    val stageKey = ReviewStageKey(
                        stage = contentStage,
                        selectedBox = uiState.selectedBox,
                    )

                    AnimatedContent(
                        targetState = stageKey,
                        transitionSpec = {
                            val boxChanged = targetState.selectedBox != initialState.selectedBox &&
                                initialState.stage != ReviewContentStage.LOADING &&
                                targetState.stage != ReviewContentStage.LOADING

                            if (boxChanged) {
                                val movingForward = targetState.selectedBox > initialState.selectedBox
                                val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(
                                    durationMillis = 280,
                                    easing = FastOutSlowInEasing,
                                )
                                if (movingForward) {
                                    // Moving to a higher box (e.g. Box 3 -> Box 4): old slides left, new enters from right
                                    (slideInHorizontally(slideSpec) { fullWidth -> fullWidth } + fadeIn(tween(220)))
                                        .togetherWith(
                                            slideOutHorizontally(slideSpec) { fullWidth -> -fullWidth } + fadeOut(tween(180)),
                                        )
                                } else {
                                    // Moving to a lower box (e.g. Box 3 -> Box 2/1): old slides right, new enters from left
                                    (slideInHorizontally(slideSpec) { fullWidth -> -fullWidth } + fadeIn(tween(220)))
                                        .togetherWith(
                                            slideOutHorizontally(slideSpec) { fullWidth -> fullWidth } + fadeOut(tween(180)),
                                        )
                                }
                            } else {
                                (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240)))
                                    .togetherWith(fadeOut(tween(160)))
                            }
                        },
                        contentAlignment = Alignment.Center,
                        label = "review_stage_transition",
                    ) { key ->
                        when (key.stage) {
                            ReviewContentStage.LOADING -> {
                                CircularProgressIndicator(
                                    color = colors.primaryInk,
                                    trackColor = colors.cardStacked,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(36.dp),
                                )
                            }

                            ReviewContentStage.BOX_STATUS -> {
                                BoxStageStatusCard(
                                    selectedBox = uiState.selectedBox,
                                    selectedBoxTotalCount = uiState.selectedBoxTotalCount,
                                    box1TotalCount = uiState.boxCounts[1] ?: 0,
                                    onReviewAllInBox = onReviewAllInSelectedBox,
                                    onAddWordClick = { showAddCardSheet = true },
                                    onGoToBox1 = { onSelectBox(1) },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            ReviewContentStage.ACTIVE_DECK -> {
                                val activeCard = uiState.activeCard
                                if (activeCard != null) {
                                    SwipeableFlashcardDeck(
                                        activeCard = activeCard,
                                        nextCard = uiState.nextCard,
                                        thirdCard = uiState.thirdCard,
                                        currentPosition = uiState.currentPosition,
                                        totalSessionCards = uiState.totalSessionCards,
                                        cardInstanceKey = uiState.cardInstanceKey,
                                        isSpeaking = isSpeaking,
                                        onSpeakWord = { word ->
                                            val started = onSpeakWord(word)
                                            if (!started) {
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    snackbarHostState.showSnackbar(
                                                        message = ttsUnavailableMessage,
                                                        duration = SnackbarDuration.Short,
                                                    )
                                                }
                                            }
                                        },
                                        onSwipedRightKnown = onCardMarkedKnown,
                                        onSwipedLeftKeepReviewing = onCardKeepReviewing,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCardSheet) {
        AddEditCardSheet(
            editingCard = null,
            onDismiss = { showAddCardSheet = false },
            onSave = { word, explanation, _ ->
                showAddCardSheet = false
                onAddCard(word, explanation)
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = String.format(cardAddedTemplate, word),
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }
}

private enum class ReviewContentStage {
    LOADING,
    ACTIVE_DECK,
    BOX_STATUS,
}

private data class ReviewStageKey(
    val stage: ReviewContentStage,
    val selectedBox: Int,
)

@Preview(showBackground = true, backgroundColor = 0xFF1B1B1C)
@Composable
private fun ReviewScreenPreview() {
    LeitnerTheme {
        ReviewScreenContent(
            uiState = ReviewSessionUiState(
                isLoading = false,
                selectedBox = 1,
                boxCounts = mapOf(1 to 24, 2 to 36, 3 to 48, 4 to 60, 5 to 12),
                boxDueCounts = mapOf(1 to 24, 2 to 10, 3 to 4, 4 to 0, 5 to 0),
                queue = SampleFlashcards.demoDeck,
                totalSessionCards = 24,
            ),
            isSpeaking = false,
            onSpeakWord = { true },
            onSelectBox = {},
            onCardMarkedKnown = {},
            onCardKeepReviewing = {},
            onReviewAllInSelectedBox = {},
            onAddCard = { _, _ -> },
            onOpenVocabularies = {},
            onOpenStats = {},
        )
    }
}
