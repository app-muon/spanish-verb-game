package com.example.spanishconjugation.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.savedstate.SavedStateRegistryOwner
import com.example.spanishconjugation.SpanishConjugationApp
import com.example.spanishconjugation.util.TtsManager
import com.example.spanishconjugation.viewmodel.AppViewModelFactory
import com.example.spanishconjugation.viewmodel.GameViewModel
import com.example.spanishconjugation.viewmodel.GameUiState

@Composable
fun GameScreen(
    levelNum: Int,
    onBackToHome: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as SpanishConjugationApp
    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val savedStateOwner = viewModelStoreOwner as SavedStateRegistryOwner
    val viewModel: GameViewModel = viewModel(
        viewModelStoreOwner = viewModelStoreOwner,
        factory = AppViewModelFactory(app, savedStateOwner)
    )
    val state by viewModel.uiState.collectAsState()

    val ttsManager = remember { TtsManager(context) }
    DisposableEffect(Unit) {
        onDispose { ttsManager.shutdown() }
    }

    LaunchedEffect(levelNum) {
        viewModel.startLevel(levelNum)
    }

    Scaffold { padding ->
        when (val currentState = state) {
            is GameUiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Loading...")
                }
            }

            is GameUiState.LevelIntro -> {
                LevelIntroContent(
                    state = currentState,
                    onStart = { viewModel.beginQuestions() },
                    modifier = Modifier.padding(padding)
                )
            }

            is GameUiState.Questioning -> {
                QuestionContent(
                    state = currentState,
                    onInputChange = { viewModel.updateInput(it) },
                    onSubmit = { viewModel.submitAnswer(it) },
                    onExit = {
                        viewModel.clearGameState()
                        onBackToHome()
                    },
                    modifier = Modifier.padding(padding)
                )
            }

            is GameUiState.ShowingResult -> {
                ResultContent(
                    state = currentState,
                    ttsManager = ttsManager,
                    onNext = { viewModel.advanceFromResult() },
                    onExit = {
                        viewModel.clearGameState()
                        onBackToHome()
                    },
                    modifier = Modifier.padding(padding)
                )
            }

            is GameUiState.LevelEnd -> {
                LevelEndContent(
                    state = currentState,
                    onTryAgain = {
                        viewModel.clearGameState()
                        viewModel.startLevel(levelNum)
                    },
                    onBackToHome = {
                        viewModel.clearGameState()
                        onBackToHome()
                    },
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@Composable
private fun LevelIntroContent(
    state: GameUiState.LevelIntro,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Level ${state.levelNum}",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = state.name,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = state.tense,
            style = MaterialTheme.typography.titleMedium,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = state.grammarNote,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(0.6f)
        ) {
            Text("Start", style = MaterialTheme.typography.titleMedium)
        }
    }
}
