package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.model.Flashcard
import com.example.ui.theme.LeitnerTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pure gesture-driven flashcard stack:
 * - Active top card (#5C5C5C)
 * - Up to 2 narrower darker peeking cards beneath the bottom edge (#383839, #28282A)
 * - During horizontal swipe, underlying cards smoothly move up and expand to match the active card's exact size
 * - Tap to 3D flip, Swipe Right to promote, Swipe Left to reset/keep reviewing.
 */
@Composable
fun SwipeableFlashcardDeck(
    activeCard: Flashcard,
    nextCard: Flashcard?,
    thirdCard: Flashcard?,
    currentPosition: Int,
    totalSessionCards: Int,
    cardInstanceKey: Long,
    isSpeaking: Boolean,
    onSpeakWord: (String) -> Unit,
    onSwipedRightKnown: () -> Unit,
    onSwipedLeftKeepReviewing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(320f) }
        val containerHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(360f) }
        val commitThresholdPx = containerWidthPx * 0.28f
        val exitDistancePx = containerWidthPx * 1.45f
        val layer2PeekPx = with(density) { 14.dp.toPx() }
        val layer3PeekPx = with(density) { 26.dp.toPx() }

        val offsetX = remember(cardInstanceKey) { Animatable(0f) }
        var isFlipped by remember(cardInstanceKey) { mutableStateOf(false) }
        var isExiting by remember(cardInstanceKey) { mutableStateOf(false) }

        val dragProgress = (abs(offsetX.value) / commitThresholdPx).coerceIn(0f, 1f)
        val swipeFraction = (offsetX.value / commitThresholdPx).coerceIn(-1f, 1f)

        suspend fun animateExit(isRight: Boolean) {
            if (isExiting) return
            isExiting = true
            val targetX = if (isRight) exitDistancePx else -exitDistancePx
            offsetX.animateTo(
                targetValue = targetX,
                animationSpec = tween(
                    durationMillis = 240,
                    easing = FastOutSlowInEasing,
                ),
            )
            if (isRight) {
                onSwipedRightKnown()
            } else {
                onSwipedLeftKeepReviewing()
            }
        }

        // Layer 3: Deepest peeking card (#28282A) -> expands 0.80f -> 0.90f and rises 26dp -> 14dp
        if (thirdCard != null) {
            val scale = 0.80f + (0.10f * dragProgress)
            val peekPx = layer3PeekPx - ((layer3PeekPx - layer2PeekPx) * dragProgress)
            val translateY = (0.5f * (1f - scale) * containerHeightPx) + peekPx

            StackedPreviewCard(
                layerSurface = colors.stackedCardLayer3,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationY = translateY
                    },
            )
        }

        // Layer 2: Second peeking card (#383839) -> expands 0.90f -> 1.00f and rises 14dp -> 0dp
        if (nextCard != null) {
            val scale = 0.90f + (0.10f * dragProgress)
            val peekPx = layer2PeekPx * (1f - dragProgress)
            val translateY = (0.5f * (1f - scale) * containerHeightPx) + peekPx

            StackedPreviewCard(
                layerSurface = colors.stackedCardLayer2,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationY = translateY
                    },
            )
        }

        // Layer 1: Active interactive top card (#5C5C5C)
        key(cardInstanceKey) {
            val interactionSource = remember { MutableInteractionSource() }

            FlippableFlashcard(
                card = activeCard,
                currentPosition = currentPosition,
                totalSessionCards = totalSessionCards,
                isFlipped = isFlipped,
                swipeFraction = swipeFraction,
                isSpeaking = isSpeaking,
                onSpeakWord = onSpeakWord,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("active_flashcard")
                    .graphicsLayer {
                        val currentOffsetX = offsetX.value
                        translationX = currentOffsetX
                        translationY = (abs(currentOffsetX) / containerWidthPx) * 22f
                        rotationZ = ((currentOffsetX / containerWidthPx) * 14f).coerceIn(-18f, 18f)
                    }
                    .pointerInput(cardInstanceKey, commitThresholdPx, exitDistancePx) {
                        var crossedThreshold = false

                        detectHorizontalDragGestures(
                            onDragStart = {
                                crossedThreshold = abs(offsetX.value) >= commitThresholdPx
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                if (isExiting) return@detectHorizontalDragGestures
                                change.consume()
                                val updatedX = offsetX.value + dragAmount
                                val nowPastThreshold = abs(updatedX) >= commitThresholdPx
                                if (nowPastThreshold && !crossedThreshold) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                crossedThreshold = nowPastThreshold
                                scope.launch {
                                    offsetX.snapTo(updatedX)
                                }
                            },
                            onDragEnd = {
                                if (isExiting) return@detectHorizontalDragGestures
                                val currentX = offsetX.value
                                if (abs(currentX) >= commitThresholdPx) {
                                    scope.launch { animateExit(isRight = currentX > 0f) }
                                } else {
                                    scope.launch {
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                if (isExiting) return@detectHorizontalDragGestures
                                scope.launch {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        enabled = !isExiting,
                    ) {
                        if (abs(offsetX.value) < 8f && !isExiting) {
                            isFlipped = !isFlipped
                        }
                    },
            )
        }
    }
}
