package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.DueStatus
import com.example.domain.LeitnerScheduler
import com.example.model.Flashcard
import com.example.model.VocabulariesUiState
import com.example.model.VocabulariesViewModel
import com.example.model.VocabularyFilter
import com.example.ui.components.AddEditCardSheet
import com.example.ui.components.LeitnerBoxBadge
import com.example.ui.theme.LeitnerTheme
import kotlinx.coroutines.launch

@Composable
fun VocabulariesScreen(
    viewModel: VocabulariesViewModel,
    onNavigateBack: () -> Unit,
    onStartReview: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(onBack = onNavigateBack)

    VocabulariesScreenContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onStartReview = onStartReview,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onFilterSelected = viewModel::onFilterSelected,
        onClearFilters = viewModel::onClearFilters,
        onAddCard = viewModel::onAddCard,
        onUpdateCard = viewModel::onUpdateCard,
        onDeleteCard = viewModel::onDeleteCard,
        onRestoreCard = viewModel::onRestoreCard,
    )
}

@Composable
fun VocabulariesScreenContent(
    uiState: VocabulariesUiState,
    onNavigateBack: () -> Unit,
    onStartReview: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelected: (VocabularyFilter) -> Unit,
    onClearFilters: () -> Unit,
    onAddCard: (word: String, explanation: String) -> Unit,
    onUpdateCard: (id: Long, word: String, explanation: String, resetToBox1: Boolean) -> Unit,
    onDeleteCard: (Flashcard) -> Unit,
    onRestoreCard: (Flashcard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showSheet by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<Flashcard?>(null) }

    val undoLabel = stringResource(R.string.action_undo)
    val deletedTemplate = stringResource(R.string.snackbar_card_deleted)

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
                    actionColor = colors.primaryInk,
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
                .background(colors.canvas)
                .padding(innerPadding),
        ) {
            VocabulariesTopAppBar(
                totalCount = uiState.totalCount,
                onNavigateBack = onNavigateBack,
                onStartReview = onStartReview,
                onAddClick = {
                    editingCard = null
                    showSheet = true
                },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 20.dp)
                        .padding(top = 14.dp),
                ) {
                    VocabulariesSearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    VocabulariesFilterChipRow(
                        selectedFilter = uiState.selectedFilter,
                        onFilterSelected = onFilterSelected,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    when {
                        uiState.totalCount == 0 -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                VocabulariesEmptyState(
                                    onAddFirstWord = {
                                        editingCard = null
                                        showSheet = true
                                    },
                                )
                            }
                        }

                        uiState.cards.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                VocabulariesNoMatchesState(
                                    onClearFilters = onClearFilters,
                                )
                            }
                        }

                        else -> {
                            val now = System.currentTimeMillis()
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .testTag("vocabularies_cards_list"),
                                contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(
                                    items = uiState.cards,
                                    key = { card -> card.id },
                                ) { card ->
                                    VocabularyCardRow(
                                        card = card,
                                        dueStatus = LeitnerScheduler.computeDueStatus(card.nextReviewAt, now),
                                        onClick = {
                                            editingCard = card
                                            showSheet = true
                                        },
                                        onDeleteClick = {
                                            onDeleteCard(card)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = String.format(deletedTemplate, card.word),
                                                    actionLabel = undoLabel,
                                                    duration = SnackbarDuration.Short,
                                                )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    onRestoreCard(card)
                                                }
                                            }
                                        },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        AddEditCardSheet(
            editingCard = editingCard,
            onDismiss = {
                showSheet = false
                editingCard = null
            },
            onSave = { word, explanation, resetToBox1 ->
                val target = editingCard
                if (target == null) {
                    onAddCard(word, explanation)
                } else {
                    onUpdateCard(target.id, word, explanation, resetToBox1)
                }
                showSheet = false
                editingCard = null
            },
        )
    }
}

@Composable
private fun VocabulariesTopAppBar(
    totalCount: Int,
    onNavigateBack: () -> Unit,
    onStartReview: () -> Unit,
    onAddClick: () -> Unit,
) {
    val colors = LeitnerTheme.colors

    Column(
        modifier = Modifier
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onNavigateBack)
                        .padding(horizontal = 4.dp, vertical = 10.dp)
                        .testTag("vocabularies_back_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back),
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

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.cardStacked)
                        .border(1.dp, colors.hairlineBorder, CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = totalCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.silverInk,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (totalCount > 0) {
                    Surface(
                        onClick = onStartReview,
                        shape = CircleShape,
                        color = colors.primaryInk,
                        contentColor = colors.onWhiteActionInk,
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("start_review_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.action_start_review),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = onAddClick,
                        shape = CircleShape,
                        color = colors.headerButtonFill,
                        contentColor = colors.primaryInk,
                        border = BorderStroke(1.dp, colors.headerButtonBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("vocabularies_add_word_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.add_word_content_description),
                                modifier = Modifier.size(20.dp),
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

@Composable
private fun VocabulariesSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, shape)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.mutedInk,
            modifier = Modifier.size(20.dp),
        )

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_cards_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.primaryInk,
                    textDirection = TextDirection.Content,
                ),
                cursorBrush = SolidColor(colors.primaryInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vocabularies_search_input"),
            )
        }

        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("vocabularies_clear_search_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_clear_search),
                    tint = colors.mutedInk,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun VocabulariesFilterChipRow(
    selectedFilter: VocabularyFilter,
    onFilterSelected: (VocabularyFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val filters = VocabularyFilter.entries

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(filters) { filter ->
            val selected = filter == selectedFilter
            val label = when (filter) {
                VocabularyFilter.ALL -> stringResource(R.string.filter_all)
                VocabularyFilter.DUE_NOW -> stringResource(R.string.filter_due_now)
                VocabularyFilter.BOX_1 -> stringResource(R.string.box_level_label, 1)
                VocabularyFilter.BOX_2 -> stringResource(R.string.box_level_label, 2)
                VocabularyFilter.BOX_3 -> stringResource(R.string.box_level_label, 3)
                VocabularyFilter.BOX_4 -> stringResource(R.string.box_level_label, 4)
                VocabularyFilter.BOX_5 -> stringResource(R.string.box_level_label, 5)
            }

            Surface(
                onClick = { onFilterSelected(filter) },
                shape = CircleShape,
                color = if (selected) colors.primaryInk else colors.cardElevated,
                contentColor = if (selected) colors.onWhiteActionInk else colors.mutedInk,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) colors.primaryInk else colors.hairlineBorder,
                ),
                modifier = Modifier
                    .height(38.dp)
                    .testTag("filter_chip_${filter.name.lowercase()}"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun VocabularyCardRow(
    card: Flashcard,
    dueStatus: DueStatus,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val deleteInteractionSource = remember { MutableInteractionSource() }
    val isDeletePressed by deleteInteractionSource.collectIsPressedAsState()

    val dueLabel = when (dueStatus) {
        DueStatus.DueNow -> stringResource(R.string.due_status_now)
        is DueStatus.DueInHours -> stringResource(R.string.due_status_in_hours, dueStatus.hours)
        is DueStatus.DueInDays -> stringResource(R.string.due_status_in_days, dueStatus.days)
    }
    val isDueNow = dueStatus is DueStatus.DueNow

    val compactPreview = remember(card.explanation) {
        card.explanation
            .replace("\n\n", " · ")
            .replace("\n", " ")
            .trim()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, shape)
            .clickable(onClick = onClick)
            .padding(start = 18.dp, top = 16.dp, end = 8.dp, bottom = 14.dp)
            .testTag("vocabulary_card_item_${card.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = card.word,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textDirection = TextDirection.Content,
                ),
                color = colors.primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LeitnerBoxBadge(boxLevel = card.boxLevel)

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isDueNow) colors.subtleOverlay else colors.cardStacked,
                        )
                        .border(
                            width = 1.dp,
                            color = if (isDueNow) colors.silverInk.copy(alpha = 0.45f) else colors.hairlineBorder,
                            shape = CircleShape,
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = dueLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isDueNow) colors.primaryInk else colors.mutedInk,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = compactPreview,
                style = MaterialTheme.typography.bodyMedium.copy(
                    textDirection = TextDirection.Content,
                ),
                color = colors.mutedInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f),
            )

            IconButton(
                onClick = onDeleteClick,
                interactionSource = deleteInteractionSource,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_card_button_${card.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_card),
                    tint = if (isDeletePressed) colors.keepReviewing else colors.mutedInk,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun VocabulariesEmptyState(
    onAddFirstWord: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(26.dp))
            .padding(horizontal = 28.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.cardStacked)
                .border(1.dp, colors.hairlineBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                contentDescription = null,
                tint = colors.primaryInk,
                modifier = Modifier.size(28.dp),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.empty_deck_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.primaryInk,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.empty_deck_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedInk,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onAddFirstWord,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primaryInk,
                contentColor = colors.onWhiteActionInk,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("empty_add_first_word_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_add_first_word),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun VocabulariesNoMatchesState(
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(26.dp))
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(colors.cardStacked)
                .border(1.dp, colors.hairlineBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.FilterListOff,
                contentDescription = null,
                tint = colors.mutedInk,
                modifier = Modifier.size(26.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.empty_filter_title),
            style = MaterialTheme.typography.titleLarge,
            color = colors.primaryInk,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.empty_filter_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedInk,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(22.dp))

        OutlinedButton(
            onClick = onClearFilters,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.cardStacked,
                contentColor = colors.primaryInk,
            ),
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier
                .height(48.dp)
                .testTag("clear_filters_button"),
        ) {
            Text(
                text = stringResource(R.string.action_clear_filters),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
