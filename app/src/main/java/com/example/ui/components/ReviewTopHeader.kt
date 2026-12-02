package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LeitnerTheme

/**
 * Monochrome top header bar (#141414) matching the finalized mockup:
 * Left: <- Vocabularies
 * Right: 40dp circular (+) add button and 40dp circular bar-chart stats button.
 */
@Composable
fun ReviewTopHeader(
    onOpenVocabularies: () -> Unit,
    onAddWordClick: () -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val openVocabCd = stringResource(R.string.cd_open_vocabularies)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.topBar)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: <- Vocabularies navigation trigger
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(
                        role = Role.Button,
                        onClick = onOpenVocabularies,
                    )
                    .padding(horizontal = 4.dp, vertical = 10.dp)
                    .semantics { contentDescription = openVocabCd }
                    .testTag("open_vocabularies_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = colors.primaryInk,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.top_bar_vocabularies),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.primaryInk,
                )
            }

            // Right: Two 40dp circular monochrome buttons (+ and Stats)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = onAddWordClick,
                        shape = CircleShape,
                        color = colors.headerButtonFill,
                        contentColor = colors.primaryInk,
                        border = BorderStroke(1.dp, colors.headerButtonBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("add_word_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AddCircle,
                                contentDescription = stringResource(R.string.add_word_content_description),
                                tint = colors.primaryInk,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = onOpenStats,
                        shape = CircleShape,
                        color = colors.headerButtonFill,
                        contentColor = colors.primaryInk,
                        border = BorderStroke(1.dp, colors.headerButtonBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("open_stats_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.semantics {
                                contentDescription = "Open statistics and backup"
                            },
                        ) {
                            ThreeBarStatsGlyph(
                                color = colors.primaryInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = colors.sectionDivider,
        )
    }
}

/**
 * Crisp 3-bar rounded vertical chart glyph matching the mockup's stats button.
 */
@Composable
private fun ThreeBarStatsGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barWidth = size.width * 0.21f
        val gap = (size.width - (barWidth * 3f)) / 2f
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        val heights = listOf(0.56f, 0.90f, 0.44f)
        heights.forEachIndexed { index, ratio ->
            val left = index * (barWidth + gap)
            val barHeight = size.height * ratio
            val top = size.height - barHeight
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )
        }
    }
}
