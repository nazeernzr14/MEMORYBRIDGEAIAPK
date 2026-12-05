package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GameCompletionStatus
import com.example.data.model.GameDifficulty
import com.example.data.model.GameId
import com.example.data.model.GameResultPayload
import com.example.games.JigsawPicture
import com.example.games.JigsawPuzzleEngine
import com.example.games.MemoryCardEngine
import com.example.games.NumberSequenceEngine
import com.example.games.PictureRecognitionEngine
import com.example.games.WordPuzzleEngine
import kotlinx.coroutines.delay
import java.util.UUID

// ============================================================================
// GAME 1: MEMORY CARD MATCHING SCREEN
// ============================================================================

@Composable
fun MemoryCardGameScreen(
    initialDifficulty: GameDifficulty,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(MemoryCardEngine.createGame(difficulty)) }
    var resultSaved by remember { mutableStateOf(false) }

    LaunchedEffect(phase) {
        while (phase == GamePlayPhase.PLAYING) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    LaunchedEffect(gameState.awaitingMismatchFlipBack, phase) {
        if (phase == GamePlayPhase.PLAYING && gameState.awaitingMismatchFlipBack) {
            delay(1100L)
            gameState = MemoryCardEngine.clearMismatch(gameState)
        }
    }

    LaunchedEffect(gameState.isCompleted, phase) {
        if (phase == GamePlayPhase.PLAYING && gameState.isCompleted && !resultSaved) {
            resultSaved = true
            phase = GamePlayPhase.COMPLETED
            onResultRecorded(
                GameResultPayload(
                    sessionId = sessionId,
                    gameId = GameId.MEMORY_CARD_MATCHING,
                    difficulty = difficulty,
                    score = gameState.calculateScore(),
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts,
                    durationSeconds = elapsedSeconds.coerceAtLeast(1),
                    completionStatus = GameCompletionStatus.COMPLETED
                )
            )
        }
    }

    fun startFresh(newDiff: GameDifficulty = difficulty) {
        difficulty = newDiff
        sessionId = UUID.randomUUID().toString()
        elapsedSeconds = 0
        resultSaved = false
        gameState = MemoryCardEngine.createGame(newDiff)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> GameIntroCard(
                gameId = GameId.MEMORY_CARD_MATCHING,
                selectedDifficulty = difficulty,
                onSelectDifficulty = { difficulty = it },
                onStartGame = { startFresh(difficulty) },
                onBack = onReturnToDashboard
            )

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.MEMORY_CARD_MATCHING.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.MEMORY_CARD_MATCHING.gameName,
                score = gameState.calculateScore(),
                maxScore = gameState.maxScore,
                attempts = gameState.attempts,
                durationSeconds = elapsedSeconds,
                encouragement = "You matched all ${gameState.totalPairs} picture pairs cleanly and calmly!",
                onPlayAgain = { startFresh(difficulty) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                GameHeaderBar(
                    title = GameId.MEMORY_CARD_MATCHING.shortTitle,
                    progressLabel = "Pairs ${gameState.matchedPairs}/${gameState.totalPairs} • Tries ${gameState.attempts}",
                    isPaused = false,
                    onBack = onReturnToDashboard,
                    onTogglePause = { phase = GamePlayPhase.PAUSED },
                    onRestart = { startFresh(difficulty) }
                )

                FriendlyFeedbackBanner(
                    message = gameState.feedbackText,
                    isPositive = gameState.matchedPairs > 0 && !gameState.awaitingMismatchFlipBack
                )

                val cols = gameState.gridColumns
                val rows = gameState.tiles.chunked(cols)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTiles.forEach { tile ->
                                val showFace = tile.isFaceUp || tile.isMatched
                                Card(
                                    onClick = {
                                        gameState = MemoryCardEngine.flipTile(gameState, tile.tileId)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.92f)
                                        .testTag("memory_card_${tile.tileId}"),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            tile.isMatched -> MaterialTheme.colorScheme.primaryContainer
                                            showFace -> MaterialTheme.colorScheme.surface
                                            else -> MaterialTheme.colorScheme.secondaryContainer
                                        }
                                    ),
                                    border = BorderStroke(
                                        width = if (tile.isMatched) 2.dp else 1.dp,
                                        color = if (tile.isMatched) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (showFace) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = familiarObjectIcon(tile.iconKey),
                                                    contentDescription = tile.label,
                                                    tint = familiarObjectTint(tile.iconKey),
                                                    modifier = Modifier.size(34.dp)
                                                )
                                                Text(
                                                    text = tile.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.QuestionMark,
                                                contentDescription = "Face-down memory card",
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(cols - rowTiles.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// GAME 2: PICTURE RECOGNITION SCREEN
// ============================================================================

@Composable
fun PictureRecognitionGameScreen(
    initialDifficulty: GameDifficulty,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(PictureRecognitionEngine.createGame(difficulty)) }
    var resultSaved by remember { mutableStateOf(false) }

    LaunchedEffect(phase) {
        while (phase == GamePlayPhase.PLAYING) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    LaunchedEffect(gameState.isCompleted, phase) {
        if (phase == GamePlayPhase.PLAYING && gameState.isCompleted && !resultSaved) {
            resultSaved = true
            phase = GamePlayPhase.COMPLETED
            onResultRecorded(
                GameResultPayload(
                    sessionId = sessionId,
                    gameId = GameId.PICTURE_RECOGNITION,
                    difficulty = difficulty,
                    score = gameState.score,
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts,
                    durationSeconds = elapsedSeconds.coerceAtLeast(1),
                    completionStatus = GameCompletionStatus.COMPLETED
                )
            )
        }
    }

    fun startFresh(newDiff: GameDifficulty = difficulty) {
        difficulty = newDiff
        sessionId = UUID.randomUUID().toString()
        elapsedSeconds = 0
        resultSaved = false
        gameState = PictureRecognitionEngine.createGame(newDiff)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> GameIntroCard(
                gameId = GameId.PICTURE_RECOGNITION,
                selectedDifficulty = difficulty,
                onSelectDifficulty = { difficulty = it },
                onStartGame = { startFresh(difficulty) },
                onBack = onReturnToDashboard
            )

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.PICTURE_RECOGNITION.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.PICTURE_RECOGNITION.gameName,
                score = gameState.score,
                maxScore = gameState.maxScore,
                attempts = gameState.attempts,
                durationSeconds = elapsedSeconds,
                encouragement = "You recognized all ${gameState.rounds.size} everyday objects!",
                onPlayAgain = { startFresh(difficulty) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                val round = gameState.currentRound ?: return
                GameHeaderBar(
                    title = GameId.PICTURE_RECOGNITION.shortTitle,
                    progressLabel = "Round ${gameState.currentRoundIndex + 1} of ${gameState.rounds.size}",
                    isPaused = false,
                    onBack = onReturnToDashboard,
                    onTogglePause = { phase = GamePlayPhase.PAUSED },
                    onRestart = { startFresh(difficulty) }
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (round.askByHint) "Which object matches this clue?" else "Can you find this object?",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (round.askByHint) round.target.categoryHint else round.target.label,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                FriendlyFeedbackBanner(
                    message = gameState.feedbackText,
                    isPositive = gameState.isCurrentRoundSolved
                )

                val rows = round.options.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { option ->
                                val isPicked = gameState.selectedOptionId == option.id
                                val isRight = gameState.isCurrentRoundSolved && option.id == round.target.id
                                Card(
                                    onClick = {
                                        gameState = PictureRecognitionEngine.selectOption(gameState, option.id)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(116.dp)
                                        .testTag("pic_option_${option.id}"),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            isRight -> MaterialTheme.colorScheme.primaryContainer
                                            isPicked -> MaterialTheme.colorScheme.tertiaryContainer
                                            else -> MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    border = BorderStroke(
                                        width = if (isRight || isPicked) 2.dp else 1.dp,
                                        color = if (isRight) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = familiarObjectIcon(option.iconKey),
                                            contentDescription = option.label,
                                            tint = familiarObjectTint(option.iconKey),
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                if (gameState.isCurrentRoundSolved) {
                    Button(
                        onClick = { gameState = PictureRecognitionEngine.advanceRound(gameState) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("pic_next_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (gameState.currentRoundIndex + 1 == gameState.rounds.size) "Finish Activity" else "Next Object",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// GAME 3: NUMBER SEQUENCE SCREEN
// ============================================================================

@Composable
fun NumberSequenceGameScreen(
    initialDifficulty: GameDifficulty,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(NumberSequenceEngine.createGame(difficulty)) }
    var resultSaved by remember { mutableStateOf(false) }

    LaunchedEffect(phase) {
        while (phase == GamePlayPhase.PLAYING) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    LaunchedEffect(gameState.isCompleted, phase) {
        if (phase == GamePlayPhase.PLAYING && gameState.isCompleted && !resultSaved) {
            resultSaved = true
            phase = GamePlayPhase.COMPLETED
            onResultRecorded(
                GameResultPayload(
                    sessionId = sessionId,
                    gameId = GameId.NUMBER_SEQUENCE,
                    difficulty = difficulty,
                    score = gameState.score,
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts,
                    durationSeconds = elapsedSeconds.coerceAtLeast(1),
                    completionStatus = GameCompletionStatus.COMPLETED
                )
            )
        }
    }

    fun startFresh(newDiff: GameDifficulty = difficulty) {
        difficulty = newDiff
        sessionId = UUID.randomUUID().toString()
        elapsedSeconds = 0
        resultSaved = false
        gameState = NumberSequenceEngine.createGame(newDiff)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> GameIntroCard(
                gameId = GameId.NUMBER_SEQUENCE,
                selectedDifficulty = difficulty,
                onSelectDifficulty = { difficulty = it },
                onStartGame = { startFresh(difficulty) },
                onBack = onReturnToDashboard
            )

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.NUMBER_SEQUENCE.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.NUMBER_SEQUENCE.gameName,
                score = gameState.score,
                maxScore = gameState.maxScore,
                attempts = gameState.attempts,
                durationSeconds = elapsedSeconds,
                encouragement = "You worked through all ${gameState.questions.size} number sequences!",
                onPlayAgain = { startFresh(difficulty) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                val question = gameState.currentQuestion ?: return
                GameHeaderBar(
                    title = GameId.NUMBER_SEQUENCE.shortTitle,
                    progressLabel = "Question ${gameState.currentIndex + 1} of ${gameState.questions.size}",
                    isPaused = false,
                    onBack = onReturnToDashboard,
                    onTogglePause = { phase = GamePlayPhase.PAUSED },
                    onRestart = { startFresh(difficulty) }
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "What number comes next?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            question.sequence.forEach { num ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = num.toString(),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (gameState.isCurrentSolved) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Text(
                                    text = if (gameState.isCurrentSolved) question.answer.toString() else "?",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }

                        if (gameState.showHint) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "Hint: ${question.hintText}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else if (!gameState.isCurrentSolved) {
                            OutlinedButton(
                                onClick = { gameState = NumberSequenceEngine.revealHint(gameState) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("num_seq_hint_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Show Gentle Hint")
                            }
                        }
                    }
                }

                FriendlyFeedbackBanner(
                    message = gameState.feedbackText,
                    isPositive = gameState.isCurrentSolved
                )

                val pairs = question.choices.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    pairs.forEach { rowChoices ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowChoices.forEach { choice ->
                                val isCorrect = gameState.isCurrentSolved && choice == question.answer
                                val isPicked = gameState.selectedChoice == choice
                                Surface(
                                    onClick = {
                                        gameState = NumberSequenceEngine.selectAnswer(gameState, choice)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(68.dp)
                                        .testTag("num_choice_$choice"),
                                    shape = RoundedCornerShape(18.dp),
                                    color = when {
                                        isCorrect -> MaterialTheme.colorScheme.primary
                                        isPicked -> MaterialTheme.colorScheme.tertiaryContainer
                                        else -> MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isCorrect || isPicked) 2.dp else 1.dp,
                                        color = if (isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = choice.toString(),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCorrect) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (gameState.isCurrentSolved) {
                    Button(
                        onClick = { gameState = NumberSequenceEngine.advance(gameState) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("num_next_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (gameState.currentIndex + 1 == gameState.questions.size) "Finish Activity" else "Next Sequence",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// GAME 4: WORD PUZZLE SCREEN
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordPuzzleGameScreen(
    initialDifficulty: GameDifficulty,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(WordPuzzleEngine.createGame(difficulty)) }
    var resultSaved by remember { mutableStateOf(false) }

    LaunchedEffect(phase) {
        while (phase == GamePlayPhase.PLAYING) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    LaunchedEffect(gameState.isCompleted, phase) {
        if (phase == GamePlayPhase.PLAYING && gameState.isCompleted && !resultSaved) {
            resultSaved = true
            phase = GamePlayPhase.COMPLETED
            onResultRecorded(
                GameResultPayload(
                    sessionId = sessionId,
                    gameId = GameId.WORD_PUZZLE,
                    difficulty = difficulty,
                    score = gameState.score,
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts.coerceAtLeast(gameState.entries.size),
                    durationSeconds = elapsedSeconds.coerceAtLeast(1),
                    completionStatus = GameCompletionStatus.COMPLETED
                )
            )
        }
    }

    fun startFresh(newDiff: GameDifficulty = difficulty) {
        difficulty = newDiff
        sessionId = UUID.randomUUID().toString()
        elapsedSeconds = 0
        resultSaved = false
        gameState = WordPuzzleEngine.createGame(newDiff)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> GameIntroCard(
                gameId = GameId.WORD_PUZZLE,
                selectedDifficulty = difficulty,
                onSelectDifficulty = { difficulty = it },
                onStartGame = { startFresh(difficulty) },
                onBack = onReturnToDashboard
            )

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.WORD_PUZZLE.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.WORD_PUZZLE.gameName,
                score = gameState.score,
                maxScore = gameState.maxScore,
                attempts = gameState.attempts.coerceAtLeast(gameState.entries.size),
                durationSeconds = elapsedSeconds,
                encouragement = "You completed all ${gameState.entries.size} word puzzles!",
                onPlayAgain = { startFresh(difficulty) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                val entry = gameState.currentEntry ?: return
                GameHeaderBar(
                    title = GameId.WORD_PUZZLE.shortTitle,
                    progressLabel = "Word ${gameState.currentIndex + 1} of ${gameState.entries.size}",
                    isPaused = false,
                    onBack = onReturnToDashboard,
                    onTogglePause = { phase = GamePlayPhase.PAUSED },
                    onRestart = { startFresh(difficulty) }
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Clue: ${entry.clue}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )

                        // Answer slots
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (i in entry.word.indices) {
                                val placed = gameState.placedTiles.getOrNull(i)
                                Surface(
                                    onClick = {
                                        if (placed != null && !gameState.isCurrentSolved) {
                                            gameState = WordPuzzleEngine.removePlacedLetter(gameState, placed.id)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("word_slot_$i"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        gameState.isCurrentSolved -> MaterialTheme.colorScheme.primaryContainer
                                        placed != null -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    border = BorderStroke(
                                        width = 2.dp,
                                        color = if (placed != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = placed?.letter?.toString() ?: "",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Scrambled letters
                        if (gameState.availableTiles.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                gameState.availableTiles.forEach { tile ->
                                    Surface(
                                        onClick = {
                                            gameState = WordPuzzleEngine.pickLetter(gameState, tile.id)
                                        },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .testTag("word_tile_${tile.id}"),
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        shadowElevation = 2.dp
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = tile.letter.toString(),
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                FriendlyFeedbackBanner(
                    message = gameState.feedbackText,
                    isPositive = gameState.isCurrentSolved
                )

                if (!gameState.isCurrentSolved) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { gameState = WordPuzzleEngine.clearPlacedLetters(gameState) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("word_clear_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Clear")
                        }
                        FilledTonalButton(
                            onClick = { gameState = WordPuzzleEngine.applyHint(gameState) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("word_hint_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Hint")
                        }
                        OutlinedButton(
                            onClick = { gameState = WordPuzzleEngine.showAnswer(gameState) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("word_reveal_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Answer")
                        }
                    }
                } else {
                    Button(
                        onClick = { gameState = WordPuzzleEngine.advance(gameState) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("word_next_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (gameState.currentIndex + 1 == gameState.entries.size) "Finish Activity" else "Next Word",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// GAME 5: JIGSAW PUZZLE SCREEN (REAL PHOTOGRAPH SLICED INTO INTERACTIVE TILES)
// ============================================================================

@Composable
fun JigsawPuzzleGameScreen(
    initialDifficulty: GameDifficulty,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    val context = LocalContext.current
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var selectedPicture by remember { mutableStateOf(JigsawPicture.COTTAGE_GARDEN) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(JigsawPuzzleEngine.createGame(difficulty, selectedPicture)) }
    var resultSaved by remember { mutableStateOf(false) }

    val drawableRes = when (gameState.picture) {
        JigsawPicture.COTTAGE_GARDEN -> R.drawable.img_puzzle_garden_1796452260474
        JigsawPicture.COZY_TEATIME -> R.drawable.img_puzzle_teatime_1796452259422
    }

    val slicedTiles: List<ImageBitmap> = remember(drawableRes, gameState.rows, gameState.cols) {
        val rawBitmap = BitmapFactory.decodeResource(context.resources, drawableRes)
        if (rawBitmap == null) {
            emptyList()
        } else {
            val side = minOf(rawBitmap.width, rawBitmap.height)
            val startX = (rawBitmap.width - side) / 2
            val startY = (rawBitmap.height - side) / 2
            val square = Bitmap.createBitmap(rawBitmap, startX, startY, side, side)
            val tileW = (square.width / gameState.cols).coerceAtLeast(1)
            val tileH = (square.height / gameState.rows).coerceAtLeast(1)
            buildList {
                for (r in 0 until gameState.rows) {
                    for (c in 0 until gameState.cols) {
                        val piece = Bitmap.createBitmap(square, c * tileW, r * tileH, tileW, tileH)
                        add(piece.asImageBitmap())
                    }
                }
            }
        }
    }

    LaunchedEffect(phase) {
        while (phase == GamePlayPhase.PLAYING) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    LaunchedEffect(gameState.isCompleted, phase) {
        if (phase == GamePlayPhase.PLAYING && gameState.isCompleted && !resultSaved) {
            resultSaved = true
            phase = GamePlayPhase.COMPLETED
            onResultRecorded(
                GameResultPayload(
                    sessionId = sessionId,
                    gameId = GameId.JIGSAW_PUZZLE,
                    difficulty = difficulty,
                    score = gameState.calculateScore(),
                    maxScore = gameState.maxScore,
                    attempts = gameState.moves.coerceAtLeast(1),
                    durationSeconds = elapsedSeconds.coerceAtLeast(1),
                    completionStatus = GameCompletionStatus.COMPLETED
                )
            )
        }
    }

    fun startFresh(newDiff: GameDifficulty = difficulty, pic: JigsawPicture = selectedPicture) {
        difficulty = newDiff
        selectedPicture = pic
        sessionId = UUID.randomUUID().toString()
        elapsedSeconds = 0
        resultSaved = false
        gameState = JigsawPuzzleEngine.createGame(newDiff, pic)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> {
                GameIntroCard(
                    gameId = GameId.JIGSAW_PUZZLE,
                    selectedDifficulty = difficulty,
                    onSelectDifficulty = { difficulty = it },
                    onStartGame = { startFresh(difficulty, selectedPicture) },
                    onBack = onReturnToDashboard,
                    extraNote = "Picture: ${selectedPicture.title} — ${selectedPicture.subtitle}"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    JigsawPicture.entries.forEach { pic ->
                        val active = pic == selectedPicture
                        OutlinedButton(
                            onClick = { selectedPicture = pic },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("jigsaw_scene_${pic.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                if (active) 2.dp else 1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = if (pic == JigsawPicture.COTTAGE_GARDEN) "Garden Photo" else "Tea Table Photo",
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.JIGSAW_PUZZLE.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty, selectedPicture) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.JIGSAW_PUZZLE.gameName,
                score = gameState.calculateScore(),
                maxScore = gameState.maxScore,
                attempts = gameState.moves.coerceAtLeast(1),
                durationSeconds = elapsedSeconds,
                encouragement = "You restored the entire ${gameState.picture.title} photograph!",
                onPlayAgain = { startFresh(difficulty, selectedPicture) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                GameHeaderBar(
                    title = GameId.JIGSAW_PUZZLE.shortTitle,
                    progressLabel = "${gameState.correctPiecesCount}/${gameState.totalPieces} placed • Moves ${gameState.moves}",
                    isPaused = false,
                    onBack = onReturnToDashboard,
                    onTogglePause = { phase = GamePlayPhase.PAUSED },
                    onRestart = { startFresh(difficulty, selectedPicture) }
                )

                FriendlyFeedbackBanner(
                    message = gameState.feedbackText,
                    isPositive = gameState.correctPiecesCount > 0
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = { gameState = JigsawPuzzleEngine.togglePreview(gameState) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("jigsaw_preview_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = if (gameState.showPreview) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (gameState.showPreview) "Hide Preview" else "Preview Photo")
                    }
                    OutlinedButton(
                        onClick = { startFresh(difficulty, selectedPicture) },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("jigsaw_shuffle_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Reset")
                    }
                }

                if (gameState.showPreview) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Image(
                            painter = painterResource(drawableRes),
                            contentDescription = "Preview of ${gameState.picture.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (r in 0 until gameState.rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (c in 0 until gameState.cols) {
                                    val slotIndex = r * gameState.cols + c
                                    val pieceIndex = gameState.tileOrder[slotIndex]
                                    val isSelected = gameState.selectedSlot == slotIndex
                                    val isCorrect = pieceIndex == slotIndex
                                    val pieceBitmap = slicedTiles.getOrNull(pieceIndex)

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(gameState.rows.toFloat() / gameState.cols.toFloat())
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = when {
                                                    isSelected -> 3.dp
                                                    isCorrect -> 2.dp
                                                    else -> 1.dp
                                                },
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isCorrect -> Color(0xFF2E7D32)
                                                    else -> Color.White.copy(alpha = 0.7f)
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                gameState = JigsawPuzzleEngine.tapSlot(gameState, slotIndex)
                                            }
                                            .testTag("jigsaw_slot_$slotIndex"),
                                        contentAlignment = Alignment.TopEnd
                                    ) {
                                        if (pieceBitmap != null) {
                                            Image(
                                                bitmap = pieceBitmap,
                                                contentDescription = "Puzzle piece ${pieceIndex + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        if (isCorrect) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Piece in place",
                                                tint = Color(0xFF2E7D32),
                                                modifier = Modifier
                                                    .padding(4.dp)
                                                    .size(20.dp)
                                                    .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
