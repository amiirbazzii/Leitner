package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LeitnerExtendedColors(
    val canvas: Color = CharcoalCanvas,
    val stageBlackTint: Color = StageBlackTint,
    val topBar: Color = TopBarSurface,
    val sectionDivider: Color = SectionDividerColor,
    val cardElevated: Color = SecondarySurface,
    val cardStacked: Color = TertiarySurface,
    val hairlineBorder: Color = SubtleBorderColor,
    val headerButtonFill: Color = HeaderButtonFill,
    val headerButtonBorder: Color = HeaderButtonBorder,
    val activeCardSurface: Color = ActiveCardSurface,
    val activeCardBorder: Color = ActiveCardBorder,
    val stackedCardLayer2: Color = StackedCardLayer2,
    val stackedCardLayer3: Color = StackedCardLayer3,
    val stackedCardBorder: Color = StackedCardBorder,
    val speakerPillFill: Color = SpeakerPillFill,
    val speakerPillBorder: Color = SpeakerPillBorder,
    val cardBackDivider: Color = CardBackDivider,
    val primaryInk: Color = PrimaryInk,
    val onWhiteActionInk: Color = OnWhiteActionInk,
    val silverInk: Color = SilverInk,
    val mutedInk: Color = MutedInk,
    val boxActiveSubtitle: Color = BoxActiveSubtitleInk,
    val boxInactiveTitle: Color = BoxInactiveTitleInk,
    val boxInactiveSubtitle: Color = BoxInactiveSubtitleInk,
    val dotGrid: Color = DotGridWhite5,
    val subtleOverlay: Color = SubtleSurfaceOverlay,
    val known: Color = EmeraldKnown,
    val knownTint: Color = EmeraldTintSurface,
    val keepReviewing: Color = CoralReview,
    val keepReviewingTint: Color = CoralTintSurface,
)

val LocalLeitnerColors = staticCompositionLocalOf { LeitnerExtendedColors() }

private val LeitnerMonochromeColorScheme = darkColorScheme(
    primary = PrimaryInk,
    onPrimary = OnWhiteActionInk,
    primaryContainer = TertiarySurface,
    onPrimaryContainer = PrimaryInk,
    secondary = SilverInk,
    onSecondary = OnWhiteActionInk,
    secondaryContainer = SecondarySurface,
    onSecondaryContainer = PrimaryInk,
    tertiary = MutedInk,
    onTertiary = OnWhiteActionInk,
    background = CharcoalCanvas,
    onBackground = PrimaryInk,
    surface = SecondarySurface,
    onSurface = PrimaryInk,
    surfaceVariant = TertiarySurface,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = CharcoalCanvas,
    surfaceContainerLow = TopBarSurface,
    surfaceContainer = SecondarySurface,
    surfaceContainerHigh = TertiarySurface,
    surfaceContainerHighest = TertiarySurface,
    outline = SubtleBorderColor,
    outlineVariant = SectionDividerColor,
    error = CoralReview,
    onError = PrimaryInk,
)

private val LeitnerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

object LeitnerTheme {
    val colors: LeitnerExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalLeitnerColors.current
}

@Composable
fun LeitnerTheme(
    content: @Composable () -> Unit,
) {
    val extendedColors = LeitnerExtendedColors()
    CompositionLocalProvider(LocalLeitnerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = LeitnerMonochromeColorScheme,
            typography = LeitnerTypography,
            shapes = LeitnerShapes,
            content = content,
        )
    }
}
