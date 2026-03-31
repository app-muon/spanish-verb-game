package com.example.spanishconjugation.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.savedstate.SavedStateRegistryOwner
import com.example.spanishconjugation.SpanishConjugationApp
import com.example.spanishconjugation.config.GameConfig
import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.ui.theme.CorrectGreen
import com.example.spanishconjugation.ui.theme.LevelCardBlue
import com.example.spanishconjugation.ui.theme.LevelCardBlueLight
import com.example.spanishconjugation.ui.theme.LockedGrey
import com.example.spanishconjugation.data.DailyQuestUiState
import com.example.spanishconjugation.viewmodel.AppViewModelFactory
import com.example.spanishconjugation.viewmodel.HomeViewModel
import com.example.spanishconjugation.viewmodel.LevelCardState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onLevelSelected: (Int) -> Unit,
    onSettingsClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as SpanishConjugationApp
    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val savedStateOwner = viewModelStoreOwner as SavedStateRegistryOwner
    val viewModel: HomeViewModel = viewModel(
        viewModelStoreOwner = viewModelStoreOwner,
        factory = AppViewModelFactory(app, savedStateOwner)
    )
    val state by viewModel.uiState.collectAsState()
    val questState by viewModel.questState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Spanish Conjugation") },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val qs = questState
            if (qs is DailyQuestUiState.Active) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    DailyQuestCard(state = qs)
                }
            }
            items(state.levels, key = { it.level }) { level ->
                LevelCard(
                    level = level,
                    onClick = { onLevelSelected(level.level) }
                )
            }
        }
    }
}

@Composable
private fun LevelCard(
    level: LevelCardState,
    onClick: () -> Unit
) {
    val isClickable = level.unlocked

    val cardAlpha = if (level.unlocked) 1f else 0.5f

    val borderColor = when {
        level.completed -> CorrectGreen
        level.unlocked -> LevelCardBlue.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    val statusDescription = when {
        level.completed -> "Completed, best score ${level.bestScore} out of ${GameConfig.QUESTIONS_PER_ATTEMPT}"
        level.unlocked -> "Unlocked"
        else -> "Locked"
    }

    Card(
        onClick = onClick,
        enabled = isClickable,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .semantics {
                contentDescription = if (level.level == QuestionRepository.RANDOM_LEVEL) {
                    "${level.name}, $statusDescription"
                } else {
                    "Level ${level.level}: ${level.name}, $statusDescription"
                }
            },
        colors = CardDefaults.cardColors(
            containerColor = if (level.unlocked) {
                LevelCardBlueLight
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        border = if (level.unlocked || borderColor != Color.Transparent)
            androidx.compose.foundation.BorderStroke(2.dp, borderColor)
        else null
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (level.level == QuestionRepository.RANDOM_LEVEL) "Random" else "${level.level}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                when {
                    level.completed -> Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "Completed",
                        tint = CorrectGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    !level.unlocked -> Icon(
                        Icons.Filled.Lock,
                        contentDescription = "Locked",
                        tint = LockedGrey,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = level.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = level.tense,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (level.completed) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Best: ${level.bestScore}/${GameConfig.QUESTIONS_PER_ATTEMPT}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CorrectGreen
                )
            }
        }
    }
}
