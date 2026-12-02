package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.LeitnerScheduler
import com.example.ui.theme.LeitnerTheme
import com.example.ui.theme.dotGridBackground

/**
 * Interactive horizontal Leitner Box strip (Box 1..5) rendered over the monochrome dot-grid
 * background using the imported custom active/inactive pocket artwork drawables.
 */
@Composable
fun LeitnerBoxStrip(
    selectedBox: Int,
    boxCounts: Map<Int, Int>,
    onSelectBox: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val haptic = LocalHapticFeedback.current
    val levels = remember { (LeitnerScheduler.MIN_BOX..LeitnerScheduler.MAX_BOX).toList() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .dotGridBackground(
                backgroundColor = colors.canvas,
                dotColor = colors.dotGrid,
            ),
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("leitner_box_strip"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = levels,
                key = { it },
            ) { level ->
                val isSelected = level == selectedBox
                val count = boxCounts[level] ?: 0
                LeitnerBoxItem(
                    boxLevel = level,
                    cardCount = count,
                    isSelected = isSelected,
                    onClick = {
                        if (!isSelected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectBox(level)
                    },
                )
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = colors.sectionDivider,
        )
    }
}

@Composable
private fun LeitnerBoxItem(
    boxLevel: Int,
    cardCount: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.0f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "box_item_scale_$boxLevel",
    )

    val titleColor by animateColorAsState(
        targetValue = if (isSelected) colors.primaryInk else colors.boxInactiveTitle,
        animationSpec = tween(durationMillis = 180),
        label = "box_title_color_$boxLevel",
    )

    val subtitleColor by animateColorAsState(
        targetValue = if (isSelected) colors.boxActiveSubtitle else colors.boxInactiveSubtitle,
        animationSpec = tween(durationMillis = 180),
        label = "box_subtitle_color_$boxLevel",
    )

    val cardCountText = if (cardCount == 1) {
        stringResource(R.string.box_card_count_singular)
    } else {
        stringResource(R.string.box_card_count_plural, cardCount)
    }

    Box(
        modifier = modifier
            .width(92.dp)
            .height(94.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { selected = isSelected }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .testTag("leitner_box_$boxLevel"),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Image(
            painter = painterResource(
                id = if (isSelected) {
                    R.drawable.ic_leitner_box_active
                } else {
                    R.drawable.ic_leitner_box_inactive
                },
            ),
            contentDescription = stringResource(R.string.box_title_format, boxLevel),
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter,
            modifier = Modifier.fillMaxSize(),
        )

        // Dynamic label centered cleanly inside the lower front pocket
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .padding(bottom = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.box_title_format, boxLevel),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = titleColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = cardCountText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                ),
                color = subtitleColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
