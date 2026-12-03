package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Flashcard
import com.example.ui.theme.DisabledButtonFill
import com.example.ui.theme.DisabledButtonInk
import com.example.ui.theme.LeitnerTheme
import com.example.ui.theme.SheetCloseButtonFill

/**
 * Computes whether the Add/Edit Word form can be submitted:
 * - Both word and explanation must be non-blank after trimming.
 * - In Edit mode, at least one field or the Reset-to-Box-1 toggle must have changed.
 */
internal fun canSubmitCardForm(
    word: String,
    explanation: String,
    initialCard: Flashcard?,
    resetToBox1: Boolean,
): Boolean {
    val trimmedWord = word.trim()
    val trimmedExplanation = explanation.trim()
    val hasValidInput = trimmedWord.isNotEmpty() && trimmedExplanation.isNotEmpty()
    if (!hasValidInput) return false

    if (initialCard == null) return true

    val hasChanges = trimmedWord != initialCard.word.trim() ||
        trimmedExplanation != initialCard.explanation.trim() ||
        resetToBox1
    return hasChanges
}

/**
 * Monochrome Charcoal Material 3 bottom sheet supporting both creating a new flashcard
 * and editing an existing one, with BiDi-ready inputs and soft keyboard inset handling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCardSheet(
    editingCard: Flashcard?,
    onDismiss: () -> Unit,
    onSave: (word: String, explanation: String, resetToBox1: Boolean) -> Unit,
) {
    val colors = LeitnerTheme.colors
    val isEditMode = editingCard != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val wordFocusRequester = remember { FocusRequester() }

    var word by rememberSaveable(editingCard?.id) { mutableStateOf(editingCard?.word.orEmpty()) }
    var explanation by rememberSaveable(editingCard?.id) { mutableStateOf(editingCard?.explanation.orEmpty()) }
    var resetToBox1 by rememberSaveable(editingCard?.id) { mutableStateOf(false) }

    val canSave = canSubmitCardForm(
        word = word,
        explanation = explanation,
        initialCard = editingCard,
        resetToBox1 = resetToBox1,
    )

    // Auto-focus front word input when creating a new card
    LaunchedEffect(editingCard?.id) {
        if (!isEditMode) {
            wordFocusRequester.requestFocus()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardElevated,
        contentColor = colors.primaryInk,
        scrimColor = colors.canvas.copy(alpha = 0.78f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.primaryInk.copy(alpha = 0.22f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(top = 4.dp, bottom = 24.dp),
        ) {
            // Sheet Header: Close (X) on the left of title, optional Box badge on far right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.minimumInteractiveComponentSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = SheetCloseButtonFill,
                            contentColor = colors.primaryInk,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("close_sheet_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_close_sheet),
                                    tint = colors.primaryInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(
                            if (isEditMode) R.string.sheet_edit_word_title else R.string.sheet_add_word_title,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryInk,
                    )
                }

                if (editingCard != null) {
                    LeitnerBoxBadge(boxLevel = editingCard.boxLevel)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.primaryInk,
                unfocusedTextColor = colors.primaryInk,
                focusedContainerColor = colors.cardStacked,
                unfocusedContainerColor = colors.cardStacked,
                errorContainerColor = colors.cardStacked,
                focusedBorderColor = colors.primaryInk,
                unfocusedBorderColor = colors.hairlineBorder,
                errorBorderColor = colors.keepReviewing,
                focusedLabelColor = colors.primaryInk,
                unfocusedLabelColor = colors.mutedInk,
                errorLabelColor = colors.keepReviewing,
                focusedPlaceholderColor = colors.mutedInk.copy(alpha = 0.65f),
                unfocusedPlaceholderColor = colors.mutedInk.copy(alpha = 0.65f),
                cursorColor = colors.primaryInk,
            )

            // Front / Word Input
            OutlinedTextField(
                value = word,
                onValueChange = { word = it },
                label = { Text(stringResource(R.string.field_word_label)) },
                placeholder = { Text(stringResource(R.string.field_word_placeholder)) },
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = colors.primaryInk,
                    textDirection = TextDirection.Content,
                ),
                maxLines = 2,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(wordFocusRequester)
                    .testTag("word_input_field"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Back / Explanation Input (BiDi Persian & English)
            OutlinedTextField(
                value = explanation,
                onValueChange = { explanation = it },
                label = { Text(stringResource(R.string.field_explanation_label)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.field_explanation_placeholder),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = TextDirection.Content,
                        ),
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = colors.primaryInk,
                    textDirection = TextDirection.Content,
                ),
                supportingText = {
                    Text(
                        text = stringResource(R.string.field_explanation_helper),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedInk,
                    )
                },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explanation_input_field"),
            )

            // Edit Mode Extra: Optional Reset to Box 1 toggle
            if (isEditMode) {
                Spacer(modifier = Modifier.height(14.dp))
                ResetBoxToggleRow(
                    checked = resetToBox1,
                    onToggle = { resetToBox1 = !resetToBox1 },
                    modifier = Modifier.testTag("reset_to_box_1_toggle"),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Full-width, text-only monochrome CTA with smart disabled state
            Button(
                onClick = {
                    if (!canSave) return@Button
                    onSave(word.trim(), explanation.trim(), resetToBox1)
                },
                enabled = canSave,
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFFFFF),
                    contentColor = Color(0xFF111111),
                    disabledContainerColor = DisabledButtonFill,
                    disabledContentColor = DisabledButtonInk,
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_card_button"),
            ) {
                Text(
                    text = stringResource(
                        if (isEditMode) R.string.action_save_changes else R.string.action_save_card,
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun ResetBoxToggleRow(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val containerColor = if (checked) colors.subtleOverlay else colors.cardStacked
    val borderColor = if (checked) colors.primaryInk.copy(alpha = 0.65f) else colors.hairlineBorder

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = null,
            tint = if (checked) colors.primaryInk else colors.mutedInk,
            modifier = Modifier.size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.reset_to_box_1_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primaryInk,
            )
            Text(
                text = stringResource(R.string.reset_to_box_1_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedInk,
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) colors.primaryInk else colors.canvas)
                .border(
                    width = 1.dp,
                    color = if (checked) colors.primaryInk else colors.hairlineBorder,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onWhiteActionInk,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
