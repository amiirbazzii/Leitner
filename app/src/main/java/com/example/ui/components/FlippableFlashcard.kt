package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Flashcard
import com.example.ui.theme.LeitnerTheme
import kotlin.math.abs

private val CardCornerShape = RoundedCornerShape(28.dp)

/**
 * Monochrome elevated 3D-flippable flashcard (#5C5C5C) matching the finalized mockup,
 * with semantic Emerald/Coral dynamic swipe feedback strictly during drag.
 */
@Composable
fun FlippableFlashcard(
    card: Flashcard,
    currentPosition: Int,
    totalSessionCards: Int,
    isFlipped: Boolean,
    swipeFraction: Float,
    isSpeaking: Boolean = false,
    onSpeakWord: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val density = LocalDensity.current.density

    val flipRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 360f,
        ),
        label = "card_flip_rotation",
    )

    val absSwipe = abs(swipeFraction).coerceIn(0f, 1f)
    val feedbackStrength = ((absSwipe - 0.14f) / 0.86f).coerceIn(0f, 1f)
    val isRightSwipe = swipeFraction > 0f
    val semanticColor = if (isRightSwipe) colors.known else colors.keepReviewing

    val borderColor = if (feedbackStrength > 0f) {
        lerp(colors.activeCardBorder, semanticColor.copy(alpha = 0.90f), feedbackStrength)
    } else {
        colors.activeCardBorder
    }

    val surfaceTint = if (feedbackStrength > 0f) {
        semanticColor.copy(alpha = 0.12f * feedbackStrength)
    } else {
        Color.Transparent
    }

    Box(modifier = modifier) {
        // 3D Flippable elevated charcoal-gray card body
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = flipRotation
                    cameraDistance = 12f * density
                }
                .clip(CardCornerShape)
                .background(colors.activeCardSurface)
                .background(surfaceTint)
                .border(
                    width = if (feedbackStrength > 0.05f) 1.5.dp else 1.dp,
                    color = borderColor,
                    shape = CardCornerShape,
                ),
        ) {
            if (flipRotation <= 90f) {
                FlashcardFrontFace(
                    card = card,
                    currentPosition = currentPosition,
                    totalSessionCards = totalSessionCards,
                    isSpeaking = isSpeaking,
                    onSpeakClick = { onSpeakWord(card.word) },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                FlashcardBackFace(
                    card = card,
                    currentPosition = currentPosition,
                    totalSessionCards = totalSessionCards,
                    isSpeaking = isSpeaking,
                    onSpeakClick = { onSpeakWord(card.word) },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationY = 180f
                        },
                )
            }
        }

        // Dynamic swipe feedback stamp outside the 3D flip layer so it never mirrors
        if (feedbackStrength > 0.02f) {
            SwipeFeedbackStamp(
                isRightSwipe = isRightSwipe,
                strength = feedbackStrength,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 20.dp),
            )
        }
    }
}

@Composable
private fun CardTopMetaRow(
    boxLevel: Int,
    currentPosition: Int,
    totalSessionCards: Int,
) {
    val colors = LeitnerTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.box_header_uppercase_format, boxLevel),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
            ),
            color = colors.silverInk,
        )
        Text(
            text = stringResource(R.string.card_counter_format, currentPosition, totalSessionCards),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
                letterSpacing = 0.4.sp,
            ),
            color = colors.silverInk,
            modifier = Modifier.testTag("card_counter_badge"),
        )
    }
}

@Composable
private fun FlashcardFrontFace(
    card: Flashcard,
    currentPosition: Int,
    totalSessionCards: Int,
    isSpeaking: Boolean,
    onSpeakClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors

    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        CardTopMetaRow(
            boxLevel = card.boxLevel,
            currentPosition = currentPosition,
            totalSessionCards = totalSessionCards,
        )

        // Centered word + pill TTS speaker button 20.dp below
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = card.word,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 34.sp,
                    lineHeight = 42.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                ),
                color = colors.primaryInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(20.dp))
            SpeakWordPillButton(
                isSpeaking = isSpeaking,
                onClick = onSpeakClick,
            )
        }

        // Bottom anchor: minimal mirrored trapezoid flip glyph + "Tap to flip"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            FlipTrapezoidsGlyph(
                color = colors.silverInk,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.tap_to_flip_cue),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.2.sp,
                ),
                color = colors.silverInk,
            )
        }
    }
}

@Composable
private fun FlashcardBackFace(
    card: Flashcard,
    currentPosition: Int,
    totalSessionCards: Int,
    isSpeaking: Boolean,
    onSpeakClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val paragraphs = remember(card.explanation) {
        card.explanation
            .split("\n\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 22.dp),
    ) {
        CardTopMetaRow(
            boxLevel = card.boxLevel,
            currentPosition = currentPosition,
            totalSessionCards = totalSessionCards,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = card.word,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.primaryInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            )
            SpeakWordPillButton(
                isSpeaking = isSpeaking,
                onClick = onSpeakClick,
                compact = true,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        HorizontalDivider(
            thickness = 1.dp,
            color = colors.cardBackDivider,
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Scrollable BiDi explanation body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            paragraphs.forEachIndexed { index, paragraph ->
                val isExampleBlock = paragraph.startsWith("Example:", ignoreCase = true)
                Text(
                    text = paragraph,
                    style = if (isExampleBlock) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                    color = if (isExampleBlock) colors.boxActiveSubtitle else colors.primaryInk,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (index == 0 && paragraphs.size > 1) {
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlipTrapezoidsGlyph(
                color = colors.silverInk,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.tap_to_show_word_cue),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.2.sp,
                ),
                color = colors.silverInk,
            )
        }
    }
}

/**
 * Pill-shaped monochrome TTS speaker button (#4E4E4E fill, 1dp #737373 border, white icon).
 */
@Composable
private fun SpeakWordPillButton(
    isSpeaking: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isSpeaking) colors.activeCardBorder else colors.speakerPillFill,
        contentColor = colors.primaryInk,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSpeaking) colors.primaryInk.copy(alpha = 0.75f) else colors.speakerPillBorder,
        ),
        modifier = modifier
            .size(
                width = if (compact) 58.dp else 74.dp,
                height = 48.dp,
            )
            .testTag("speak_word_button"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = stringResource(R.string.cd_speak_word),
                tint = colors.primaryInk,
                modifier = Modifier.size(if (compact) 19.dp else 21.dp),
            )
        }
    }
}

/**
 * Minimal flip glyph matching the mockup: two mirrored vertical trapezoids.
 */
@Composable
private fun FlipTrapezoidsGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val gap = w * 0.14f
        val mid = w / 2f

        // Left trapezoid (solid)
        val leftPath = Path().apply {
            moveTo(mid - gap / 2f, h * 0.08f)
            lineTo(mid - gap / 2f, h * 0.92f)
            lineTo(w * 0.06f, h * 0.92f)
            lineTo(w * 0.26f, h * 0.14f)
            close()
        }
        drawPath(path = leftPath, color = color)

        // Right mirrored trapezoid (slightly softer alpha for depth)
        val rightPath = Path().apply {
            moveTo(mid + gap / 2f, h * 0.08f)
            lineTo(w * 0.74f, h * 0.14f)
            lineTo(w * 0.94f, h * 0.92f)
            lineTo(mid + gap / 2f, h * 0.92f)
            close()
        }
        drawPath(path = rightPath, color = color.copy(alpha = 0.65f))
    }
}

@Composable
private fun SwipeFeedbackStamp(
    isRightSwipe: Boolean,
    strength: Float,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val tint = if (isRightSwipe) colors.known else colors.keepReviewing
    val container = if (isRightSwipe) colors.knownTint else colors.keepReviewingTint
    val label = if (isRightSwipe) {
        stringResource(R.string.swipe_label_known)
    } else {
        stringResource(R.string.swipe_label_review)
    }
    val icon = if (isRightSwipe) Icons.Rounded.CheckCircle else Icons.Rounded.Replay

    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = strength
                val scale = 0.88f + (0.12f * strength)
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(colors.canvas.copy(alpha = 0.88f))
            .background(container)
            .border(1.dp, tint.copy(alpha = 0.78f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}

/**
 * Monochrome Leitner box badge used on VocabulariesScreen, StatsScreen, and AddEditCardSheet.
 */
@Composable
fun LeitnerBoxBadge(
    boxLevel: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(colors.cardStacked)
            .border(1.dp, colors.hairlineBorder, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(colors.silverInk),
        )
        Text(
            text = stringResource(R.string.box_level_label, boxLevel),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFeatureSettings = "tnum",
            ),
            color = colors.primaryInk,
        )
    }
}

/**
 * Darker monochrome peeking cards rendered beneath the active #5C5C5C card.
 */
@Composable
fun StackedPreviewCard(
    layerSurface: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(CardCornerShape)
            .background(layerSurface)
            .border(1.dp, colors.stackedCardBorder, CardCornerShape),
    )
}
