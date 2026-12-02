package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ReviewViewModel
import com.example.model.StatsViewModel
import com.example.model.VocabulariesViewModel
import com.example.ui.screens.ReviewScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.VocabulariesScreen
import com.example.ui.theme.LeitnerTheme

private enum class AppDestination {
    REVIEW,
    VOCABULARIES,
    STATS,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as LeitnerApplication).container
        val repository = container.flashcardRepository
        val wordSpeaker = container.wordSpeaker

        setContent {
            LeitnerTheme {
                val reviewViewModel: ReviewViewModel = viewModel(
                    factory = ReviewViewModel.factory(repository),
                )
                val vocabulariesViewModel: VocabulariesViewModel = viewModel(
                    factory = VocabulariesViewModel.factory(repository),
                )
                val statsViewModel: StatsViewModel = viewModel(
                    factory = StatsViewModel.factory(repository),
                )
                val isSpeaking by wordSpeaker.isSpeaking.collectAsStateWithLifecycle()
                var currentDestination by rememberSaveable { mutableStateOf(AppDestination.REVIEW) }

                DisposableEffect(wordSpeaker) {
                    onDispose {
                        wordSpeaker.stop()
                    }
                }

                AnimatedContent(
                    targetState = currentDestination,
                    transitionSpec = {
                        if (targetState != AppDestination.REVIEW) {
                            (slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(220)))
                                .togetherWith(fadeOut(tween(180)))
                        } else {
                            fadeIn(tween(220))
                                .togetherWith(slideOutHorizontally(tween(220)) { it / 5 } + fadeOut(tween(180)))
                        }
                    },
                    label = "root_destination_transition",
                ) { destination ->
                    when (destination) {
                        AppDestination.REVIEW -> ReviewScreen(
                            viewModel = reviewViewModel,
                            isSpeaking = isSpeaking,
                            onSpeakWord = wordSpeaker::speak,
                            onStopSpeaking = wordSpeaker::stop,
                            onOpenVocabularies = { currentDestination = AppDestination.VOCABULARIES },
                            onOpenStats = { currentDestination = AppDestination.STATS },
                        )

                        AppDestination.VOCABULARIES -> VocabulariesScreen(
                            viewModel = vocabulariesViewModel,
                            onNavigateBack = { currentDestination = AppDestination.REVIEW },
                            onStartReview = { currentDestination = AppDestination.REVIEW },
                        )

                        AppDestination.STATS -> StatsScreen(
                            viewModel = statsViewModel,
                            onNavigateBack = { currentDestination = AppDestination.REVIEW },
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            (application as LeitnerApplication).container.wordSpeaker.shutdown()
        }
        super.onDestroy()
    }
}
