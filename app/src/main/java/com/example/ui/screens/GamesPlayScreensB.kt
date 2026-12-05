package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FamilyMember
import com.example.data.model.GameCompletionStatus
import com.example.data.model.GameDifficulty
import com.example.data.model.GameId
import com.example.data.model.GameResultPayload
import com.example.data.model.MemoryItem
import com.example.data.repository.GamesRepository
import com.example.games.CompletePatternEngine
import com.example.games.DailyBrainChallengeEngine
import com.example.games.DifferenceSceneId
import com.example.games.FamilyPhotoQuizEngine
import com.example.games.FindDifferenceEngine
import com.example.games.FindDifferenceState
import com.example.games.PatternToken
import com.example.games.RecallStage
import com.example.games.RememberObjectsEngine
import kotlinx.coroutines.delay
import java.util.UUID

// ============================================================================
// GAME 6: FIND THE DIFFERENCE SCREEN (CUSTOM DUAL CANVAS SCENES)
// ============================================================================

@Composable
fun FindDifferenceGameScreen(
    initialDifficulty: GameDifficulty,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var selectedScene by remember { mutableStateOf(DifferenceSceneId.COTTAGE_GARDEN) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(FindDifferenceEngine.createGame(difficulty, selectedScene)) }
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
                    gameId = GameId.FIND_THE_DIFFERENCE,
                    difficulty = difficulty,
                    score = gameState.score,
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts.coerceAtLeast(gameState.activeDifferences.size),
                    durationSeconds = elapsedSeconds.coerceAtLeast(1),
                    completionStatus = GameCompletionStatus.COMPLETED
                )
            )
        }
    }

    fun startFresh(newDiff: GameDifficulty = difficulty, scene: DifferenceSceneId = selectedScene) {
        difficulty = newDiff
        selectedScene = scene
        sessionId = UUID.randomUUID().toString()
        elapsedSeconds = 0
        resultSaved = false
        gameState = FindDifferenceEngine.createGame(newDiff, scene)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> {
                GameIntroCard(
                    gameId = GameId.FIND_THE_DIFFERENCE,
                    selectedDifficulty = difficulty,
                    onSelectDifficulty = { difficulty = it },
                    onStartGame = { startFresh(difficulty, selectedScene) },
                    onBack = onReturnToDashboard,
                    extraNote = "Scene: ${selectedScene.title} (${FindDifferenceEngine.differenceCountFor(difficulty)} differences to spot)"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DifferenceSceneId.entries.forEach { scene ->
                        val active = scene == selectedScene
                        OutlinedButton(
                            onClick = { selectedScene = scene },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("diff_scene_${scene.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                if (active) 2.dp else 1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = when (scene) {
                                    DifferenceSceneId.COTTAGE_GARDEN -> "Garden"
                                    DifferenceSceneId.COZY_LIVING_ROOM -> "Room"
                                    DifferenceSceneId.MORNING_LAKESIDE -> "Lake"
                                },
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.FIND_THE_DIFFERENCE.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty, selectedScene) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.FIND_THE_DIFFERENCE.gameName,
                score = gameState.score,
                maxScore = gameState.maxScore,
                attempts = gameState.attempts.coerceAtLeast(gameState.activeDifferences.size),
                durationSeconds = elapsedSeconds,
                encouragement = "Sharp eyes! You spotted all ${gameState.activeDifferences.size} differences in ${gameState.scene.title}.",
                onPlayAgain = { startFresh(difficulty, selectedScene) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                GameHeaderBar(
                    title = GameId.FIND_THE_DIFFERENCE.shortTitle,
                    progressLabel = "Found ${gameState.foundIds.size} of ${gameState.activeDifferences.size}",
                    isPaused = false,
                    onBack = onReturnToDashboard,
                    onTogglePause = { phase = GamePlayPhase.PAUSED },
                    onRestart = { startFresh(difficulty, selectedScene) }
                )

                FriendlyFeedbackBanner(
                    message = gameState.feedbackText,
                    isPositive = gameState.foundIds.isNotEmpty()
                )

                DifferenceSceneCanvasCard(
                    label = "Picture A (Original)",
                    state = gameState,
                    isModifiedVariant = false,
                    onTapNormalized = { nx, ny ->
                        gameState = FindDifferenceEngine.tapNormalizedPoint(gameState, nx, ny)
                    },
                    modifier = Modifier.testTag("diff_canvas_original")
                )

                DifferenceSceneCanvasCard(
                    label = "Picture B (Spot the differences)",
                    state = gameState,
                    isModifiedVariant = true,
                    onTapNormalized = { nx, ny ->
                        gameState = FindDifferenceEngine.tapNormalizedPoint(gameState, nx, ny)
                    },
                    modifier = Modifier.testTag("diff_canvas_modified")
                )

                FilledTonalButton(
                    onClick = { gameState = FindDifferenceEngine.revealHint(gameState) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("diff_hint_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Gentle Spotlight Hint", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun DifferenceSceneCanvasCard(
    label: String,
    state: FindDifferenceState,
    isModifiedVariant: Boolean,
    onTapNormalized: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeIds = remember(state.activeDifferences) { state.activeDifferences.map { it.id }.toSet() }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .semantics { contentDescription = "$label interactive scene" }
                    .pointerInput(state.scene, state.difficulty) {
                        detectTapGestures { offset ->
                            if (size.width > 0 && size.height > 0) {
                                onTapNormalized(
                                    (offset.x / size.width).coerceIn(0f, 1f),
                                    (offset.y / size.height).coerceIn(0f, 1f)
                                )
                            }
                        }
                    }
            ) {
                when (state.scene) {
                    DifferenceSceneId.COTTAGE_GARDEN ->
                        drawCottageGardenScene(isModifiedVariant, activeIds)
                    DifferenceSceneId.COZY_LIVING_ROOM ->
                        drawLivingRoomScene(isModifiedVariant, activeIds)
                    DifferenceSceneId.MORNING_LAKESIDE ->
                        drawLakesideScene(isModifiedVariant, activeIds)
                }

                // Draw found difference markers on both scenes
                state.activeDifferences.forEach { spot ->
                    val center = Offset(size.width * spot.normalizedX, size.height * spot.normalizedY)
                    val radius = minOf(size.width, size.height) * 0.13f
                    if (spot.id in state.foundIds) {
                        drawCircle(
                            color = Color(0xFF2E7D32).copy(alpha = 0.22f),
                            radius = radius,
                            center = center
                        )
                        drawCircle(
                            color = Color(0xFF2E7D32),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 6f)
                        )
                    } else if (state.hintedId == spot.id) {
                        drawCircle(
                            color = Color(0xFFF57C00),
                            radius = radius * 1.15f,
                            center = center,
                            style = Stroke(width = 6f)
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCottageGardenScene(modified: Boolean, activeIds: Set<String>) {
    val w = size.width
    val h = size.height
    // Sky & Grass
    drawRect(Color(0xFFCDE9FF), Offset.Zero, Size(w, h * 0.65f))
    drawRect(Color(0xFF81C784), Offset(0f, h * 0.65f), Size(w, h * 0.35f))

    // Diff 1: Sun color/size (0.16, 0.20)
    val sunChanged = modified && "sun_color" in activeIds
    drawCircle(
        color = if (sunChanged) Color(0xFFFF7043) else Color(0xFFFFD54F),
        radius = if (sunChanged) h * 0.14f else h * 0.10f,
        center = Offset(w * 0.16f, h * 0.20f)
    )

    // Cottage body & roof
    drawRect(Color(0xFFFFF3E0), Offset(w * 0.34f, h * 0.42f), Size(w * 0.34f, h * 0.36f))
    val roof = Path().apply {
        moveTo(w * 0.30f, h * 0.43f)
        lineTo(w * 0.51f, h * 0.22f)
        lineTo(w * 0.72f, h * 0.43f)
        close()
    }
    drawPath(roof, Color(0xFF8D6E63))

    // Chimney + Diff 2: Chimney smoke cloud (0.68, 0.18)
    drawRect(Color(0xFF6D4C41), Offset(w * 0.62f, h * 0.24f), Size(w * 0.06f, h * 0.14f))
    val hideSmoke = modified && "chimney_smoke" in activeIds
    if (!hideSmoke) {
        drawCircle(Color.White, h * 0.055f, Offset(w * 0.66f, h * 0.18f))
        drawCircle(Color.White, h * 0.065f, Offset(w * 0.71f, h * 0.15f))
    }

    // Windows
    drawRect(Color(0xFF81D4FA), Offset(w * 0.38f, h * 0.50f), Size(w * 0.07f, h * 0.10f))
    drawRect(Color(0xFF81D4FA), Offset(w * 0.57f, h * 0.50f), Size(w * 0.07f, h * 0.10f))

    // Diff 3: Cottage Door color (0.50, 0.66)
    val doorChanged = modified && "door_color" in activeIds
    drawRoundRect(
        color = if (doorChanged) Color(0xFF00897B) else Color(0xFFD84315),
        topLeft = Offset(w * 0.465f, h * 0.56f),
        size = Size(w * 0.085f, h * 0.22f),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Diff 4: Garden flower bed (0.24, 0.80)
    val flowersChanged = modified && "red_flower" in activeIds
    val flowerColor = if (flowersChanged) Color(0xFF7E57C2) else Color(0xFFE53935)
    drawCircle(flowerColor, h * 0.055f, Offset(w * 0.20f, h * 0.80f))
    drawCircle(flowerColor, h * 0.055f, Offset(w * 0.27f, h * 0.82f))
    drawCircle(Color(0xFFFFEE58), h * 0.025f, Offset(w * 0.20f, h * 0.80f))
    drawCircle(Color(0xFFFFEE58), h * 0.025f, Offset(w * 0.27f, h * 0.82f))

    // Diff 5: Songbird by roof (0.84, 0.30)
    val showBird = !(modified && "extra_bird" in activeIds)
    if (showBird) {
        drawCircle(Color(0xFF1E88E5), h * 0.055f, Offset(w * 0.84f, h * 0.30f))
        drawCircle(Color(0xFFFFCA28), h * 0.022f, Offset(w * 0.88f, h * 0.29f))
    }
}

private fun DrawScope.drawLivingRoomScene(modified: Boolean, activeIds: Set<String>) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFFFFF8E1), Offset.Zero, Size(w, h * 0.72f))
    drawRect(Color(0xFFD7CCC8), Offset(0f, h * 0.72f), Size(w, h * 0.28f))

    // Diff 1: Window view (0.22, 0.28)
    val windowNight = modified && "window_star" in activeIds
    drawRect(
        color = if (windowNight) Color(0xFF283593) else Color(0xFF81D4FA),
        topLeft = Offset(w * 0.12f, h * 0.12f),
        size = Size(w * 0.20f, h * 0.32f)
    )
    if (windowNight) {
        drawCircle(Color(0xFFFFF59D), h * 0.05f, Offset(w * 0.22f, h * 0.26f))
    }

    // Diff 2: Wall clock (0.56, 0.24)
    val clockChanged = modified && "wall_clock" in activeIds
    drawCircle(Color.White, h * 0.10f, Offset(w * 0.56f, h * 0.24f))
    drawCircle(
        color = if (clockChanged) Color(0xFFD81B60) else Color(0xFF1565C0),
        radius = h * 0.10f,
        center = Offset(w * 0.56f, h * 0.24f),
        style = Stroke(width = 6f)
    )
    drawLine(
        color = Color(0xFF263238),
        start = Offset(w * 0.56f, h * 0.24f),
        end = Offset(w * 0.56f, h * 0.17f),
        strokeWidth = 5f
    )
    drawLine(
        color = Color(0xFF263238),
        start = Offset(w * 0.56f, h * 0.24f),
        end = if (clockChanged) Offset(w * 0.50f, h * 0.24f) else Offset(w * 0.61f, h * 0.24f),
        strokeWidth = 5f
    )

    // Diff 3: Reading lamp shade (0.82, 0.42)
    drawLine(Color(0xFF5D4037), Offset(w * 0.82f, h * 0.46f), Offset(w * 0.82f, h * 0.78f), strokeWidth = 8f)
    val lampChanged = modified && "lamp_shade" in activeIds
    drawRoundRect(
        color = if (lampChanged) Color(0xFF26A69A) else Color(0xFFFFB74D),
        topLeft = Offset(w * 0.74f, h * 0.34f),
        size = Size(w * 0.16f, h * 0.15f),
        cornerRadius = CornerRadius(14f, 14f)
    )

    // Armchair + Diff 5: Cushion color (0.28, 0.66)
    drawRoundRect(
        color = Color(0xFF5C6BC0),
        topLeft = Offset(w * 0.16f, h * 0.52f),
        size = Size(w * 0.24f, h * 0.26f),
        cornerRadius = CornerRadius(16f, 16f)
    )
    val cushionChanged = modified && "cushion_color" in activeIds
    drawRoundRect(
        color = if (cushionChanged) Color(0xFFFFCA28) else Color(0xFFEF5350),
        topLeft = Offset(w * 0.22f, h * 0.60f),
        size = Size(w * 0.12f, h * 0.11f),
        cornerRadius = CornerRadius(10f, 10f)
    )

    // Diff 4: Woven floor rug (0.48, 0.82)
    val rugChanged = modified && "rug_stripe" in activeIds
    drawRoundRect(
        color = if (rugChanged) Color(0xFF00897B) else Color(0xFFE57373),
        topLeft = Offset(w * 0.36f, h * 0.77f),
        size = Size(w * 0.28f, h * 0.13f),
        cornerRadius = CornerRadius(18f, 18f)
    )
}

private fun DrawScope.drawLakesideScene(modified: Boolean, activeIds: Set<String>) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFFB3E5FC), Offset.Zero, Size(w, h * 0.56f))
    drawRect(Color(0xFF4FC3F7), Offset(0f, h * 0.56f), Size(w, h * 0.44f))

    // Diff 1: Sun (0.82, 0.20)
    val sunChanged = modified && "sun_rays" in activeIds
    drawCircle(
        color = if (sunChanged) Color(0xFFFF8A65) else Color(0xFFFFEE58),
        radius = if (sunChanged) h * 0.13f else h * 0.09f,
        center = Offset(w * 0.82f, h * 0.20f)
    )

    // Diff 5: Floating cloud (0.30, 0.20)
    val hideCloud = modified && "cloud_puff" in activeIds
    if (!hideCloud) {
        drawCircle(Color.White, h * 0.07f, Offset(w * 0.26f, h * 0.20f))
        drawCircle(Color.White, h * 0.08f, Offset(w * 0.33f, h * 0.20f))
    }

    // Diff 3: Pine tree on shore (0.16, 0.56)
    drawRect(Color(0xFF66BB6A), Offset(0f, h * 0.52f), Size(w * 0.28f, h * 0.14f))
    val hideTree = modified && "pine_tree" in activeIds
    if (!hideTree) {
        val tree = Path().apply {
            moveTo(w * 0.16f, h * 0.34f)
            lineTo(w * 0.09f, h * 0.58f)
            lineTo(w * 0.23f, h * 0.58f)
            close()
        }
        drawPath(tree, Color(0xFF2E7D32))
    }

    // Sailboat + Diff 2: Sailboat flag/sail color (0.46, 0.48)
    drawRect(Color(0xFF8D6E63), Offset(w * 0.38f, h * 0.62f), Size(w * 0.20f, h * 0.08f))
    val sailChanged = modified && "boat_flag" in activeIds
    val sail = Path().apply {
        moveTo(w * 0.48f, h * 0.34f)
        lineTo(w * 0.40f, h * 0.60f)
        lineTo(w * 0.54f, h * 0.60f)
        close()
    }
    drawPath(sail, if (sailChanged) Color(0xFFFF7043) else Color.White)

    // Diff 4: Duck on water (0.74, 0.78)
    val hideDuck = modified && "lake_duck" in activeIds
    if (!hideDuck) {
        drawCircle(Color(0xFFFFCA28), h * 0.06f, Offset(w * 0.74f, h * 0.78f))
        drawCircle(Color(0xFFFFCA28), h * 0.04f, Offset(w * 0.79f, h * 0.73f))
    }
}

// ============================================================================
// GAME 7: COMPLETE THE PATTERN SCREEN
// ============================================================================

@Composable
fun CompletePatternGameScreen(
    initialDifficulty: GameDifficulty,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(CompletePatternEngine.createGame(difficulty)) }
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
                    gameId = GameId.COMPLETE_THE_PATTERN,
                    difficulty = difficulty,
                    score = gameState.score,
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts.coerceAtLeast(gameState.questions.size),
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
        gameState = CompletePatternEngine.createGame(newDiff)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> GameIntroCard(
                gameId = GameId.COMPLETE_THE_PATTERN,
                selectedDifficulty = difficulty,
                onSelectDifficulty = { difficulty = it },
                onStartGame = { startFresh(difficulty) },
                onBack = onReturnToDashboard
            )

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.COMPLETE_THE_PATTERN.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.COMPLETE_THE_PATTERN.gameName,
                score = gameState.score,
                maxScore = gameState.maxScore,
                attempts = gameState.attempts.coerceAtLeast(gameState.questions.size),
                durationSeconds = elapsedSeconds,
                encouragement = "You completed all ${gameState.questions.size} visual and number patterns!",
                onPlayAgain = { startFresh(difficulty) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                val question = gameState.currentQuestion ?: return
                GameHeaderBar(
                    title = GameId.COMPLETE_THE_PATTERN.shortTitle,
                    progressLabel = "Pattern ${gameState.currentIndex + 1} of ${gameState.questions.size}",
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
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "What comes next in the pattern?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            question.sequence.forEach { token ->
                                PatternTokenBox(token = token, modifier = Modifier.size(48.dp))
                            }
                            Surface(
                                modifier = Modifier.size(52.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (gameState.isCurrentSolved) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (gameState.isCurrentSolved) {
                                        PatternTokenContent(question.answer)
                                    } else {
                                        Text(
                                            text = "?",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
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
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        } else if (!gameState.isCurrentSolved) {
                            OutlinedButton(
                                onClick = { gameState = CompletePatternEngine.revealHint(gameState) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pattern_hint_button"),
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

                val pairs = question.options.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    pairs.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { option ->
                                val isRight = gameState.isCurrentSolved && option.id == question.answer.id
                                val isPicked = gameState.selectedOptionId == option.id
                                Card(
                                    onClick = {
                                        gameState = CompletePatternEngine.selectOption(gameState, option.id)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(82.dp)
                                        .testTag("pattern_opt_${option.id}"),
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
                                        color = if (isRight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        PatternTokenContent(option)
                                        if (option.iconKey != null) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (gameState.isCurrentSolved) {
                    Button(
                        onClick = { gameState = CompletePatternEngine.advance(gameState) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("pattern_next_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (gameState.currentIndex + 1 == gameState.questions.size) "Finish Activity" else "Next Pattern",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PatternTokenBox(token: PatternToken, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            PatternTokenContent(token)
        }
    }
}

@Composable
private fun PatternTokenContent(token: PatternToken) {
    if (token.iconKey != null) {
        Icon(
            imageVector = familiarObjectIcon(token.iconKey),
            contentDescription = token.label,
            tint = familiarObjectTint(token.iconKey),
            modifier = Modifier.size(28.dp)
        )
    } else {
        Text(
            text = token.label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

// ============================================================================
// GAME 8: REMEMBER THE OBJECTS SCREEN (SELF-PACED STUDY -> RECALL -> REVIEW)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RememberObjectsGameScreen(
    initialDifficulty: GameDifficulty,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(RememberObjectsEngine.createGame(difficulty)) }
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
            onResultRecorded(
                GameResultPayload(
                    sessionId = sessionId,
                    gameId = GameId.REMEMBER_THE_OBJECTS,
                    difficulty = difficulty,
                    score = gameState.score,
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts.coerceAtLeast(1),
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
        gameState = RememberObjectsEngine.createGame(newDiff)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> GameIntroCard(
                gameId = GameId.REMEMBER_THE_OBJECTS,
                selectedDifficulty = difficulty,
                onSelectDifficulty = { difficulty = it },
                onStartGame = { startFresh(difficulty) },
                onBack = onReturnToDashboard,
                extraNote = "You will look at ${RememberObjectsEngine.targetCountFor(difficulty)} familiar objects at your own pace — no countdown timer."
            )

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.REMEMBER_THE_OBJECTS.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.REMEMBER_THE_OBJECTS.gameName,
                score = gameState.score,
                maxScore = gameState.maxScore,
                attempts = gameState.attempts.coerceAtLeast(1),
                durationSeconds = elapsedSeconds,
                encouragement = "You recalled ${gameState.correctRecalledCount} of ${gameState.targetObjects.size} objects!",
                onPlayAgain = { startFresh(difficulty) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                GameHeaderBar(
                    title = GameId.REMEMBER_THE_OBJECTS.shortTitle,
                    progressLabel = when (gameState.stage) {
                        RecallStage.STUDY -> "Step 1: Look & Remember (${gameState.targetObjects.size} objects)"
                        RecallStage.RECALL -> "Step 2: Pick ${gameState.selectedIds.size}/${gameState.targetObjects.size}"
                        RecallStage.REVIEW -> "Review: ${gameState.correctRecalledCount}/${gameState.targetObjects.size} recalled"
                    },
                    isPaused = false,
                    onBack = onReturnToDashboard,
                    onTogglePause = { phase = GamePlayPhase.PAUSED },
                    onRestart = { startFresh(difficulty) }
                )

                FriendlyFeedbackBanner(
                    message = gameState.feedbackText,
                    isPositive = gameState.stage == RecallStage.REVIEW
                )

                when (gameState.stage) {
                    RecallStage.STUDY -> {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            gameState.targetObjects.forEach { obj ->
                                Card(
                                    modifier = Modifier.width(104.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = familiarObjectIcon(obj.iconKey),
                                            contentDescription = obj.label,
                                            tint = familiarObjectTint(obj.iconKey),
                                            modifier = Modifier.size(38.dp)
                                        )
                                        Text(
                                            text = obj.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { gameState = RememberObjectsEngine.beginRecall(gameState) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("recall_hide_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "I'm Ready — Hide Objects",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    RecallStage.RECALL, RecallStage.REVIEW -> {
                        val targetIds = remember(gameState.targetObjects) {
                            gameState.targetObjects.map { it.id }.toSet()
                        }
                        val rows = gameState.recallOptions.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { obj ->
                                        val isSelected = obj.id in gameState.selectedIds
                                        val isTarget = obj.id in targetIds
                                        val isReview = gameState.stage == RecallStage.REVIEW
                                        Card(
                                            onClick = {
                                                if (!isReview) {
                                                    gameState = RememberObjectsEngine.toggleSelection(gameState, obj.id)
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(92.dp)
                                                .testTag("recall_obj_${obj.id}"),
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = when {
                                                    isReview && isTarget -> MaterialTheme.colorScheme.primaryContainer
                                                    !isReview && isSelected -> MaterialTheme.colorScheme.secondaryContainer
                                                    else -> MaterialTheme.colorScheme.surface
                                                }
                                            ),
                                            border = BorderStroke(
                                                width = if (isSelected || (isReview && isTarget)) 2.dp else 1.dp,
                                                color = when {
                                                    isReview && isTarget -> MaterialTheme.colorScheme.primary
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.outlineVariant
                                                }
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = familiarObjectIcon(obj.iconKey),
                                                    contentDescription = obj.label,
                                                    tint = familiarObjectTint(obj.iconKey),
                                                    modifier = Modifier.size(34.dp)
                                                )
                                                Text(
                                                    text = obj.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isSelected || (isReview && isTarget)) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Selected",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (gameState.stage == RecallStage.RECALL) {
                            Button(
                                onClick = { gameState = RememberObjectsEngine.submitRecall(gameState) },
                                enabled = gameState.selectedIds.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("recall_submit_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = "Check My Memory",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Button(
                                onClick = { phase = GamePlayPhase.COMPLETED },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("recall_finish_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = "View Summary",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// GAME 9: FAMILY PHOTO QUIZ SCREEN (USES AUTHORIZED MEMORY BOOK & IMPORTANT PEOPLE)
// ============================================================================

@Composable
fun FamilyPhotoQuizGameScreen(
    initialDifficulty: GameDifficulty,
    memories: List<MemoryItem>,
    familyMembers: List<FamilyMember>,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember(memories.size, familyMembers.size) {
        mutableStateOf(FamilyPhotoQuizEngine.createGame(difficulty, memories, familyMembers))
    }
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
                    gameId = GameId.FAMILY_PHOTO_QUIZ,
                    difficulty = difficulty,
                    score = gameState.score,
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts.coerceAtLeast(gameState.questions.size),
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
        gameState = FamilyPhotoQuizEngine.createGame(newDiff, memories, familyMembers)
        phase = GamePlayPhase.PLAYING
    }

    val personalCount = memories.size + familyMembers.size
    val introNote = if (personalCount > 0) {
        "Personalized using your ${memories.size} Memory Book stories and ${familyMembers.size} Important People. Private diary photos are never used."
    } else {
        "Practice mode active — add photos in your Memory Book or Important People anytime to personalize this quiz."
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> GameIntroCard(
                gameId = GameId.FAMILY_PHOTO_QUIZ,
                selectedDifficulty = difficulty,
                onSelectDifficulty = { difficulty = it },
                onStartGame = { startFresh(difficulty) },
                onBack = onReturnToDashboard,
                extraNote = introNote
            )

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.FAMILY_PHOTO_QUIZ.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.FAMILY_PHOTO_QUIZ.gameName,
                score = gameState.score,
                maxScore = gameState.maxScore,
                attempts = gameState.attempts.coerceAtLeast(gameState.questions.size),
                durationSeconds = elapsedSeconds,
                encouragement = if (gameState.isUsingPersonalData) {
                    "What a heartwarming trip through your memories and loved ones!"
                } else {
                    "Great practice! Add memories or important people anytime for personal photo cards."
                },
                onPlayAgain = { startFresh(difficulty) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                val q = gameState.currentQuestion ?: return
                GameHeaderBar(
                    title = GameId.FAMILY_PHOTO_QUIZ.shortTitle,
                    progressLabel = "Card ${gameState.currentIndex + 1} of ${gameState.questions.size}",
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
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!q.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = q.photoUrl,
                                contentDescription = "Memory photo for quiz",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = familiarObjectIcon(q.fallbackIconKey),
                                    contentDescription = null,
                                    tint = familiarObjectTint(q.fallbackIconKey),
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Text(
                            text = q.prompt,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        if (q.subtitleHint.isNotBlank()) {
                            Text(
                                text = q.subtitleHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                FriendlyFeedbackBanner(
                    message = gameState.feedbackText,
                    isPositive = gameState.isCurrentSolved
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    q.choices.forEachIndexed { idx, choice ->
                        val isRight = gameState.isCurrentSolved && choice == q.correctAnswer
                        val isPicked = gameState.selectedChoice == choice
                        Surface(
                            onClick = {
                                gameState = FamilyPhotoQuizEngine.selectAnswer(gameState, choice)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .testTag("family_quiz_choice_$idx"),
                            shape = RoundedCornerShape(16.dp),
                            color = when {
                                isRight -> MaterialTheme.colorScheme.primary
                                isPicked -> MaterialTheme.colorScheme.tertiaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isRight || isPicked) 2.dp else 1.dp,
                                color = if (isRight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = choice,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isRight) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                if (gameState.isCurrentSolved) {
                    Button(
                        onClick = { gameState = FamilyPhotoQuizEngine.advance(gameState) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("family_quiz_next_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (gameState.currentIndex + 1 == gameState.questions.size) "Finish Quiz" else "Next Memory Card",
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
// GAME 10: DAILY BRAIN CHALLENGE SCREEN (3-STEP DAILY MIX)
// ============================================================================

@Composable
fun DailyBrainChallengeGameScreen(
    initialDifficulty: GameDifficulty,
    alreadyCompletedToday: Boolean,
    onResultRecorded: (GameResultPayload) -> Unit,
    onReturnToDashboard: () -> Unit
) {
    val todayKey = remember { GamesRepository.dateKeyFromMillis(System.currentTimeMillis()) }
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var phase by remember { mutableStateOf(GamePlayPhase.INTRO) }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var gameState by remember { mutableStateOf(DailyBrainChallengeEngine.createForDate(todayKey, difficulty)) }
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
                    gameId = GameId.DAILY_BRAIN_CHALLENGE,
                    difficulty = difficulty,
                    score = gameState.score,
                    maxScore = gameState.maxScore,
                    attempts = gameState.attempts.coerceAtLeast(gameState.steps.size),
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
        gameState = DailyBrainChallengeEngine.createForDate(todayKey, newDiff)
        phase = GamePlayPhase.PLAYING
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            GamePlayPhase.INTRO -> GameIntroCard(
                gameId = GameId.DAILY_BRAIN_CHALLENGE,
                selectedDifficulty = difficulty,
                onSelectDifficulty = { difficulty = it },
                onStartGame = { startFresh(difficulty) },
                onBack = onReturnToDashboard,
                extraNote = if (alreadyCompletedToday) {
                    "You already completed today's challenge ($todayKey) — feel free to replay anytime for fun!"
                } else {
                    "Today's 3-step mix ($todayKey): Number Sequence, Pattern Match, and Familiar Object."
                }
            )

            GamePlayPhase.PAUSED -> GamePausedCard(
                gameName = GameId.DAILY_BRAIN_CHALLENGE.gameName,
                onResume = { phase = GamePlayPhase.PLAYING },
                onRestart = { startFresh(difficulty) },
                onExit = onReturnToDashboard
            )

            GamePlayPhase.COMPLETED -> GameCompletionCard(
                gameName = GameId.DAILY_BRAIN_CHALLENGE.gameName,
                score = gameState.score,
                maxScore = gameState.maxScore,
                attempts = gameState.attempts.coerceAtLeast(gameState.steps.size),
                durationSeconds = elapsedSeconds,
                encouragement = "You finished all 3 activities in today's Daily Brain Challenge!",
                onPlayAgain = { startFresh(difficulty) },
                onReturnToDashboard = onReturnToDashboard
            )

            GamePlayPhase.PLAYING -> {
                val step = gameState.currentStep ?: return
                GameHeaderBar(
                    title = GameId.DAILY_BRAIN_CHALLENGE.shortTitle,
                    progressLabel = step.kind.title,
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
                            text = step.prompt,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        if (step.sequenceLabels.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                step.sequenceLabels.forEachIndexed { idx, label ->
                                    val iconKey = step.sequenceIconKeys.getOrNull(idx)
                                    Surface(
                                        modifier = Modifier.size(46.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (iconKey != null) {
                                                Icon(
                                                    imageVector = familiarObjectIcon(iconKey),
                                                    contentDescription = label,
                                                    tint = familiarObjectTint(iconKey),
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            } else {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (gameState.isCurrentSolved) "✓" else "?",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        if (gameState.showHint) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "Hint: ${step.hintText}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        } else if (!gameState.isCurrentSolved) {
                            OutlinedButton(
                                onClick = { gameState = DailyBrainChallengeEngine.revealHint(gameState) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("daily_hint_button"),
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

                val pairs = step.choices.mapIndexed { idx, c -> c to step.choiceIconKeys.getOrNull(idx) }.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    pairs.forEach { rowChoices ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowChoices.forEach { (choice, iconKey) ->
                                val isRight = gameState.isCurrentSolved && choice == step.correctAnswer
                                val isPicked = gameState.selectedChoice == choice
                                Card(
                                    onClick = {
                                        gameState = DailyBrainChallengeEngine.selectChoice(gameState, choice)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(78.dp)
                                        .testTag("daily_choice_$choice"),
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
                                        color = if (isRight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        if (iconKey != null) {
                                            Icon(
                                                imageVector = familiarObjectIcon(iconKey),
                                                contentDescription = choice,
                                                tint = familiarObjectTint(iconKey),
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = choice,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (gameState.isCurrentSolved) {
                    Button(
                        onClick = { gameState = DailyBrainChallengeEngine.advance(gameState) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("daily_next_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (gameState.currentStepIndex + 1 == gameState.steps.size) "Complete Daily Challenge" else "Next Step",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
