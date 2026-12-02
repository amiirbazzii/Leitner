package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.BoxDistributionEntry
import com.example.model.DailyActivityPoint
import com.example.model.Flashcard
import com.example.model.StatsUiState
import com.example.model.StatsViewModel
import com.example.ui.components.LeitnerBoxBadge
import com.example.ui.theme.LeitnerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingImportCards by remember { mutableStateOf<List<Flashcard>?>(null) }

    val exportSuccessTemplate = stringResource(R.string.backup_export_success)
    val exportEmptyMsg = stringResource(R.string.backup_export_empty)
    val exportErrorMsg = stringResource(R.string.backup_export_error)
    val importErrorMsg = stringResource(R.string.backup_import_error)
    val importMergeTemplate = stringResource(R.string.backup_import_success_merge)
    val importReplaceTemplate = stringResource(R.string.backup_import_success_replace)

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = viewModel.exportDeckAsJson()
            if (json == null) {
                showMessage(exportEmptyMsg)
                return@launch
            }
            val writeOk = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Output stream unavailable")
                }.isSuccess
            }
            if (writeOk) {
                showMessage(String.format(exportSuccessTemplate, uiState.totalCards))
            } else {
                showMessage(exportErrorMsg)
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawJson = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                }.getOrNull()
            }
            if (rawJson == null) {
                showMessage(importErrorMsg)
                return@launch
            }
            viewModel.parseBackupJson(rawJson)
                .onSuccess { cards ->
                    pendingImportCards = cards
                }
                .onFailure {
                    showMessage(importErrorMsg)
                }
        }
    }

    BackHandler(onBack = onNavigateBack)

    StatsScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onExportClick = {
            if (uiState.totalCards == 0) {
                showMessage(exportEmptyMsg)
            } else {
                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                createDocumentLauncher.launch("leitner_backup_$stamp.json")
            }
        },
        onImportClick = {
            openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        },
    )

    val cardsToImport = pendingImportCards
    if (cardsToImport != null) {
        ImportModeDialog(
            cardCount = cardsToImport.size,
            onDismiss = { pendingImportCards = null },
            onMerge = {
                pendingImportCards = null
                scope.launch {
                    val count = viewModel.importCards(cardsToImport, replaceExisting = false)
                    showMessage(String.format(importMergeTemplate, count))
                }
            },
            onReplace = {
                pendingImportCards = null
                scope.launch {
                    val count = viewModel.importCards(cardsToImport, replaceExisting = true)
                    showMessage(String.format(importReplaceTemplate, count))
                }
            },
        )
    }
}

@Composable
fun StatsScreenContent(
    uiState: StatsUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors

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
                .background(colors.canvas)
                .padding(innerPadding),
        ) {
            StatsTopBar(onNavigateBack = onNavigateBack)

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
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 2x2 Summary KPI grid (monochrome values)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatsKpiTile(
                            value = uiState.totalCards.toString(),
                            label = stringResource(R.string.stats_kpi_total),
                            valueColor = colors.primaryInk,
                            modifier = Modifier.weight(1f),
                        )
                        StatsKpiTile(
                            value = stringResource(R.string.stats_mastery_percent_format, uiState.masteryPercent),
                            label = stringResource(R.string.stats_kpi_mastery),
                            valueColor = colors.primaryInk,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatsKpiTile(
                            value = uiState.dueNowCount.toString(),
                            label = stringResource(R.string.stats_kpi_due),
                            valueColor = colors.primaryInk,
                            modifier = Modifier.weight(1f),
                        )
                        StatsKpiTile(
                            value = uiState.totalLifetimeSwipes.toString(),
                            label = stringResource(R.string.stats_kpi_reviews),
                            valueColor = colors.primaryInk,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Leitner Box 1-5 Distribution Chart
                    BoxDistributionCard(distribution = uiState.boxDistribution)

                    // 7-Day Review Activity Chart
                    ReviewActivityCard(
                        dailyActivity = uiState.dailyActivity,
                        hasRecentActivity = uiState.hasRecentActivity,
                    )

                    // JSON Backup & Restore Section
                    BackupRestoreCard(
                        onExportClick = onExportClick,
                        onImportClick = onImportClick,
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun StatsTopBar(
    onNavigateBack: () -> Unit,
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
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onNavigateBack)
                    .padding(horizontal = 4.dp, vertical = 10.dp)
                    .testTag("stats_back_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_navigate_back),
                    tint = colors.primaryInk,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.stats_screen_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.primaryInk,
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
private fun StatsKpiTile(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold,
            ),
            color = valueColor,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedInk,
        )
    }
}

@Composable
private fun BoxDistributionCard(
    distribution: List<BoxDistributionEntry>,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, shape)
            .padding(20.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_box_distribution_title),
            style = MaterialTheme.typography.titleMedium,
            color = colors.primaryInk,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.stats_box_distribution_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedInk,
        )

        Spacer(modifier = Modifier.height(18.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            distribution.forEach { entry ->
                val animatedFraction by animateFloatAsState(
                    targetValue = entry.fraction.coerceIn(0f, 1f),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "box_bar_${entry.boxLevel}",
                )

                val barColor = when (entry.boxLevel) {
                    5 -> colors.known
                    4 -> colors.known.copy(alpha = 0.78f)
                    3 -> colors.primaryInk
                    2 -> colors.silverInk
                    else -> colors.mutedInk
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LeitnerBoxBadge(boxLevel = entry.boxLevel)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(colors.cardStacked),
                    ) {
                        if (animatedFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedFraction.coerceAtLeast(0.04f))
                                    .clip(CircleShape)
                                    .background(barColor),
                            )
                        }
                    }

                    Text(
                        text = entry.count.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.primaryInk,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewActivityCard(
    dailyActivity: List<DailyActivityPoint>,
    hasRecentActivity: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, shape)
            .padding(20.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_activity_title),
            style = MaterialTheme.typography.titleMedium,
            color = colors.primaryInk,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.stats_activity_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedInk,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Compact legend
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(color = colors.known, label = stringResource(R.string.stats_legend_known))
            LegendDot(color = colors.keepReviewing, label = stringResource(R.string.stats_legend_review))
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (!hasRecentActivity) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.cardStacked)
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.stats_activity_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedInk,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val maxDailyTotal = (dailyActivity.maxOfOrNull { it.totalCount } ?: 1).coerceAtLeast(1)
            val knownColor = colors.known
            val reviewColor = colors.keepReviewing
            val trackColor = colors.cardStacked

            Column(modifier = Modifier.fillMaxWidth()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp),
                ) {
                    val barCount = dailyActivity.size.coerceAtLeast(1)
                    val slotWidth = size.width / barCount
                    val barWidth = (slotWidth * 0.44f).coerceAtMost(28.dp.toPx())
                    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                    dailyActivity.forEachIndexed { index, point ->
                        val left = (index * slotWidth) + (slotWidth - barWidth) / 2f

                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = corner,
                        )

                        if (point.totalCount > 0) {
                            val totalHeight = (point.totalCount.toFloat() / maxDailyTotal.toFloat()) * size.height
                            val knownHeight = (point.knownCount.toFloat() / point.totalCount.toFloat()) * totalHeight
                            val reviewHeight = totalHeight - knownHeight

                            if (reviewHeight > 0f) {
                                val topReviewY = size.height - totalHeight
                                drawRoundRect(
                                    color = reviewColor,
                                    topLeft = Offset(left, topReviewY),
                                    size = Size(barWidth, reviewHeight),
                                    cornerRadius = corner,
                                )
                            }
                            if (knownHeight > 0f) {
                                val topKnownY = size.height - knownHeight
                                drawRoundRect(
                                    color = knownColor,
                                    topLeft = Offset(left, topKnownY),
                                    size = Size(barWidth, knownHeight),
                                    cornerRadius = corner,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    dailyActivity.forEach { point ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = if (point.totalCount > 0) point.totalCount.toString() else "·",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (point.totalCount > 0) colors.primaryInk else colors.mutedInk,
                            )
                            Text(
                                text = point.dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedInk,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LeitnerTheme.colors.mutedInk,
        )
    }
}

@Composable
private fun BackupRestoreCard(
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LeitnerTheme.colors
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardElevated)
            .border(1.dp, colors.hairlineBorder, shape)
            .padding(20.dp),
    ) {
        Text(
            text = stringResource(R.string.backup_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = colors.primaryInk,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.backup_section_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedInk,
        )

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onExportClick,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryInk,
                    contentColor = colors.onWhiteActionInk,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("export_backup_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_export_backup),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = onImportClick,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.cardStacked,
                    contentColor = colors.primaryInk,
                ),
                border = BorderStroke(1.dp, colors.hairlineBorder),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("import_backup_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = colors.primaryInk,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_import_backup),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ImportModeDialog(
    cardCount: Int,
    onDismiss: () -> Unit,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
) {
    val colors = LeitnerTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        titleContentColor = colors.primaryInk,
        textContentColor = colors.mutedInk,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.import_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.import_dialog_body, cardCount),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onMerge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryInk,
                    contentColor = colors.onWhiteActionInk,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("import_merge_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_import_merge),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.mutedInk,
                    )
                }
                TextButton(
                    onClick = onReplace,
                    modifier = Modifier.testTag("import_replace_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_import_replace),
                        color = colors.keepReviewing,
                    )
                }
            }
        },
    )
}
