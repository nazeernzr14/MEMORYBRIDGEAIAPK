package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CaregiverConnection
import com.example.data.model.DailyGameActivityPoint
import com.example.data.model.FamilyMember
import com.example.data.model.GameDifficulty
import com.example.data.model.GameId
import com.example.data.model.GameProgressSummary
import com.example.data.model.GameResultPayload
import com.example.data.model.GameSession
import com.example.data.model.MemoryItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PrimaryActionButton
import com.example.viewmodel.GamesUiState

// ============================================================================
// PATIENT BRAIN ACTIVITIES HUB & ACTIVE GAME ROUTER
// ============================================================================

@Composable
fun PatientBrainActivitiesScreen(
    uiState: GamesUiState,
    memories: List<MemoryItem>,
    familyMembers: List<FamilyMember>,
    onOpenGame: (GameId) -> Unit,
    onCloseActiveGame: () -> Unit,
    onToggleFavourite: (GameId) -> Unit,
    onUpdatePreferredDifficulty: (GameDifficulty) -> Unit,
    onToggleShareWithCaregivers: (Boolean) -> Unit,
    onRecordGameResult: (GameResultPayload) -> Unit,
    onSyncOfflineSessions: () -> Unit
) {
    val activeGame = uiState.activeGameId
    if (activeGame != null) {
        BackHandler { onCloseActiveGame() }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("active_game_container_${activeGame.id}"),
            contentPadding = PaddingValues(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Box(modifier = Modifier.widthIn(max = 640.dp)) {
                    val preferredDiff = uiState.preferences.preferredDifficultyEnum
                    when (activeGame) {
                        GameId.MEMORY_CARD_MATCHING -> MemoryCardGameScreen(
                            initialDifficulty = preferredDiff,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.PICTURE_RECOGNITION -> PictureRecognitionGameScreen(
                            initialDifficulty = preferredDiff,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.NUMBER_SEQUENCE -> NumberSequenceGameScreen(
                            initialDifficulty = preferredDiff,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.WORD_PUZZLE -> WordPuzzleGameScreen(
                            initialDifficulty = preferredDiff,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.JIGSAW_PUZZLE -> JigsawPuzzleGameScreen(
                            initialDifficulty = preferredDiff,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.FIND_THE_DIFFERENCE -> FindDifferenceGameScreen(
                            initialDifficulty = preferredDiff,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.COMPLETE_THE_PATTERN -> CompletePatternGameScreen(
                            initialDifficulty = preferredDiff,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.REMEMBER_THE_OBJECTS -> RememberObjectsGameScreen(
                            initialDifficulty = preferredDiff,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.FAMILY_PHOTO_QUIZ -> FamilyPhotoQuizGameScreen(
                            initialDifficulty = preferredDiff,
                            memories = memories,
                            familyMembers = familyMembers,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )

                        GameId.DAILY_BRAIN_CHALLENGE -> DailyBrainChallengeGameScreen(
                            initialDifficulty = preferredDiff,
                            alreadyCompletedToday = uiState.progressSummary.dailyChallengeCompletedToday,
                            onResultRecorded = onRecordGameResult,
                            onReturnToDashboard = onCloseActiveGame
                        )
                    }
                }
            }
        }
        return
    }

    val summary = uiState.progressSummary
    val favouriteGames = uiState.preferences.favouriteGameIds.mapNotNull { GameId.fromId(it) }
    val recentGames = summary.recentlyPlayedGameIds

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("patient_brain_activities_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Gentle Brain Activities",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Calm, enjoyable activities with no pressure and no timers, designed to keep your mind gently engaged at your own pace.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("games_non_medical_notice"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "For enjoyable cognitive engagement and daily practice only. These activities do not diagnose, prevent, treat, or reverse Alzheimer's disease or dementia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Offline sync notice if pending
                if (uiState.pendingOfflineCount > 0) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null)
                            Text(
                                text = "${uiState.pendingOfflineCount} session(s) saved offline and ready to sync.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = onSyncOfflineSessions,
                                modifier = Modifier.testTag("games_sync_offline_button")
                            ) {
                                Text("Sync")
                            }
                        }
                    }
                }

                // 1. Featured Daily Brain Challenge Hero Card
                DailyChallengeHeroCard(
                    completedToday = summary.dailyChallengeCompletedToday,
                    onPlayDailyChallenge = { onOpenGame(GameId.DAILY_BRAIN_CHALLENGE) }
                )

                // 2. Progress Summary & Weekly Activity Chart
                GamesProgressSummaryCard(
                    summary = summary,
                    title = "Your Activity Progress"
                )

                // 3. Comfort Level & Caregiver Privacy Controls
                PatientGameSettingsCard(
                    preferredDifficulty = uiState.preferences.preferredDifficultyEnum,
                    shareWithCaregivers = uiState.preferences.shareProgressWithCaregivers,
                    onSelectDifficulty = onUpdatePreferredDifficulty,
                    onToggleShare = onToggleShareWithCaregivers
                )

                // 4. Favourite Games
                if (favouriteGames.isNotEmpty()) {
                    Text(
                        text = "Favourite Games",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(favouriteGames, key = { "fav_${it.id}" }) { game ->
                            CompactGameHighlightCard(
                                gameId = game,
                                badgeText = "Favourite",
                                onClick = { onOpenGame(game) }
                            )
                        }
                    }
                }

                // 5. Recently Played
                if (recentGames.isNotEmpty()) {
                    Text(
                        text = "Recently Played",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentGames, key = { "recent_${it.id}" }) { game ->
                            CompactGameHighlightCard(
                                gameId = game,
                                badgeText = "Recent",
                                onClick = { onOpenGame(game) }
                            )
                        }
                    }
                }

                // 6. All 10 Playable Games
                Text(
                    text = "All 10 Brain Activities",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        items(GameId.entries, key = { it.id }) { game ->
            val isFav = game.id in uiState.preferences.favouriteGameIds
            val playStats = summary.mostPlayedGames.firstOrNull { it.gameId == game }
            Box(modifier = Modifier.widthIn(max = 680.dp)) {
                GameCatalogCard(
                    gameId = game,
                    isFavourite = isFav,
                    playsCount = playStats?.plays ?: 0,
                    bestScore = playStats?.bestScore ?: 0,
                    onPlay = { onOpenGame(game) },
                    onToggleFavourite = { onToggleFavourite(game) }
                )
            }
        }

        item {
            Box(modifier = Modifier.widthIn(max = 680.dp)) {
                NonClinicalDisclaimerBanner()
            }
        }
    }
}

// ============================================================================
// CAREGIVER READ-ONLY COGNITIVE ACTIVITY OVERVIEW
// ============================================================================

@Composable
fun CaregiverGamesProgressScreen(
    activeConnection: CaregiverConnection?,
    uiState: GamesUiState,
    onOpenConnections: () -> Unit
) {
    if (activeConnection == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                EmptyStateCard(
                    icon = Icons.Rounded.Lock,
                    title = "Patient Consent Required",
                    message = "Connect with a patient using their Care Code and receive their approval before viewing shared brain activity progress."
                )
                PrimaryActionButton(
                    text = "Open Family Connections",
                    leadingIcon = Icons.Rounded.Groups,
                    onClick = onOpenConnections,
                    modifier = Modifier.testTag("caregiver_games_goto_connections")
                )
            }
        }
        return
    }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (uiState.isProgressPrivateToPatient) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                EmptyStateCard(
                    icon = Icons.Rounded.Shield,
                    title = "Game Progress Kept Private",
                    message = "${activeConnection.patientName} has currently chosen to keep their Brain Activities progress private. They can turn caregiver sharing back on anytime from their Brain Activities screen."
                )
            }
        }
        return
    }

    val summary = uiState.progressSummary
    val favouriteGames = uiState.preferences.favouriteGameIds.mapNotNull { GameId.fromId(it) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("caregiver_games_progress_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "${activeConnection.patientName}'s Brain Activities",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Read-only summary shared with ${activeConnection.patientName}'s permission.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                GamesProgressSummaryCard(
                    summary = summary,
                    title = "Participation & Weekly Activity"
                )

                // Difficulty Levels & Favourite Games Card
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Preferred Pace & Difficulty Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Current comfort setting: ${uiState.preferences.preferredDifficultyEnum.label}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GameDifficulty.entries.forEach { diff ->
                                val count = summary.difficultyCounts[diff] ?: 0
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = diff.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (favouriteGames.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Favourite Games",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = favouriteGames.joinToString(" • ") { it.shortTitle },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (summary.mostPlayedGames.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Most Played Activities",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            summary.mostPlayedGames.take(3).forEach { stat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stat.gameId.gameName,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "${stat.plays} play${if (stat.plays == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Recent Game Sessions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (uiState.sessions.isEmpty()) {
            item {
                Box(modifier = Modifier.widthIn(max = 680.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.EmojiEvents,
                        title = "No Sessions Recorded Yet",
                        message = "Once ${activeConnection.patientName} plays a brain activity, their progress summary will appear here."
                    )
                }
            }
        } else {
            items(uiState.sessions.take(15), key = { it.sessionId }) { session ->
                Box(modifier = Modifier.widthIn(max = 680.dp)) {
                    CaregiverSessionRowCard(session = session)
                }
            }
        }

        item {
            Box(modifier = Modifier.widthIn(max = 680.dp)) {
                NonClinicalDisclaimerBanner()
            }
        }
    }
}

// ============================================================================
// SHARED DASHBOARD CARDS & WEEKLY BAR CHART
// ============================================================================

@Composable
private fun DailyChallengeHeroCard(
    completedToday: Boolean,
    onPlayDailyChallenge: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (completedToday) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                        contentDescription = "Daily Brain Challenge",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daily Brain Challenge",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = if (completedToday) {
                            "Completed today — wonderful effort! Replay anytime."
                        } else {
                            "A gentle 3-step mix picked fresh for today."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            Button(
                onClick = onPlayDailyChallenge,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("play_daily_challenge_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (completedToday) "Replay Today's Challenge" else "Start Today's Challenge",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GamesProgressSummaryCard(
    summary: GameProgressSummary,
    title: String
) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProgressStatPill(
                    label = "Today",
                    value = summary.dailySessionsCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                ProgressStatPill(
                    label = "This Week",
                    value = summary.weeklySessionsCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                ProgressStatPill(
                    label = "Total Played",
                    value = summary.totalGamesPlayed.toString(),
                    modifier = Modifier.weight(1f)
                )
                ProgressStatPill(
                    label = "Completed",
                    value = summary.totalGamesCompleted.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            if (summary.sevenDayActivity.isNotEmpty()) {
                Text(
                    text = "Last 7 Days (${summary.activeDaysThisWeek} active day${if (summary.activeDaysThisWeek == 1) "" else "s"})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                WeeklyActivityBarChart(points = summary.sevenDayActivity)
            }
        }
    }
}

@Composable
private fun ProgressStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WeeklyActivityBarChart(points: List<DailyGameActivityPoint>) {
    val maxVal = (points.maxOfOrNull { it.sessionsCount } ?: 1).coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        points.forEach { point ->
            val ratio = (point.sessionsCount.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val barHeight = (12f + ratio * 48f).dp
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (point.sessionsCount > 0) {
                    Text(
                        text = point.sessionsCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(
                            if (point.sessionsCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = point.shortDayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PatientGameSettingsCard(
    preferredDifficulty: GameDifficulty,
    shareWithCaregivers: Boolean,
    onSelectDifficulty: (GameDifficulty) -> Unit,
    onToggleShare: (Boolean) -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Default Comfort Pace",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GameDifficulty.entries.forEach { diff ->
                    val selected = diff == preferredDifficulty
                    Surface(
                        onClick = { onSelectDifficulty(diff) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hub_difficulty_${diff.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = diff.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share progress with approved caregivers",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (shareWithCaregivers) {
                            "Approved caregivers can view your games played and weekly participation (read-only)."
                        } else {
                            "Your game scores and history are completely private to you."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = shareWithCaregivers,
                    onCheckedChange = onToggleShare,
                    modifier = Modifier.testTag("share_games_with_caregiver_switch")
                )
            }
        }
    }
}

@Composable
private fun CompactGameHighlightCard(
    gameId: GameId,
    badgeText: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .width(164.dp)
            .testTag("highlight_game_${gameId.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = gameIconFor(gameId),
                    contentDescription = gameId.gameName,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = gameId.shortTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = gameId.category,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GameCatalogCard(
    gameId: GameId,
    isFavourite: Boolean,
    playsCount: Int,
    bestScore: Int,
    onPlay: () -> Unit,
    onToggleFavourite: () -> Unit
) {
    Card(
        onClick = onPlay,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("game_card_${gameId.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = gameIconFor(gameId),
                    contentDescription = gameId.gameName,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = gameId.gameName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = gameId.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = gameId.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (playsCount > 0) {
                        Text(
                            text = "$playsCount played • Best $bestScore",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleFavourite,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("fav_game_${gameId.id}")
            ) {
                Icon(
                    imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavourite) "Remove ${gameId.gameName} from favourites" else "Add ${gameId.gameName} to favourites",
                    tint = if (isFavourite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CaregiverSessionRowCard(session: GameSession) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val gameEnum = session.gameEnum
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = gameEnum?.let { gameIconFor(it) } ?: Icons.Rounded.EmojiEvents,
                    contentDescription = session.gameName,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.gameName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${session.difficultyEnum.label} • ${session.statusEnum.label} • ${formatDurationFriendly(session.durationSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (session.dateKey.isNotBlank()) {
                    Text(
                        text = session.dateKey,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "${session.score}/${session.maxScore}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun NonClinicalDisclaimerBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Brain Activities are designed for gentle entertainment and everyday mental practice. They do not diagnose, prevent, or treat any medical condition.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
