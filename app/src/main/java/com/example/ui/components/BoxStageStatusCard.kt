package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LeitnerTheme

private val StatusCardShape = RoundedCornerShape(28.dp)

/**
 * Refined monochrome in-card states shown inside the main flashcard canvas when the
 * selected box is either caught up (0 due, total > 0) or empty (total == 0).
 */
@Composable
fun BoxStageStatusCard(
    selectedBox: Int,
    selectedBoxTotalCount: Int,
    box1TotalCount: Int,
    onReviewAllInBox: () -> Unit,
    onAddWordClick: () -> Unit,
    onGoToBox1: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val isCaughtUp = selectedBoxTotalCount > 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(StatusCardShape)
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, StatusCardShape)
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Matching top metadata bar inside the status card
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.box_header_uppercase_format, selectedBox),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp,
                ),
                color = colors.mutedInk,
            )
            Text(
                text = stringResource(R.string.card_counter_format, 0, selectedBoxTotalCount),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = colors.mutedInk,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colors.cardStacked)
                    .border(1.dp, colors.hairlineBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isCaughtUp) Icons.Rounded.Check else Icons.Rounded.Layers,
                    contentDescription = if (isCaughtUp) stringResource(R.string.cd_session_complete) else null,
                    tint = colors.primaryInk,
                    modifier = Modifier.size(30.dp),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = if (isCaughtUp) {
                    stringResource(R.string.box_caught_up_title, selectedBox)
                } else {
                    stringResource(R.string.box_empty_title, selectedBox)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = colors.primaryInk,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = when {
                    isCaughtUp -> stringResource(R.string.box_caught_up_subtitle)
                    selectedBox == 1 -> stringResource(R.string.box_1_empty_subtitle)
                    else -> stringResource(R.string.box_higher_empty_subtitle, selectedBox - 1)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (isCaughtUp) {
                val buttonLabel = if (selectedBoxTotalCount == 1) {
                    stringResource(R.string.action_review_all_box_card_singular)
                } else {
                    stringResource(R.string.action_review_all_box_cards, selectedBoxTotalCount)
                }
                Button(
                    onClick = onReviewAllInBox,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryInk,
                        contentColor = colors.onWhiteActionInk,
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("review_all_box_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else if (selectedBox == 1) {
                Button(
                    onClick = onAddWordClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryInk,
                        contentColor = colors.onWhiteActionInk,
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("empty_box_add_word_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_add_word),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else if (box1TotalCount > 0) {
                OutlinedButton(
                    onClick = onGoToBox1,
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.cardStacked,
                        contentColor = colors.primaryInk,
                    ),
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("go_to_box_1_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_go_to_box_1),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
