package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.GameCompletionStatus
import com.example.data.model.GameDifficulty
import com.example.data.model.GameId
import com.example.data.model.GamePreferences
import com.example.data.model.GameProgressSummary
import com.example.data.model.GameResultPayload
import com.example.data.model.GameSession
import com.example.data.repository.GamesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GamesUiState(
    val activePatientUid: String = "",
    val activePatientName: String = "",
    val isPatientOwner: Boolean = true,
    val isLoading: Boolean = true,
    val sessions: List<GameSession> = emptyList(),
    val preferences: GamePreferences = GamePreferences(),
    val progressSummary: GameProgressSummary = GameProgressSummary(),
    val pendingOfflineCount: Int = 0,
    val isProgressPrivateToPatient: Boolean = false,
    val activeGameId: GameId? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class GamesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GamesRepository(application)

    private val _uiState = MutableStateFlow(GamesUiState())
    val uiState: StateFlow<GamesUiState> = _uiState.asStateFlow()

    private var prefsJob: Job? = null
    private var sessionsJob: Job? = null
    private var cloudSessionsCache: List<GameSession> = emptyList()
    private val recordedSessionIds = mutableSetOf<String>()

    fun bindPatientScope(
        patientUid: String,
        patientName: String = "",
        isPatientOwner: Boolean = true
    ) {
        if (patientUid.isBlank()) return
        val current = _uiState.value
        if (current.activePatientUid == patientUid && current.isPatientOwner == isPatientOwner) {
            if (isPatientOwner) syncPendingOfflineSessions()
            return
        }

        prefsJob?.cancel()
        sessionsJob?.cancel()
        cloudSessionsCache = emptyList()

        val pending = if (isPatientOwner) repository.getPendingOfflineSessions(patientUid) else emptyList()
        val initialSessions = GamesRepository.mergeCloudAndPendingSessions(emptyList(), pending)

        _uiState.value = GamesUiState(
            activePatientUid = patientUid,
            activePatientName = patientName,
            isPatientOwner = isPatientOwner,
            isLoading = true,
            sessions = initialSessions,
            progressSummary = GamesRepository.computeProgressSummary(initialSessions),
            pendingOfflineCount = pending.size
        )

        prefsJob = viewModelScope.launch {
            repository.observeGamePreferences(patientUid).collect { prefs ->
                val caregiverBlocked = !isPatientOwner && !prefs.shareProgressWithCaregivers
                _uiState.update { state ->
                    state.copy(
                        preferences = prefs,
                        isProgressPrivateToPatient = caregiverBlocked || state.isProgressPrivateToPatient
                    )
                }
            }
        }

        sessionsJob = viewModelScope.launch {
            repository.observeGameSessions(patientUid).collect { update ->
                cloudSessionsCache = update.sessions
                val localPending = if (isPatientOwner) {
                    repository.getPendingOfflineSessions(patientUid)
                } else {
                    emptyList()
                }
                val merged = GamesRepository.mergeCloudAndPendingSessions(
                    cloudSessions = update.sessions,
                    pendingSessions = localPending
                )
                val prefs = _uiState.value.preferences
                val privateNotice = !isPatientOwner &&
                    (update.permissionRestricted || !prefs.shareProgressWithCaregivers)

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        sessions = if (privateNotice) emptyList() else merged,
                        progressSummary = GamesRepository.computeProgressSummary(
                            if (privateNotice) emptyList() else merged
                        ),
                        pendingOfflineCount = localPending.size,
                        isProgressPrivateToPatient = privateNotice,
                        errorMessage = update.errorMessage
                    )
                }
            }
        }

        if (isPatientOwner) {
            syncPendingOfflineSessions()
        }
    }

    fun openGame(gameId: GameId) {
        _uiState.update { it.copy(activeGameId = gameId, statusMessage = null, errorMessage = null) }
    }

    fun closeActiveGame() {
        _uiState.update { it.copy(activeGameId = null) }
    }

    fun clearBannerMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun toggleFavourite(gameId: GameId) {
        val state = _uiState.value
        if (!state.isPatientOwner || state.activePatientUid.isBlank()) return
        val currentFavs = state.preferences.favouriteGameIds.toMutableList()
        val isNowFav = if (currentFavs.contains(gameId.id)) {
            currentFavs.remove(gameId.id)
            false
        } else {
            currentFavs.add(gameId.id)
            true
        }
        val updatedPrefs = state.preferences.copy(favouriteGameIds = currentFavs)
        _uiState.update {
            it.copy(
                preferences = updatedPrefs,
                statusMessage = if (isNowFav) {
                    "Added ${gameId.shortTitle} to your favourites."
                } else {
                    "Removed ${gameId.shortTitle} from favourites."
                }
            )
        }
        viewModelScope.launch {
            repository.saveGamePreferences(
                patientUid = state.activePatientUid,
                favouriteGameIds = currentFavs,
                preferredDifficulty = updatedPrefs.preferredDifficultyEnum,
                shareProgressWithCaregivers = updatedPrefs.shareProgressWithCaregivers
            )
        }
    }

    fun updatePreferredDifficulty(difficulty: GameDifficulty) {
        val state = _uiState.value
        if (!state.isPatientOwner || state.activePatientUid.isBlank()) return
        val updatedPrefs = state.preferences.copy(preferredDifficulty = difficulty.name)
        _uiState.update {
            it.copy(
                preferences = updatedPrefs,
                statusMessage = "Preferred pace set to ${difficulty.label}."
            )
        }
        viewModelScope.launch {
            repository.saveGamePreferences(
                patientUid = state.activePatientUid,
                favouriteGameIds = updatedPrefs.favouriteGameIds,
                preferredDifficulty = difficulty,
                shareProgressWithCaregivers = updatedPrefs.shareProgressWithCaregivers
            )
        }
    }

    fun updateShareProgressWithCaregivers(enabled: Boolean) {
        val state = _uiState.value
        if (!state.isPatientOwner || state.activePatientUid.isBlank()) return
        val updatedPrefs = state.preferences.copy(shareProgressWithCaregivers = enabled)
        _uiState.update {
            it.copy(
                preferences = updatedPrefs,
                statusMessage = if (enabled) {
                    "Caregivers with your approval can now view your game activity."
                } else {
                    "Your game progress is now private to you only."
                }
            )
        }
        viewModelScope.launch {
            repository.saveGamePreferences(
                patientUid = state.activePatientUid,
                favouriteGameIds = updatedPrefs.favouriteGameIds,
                preferredDifficulty = updatedPrefs.preferredDifficultyEnum,
                shareProgressWithCaregivers = enabled
            )
        }
    }

    fun recordGameResult(result: GameResultPayload) {
        val state = _uiState.value
        if (!state.isPatientOwner || state.activePatientUid.isBlank()) return
        if (result.sessionId.isBlank() || !recordedSessionIds.add(result.sessionId)) {
            return // Prevent duplicate save for the same session run
        }

        val now = System.currentTimeMillis()
        val session = GameSession(
            sessionId = result.sessionId,
            patientUid = state.activePatientUid,
            gameId = result.gameId.id,
            gameName = result.gameId.gameName,
            difficulty = result.difficulty.name,
            score = result.score.coerceAtLeast(0),
            maxScore = result.maxScore.coerceAtLeast(1),
            attempts = result.attempts.coerceAtLeast(0),
            durationSeconds = result.durationSeconds.coerceAtLeast(1),
            completionStatus = result.completionStatus.name,
            playedAt = now,
            dateKey = GamesRepository.dateKeyFromMillis(now),
            updatedAt = now
        )

        viewModelScope.launch {
            val saveOutcome = repository.recordGameSession(session)
            val syncedNow = saveOutcome.getOrDefault(false)
            val pending = repository.getPendingOfflineSessions(state.activePatientUid)
            val merged = GamesRepository.mergeCloudAndPendingSessions(cloudSessionsCache, pending)
            _uiState.update { current ->
                current.copy(
                    sessions = merged,
                    progressSummary = GamesRepository.computeProgressSummary(merged),
                    pendingOfflineCount = pending.size,
                    statusMessage = when {
                        result.completionStatus != GameCompletionStatus.COMPLETED -> null
                        syncedNow -> "Progress saved for ${result.gameId.shortTitle}!"
                        else -> "Saved on this device — will sync when online."
                    }
                )
            }
        }
    }

    fun syncPendingOfflineSessions() {
        val state = _uiState.value
        if (!state.isPatientOwner || state.activePatientUid.isBlank()) return
        viewModelScope.launch {
            val synced = repository.flushPendingOfflineSessions(state.activePatientUid)
            val pending = repository.getPendingOfflineSessions(state.activePatientUid)
            val merged = GamesRepository.mergeCloudAndPendingSessions(cloudSessionsCache, pending)
            _uiState.update { current ->
                current.copy(
                    sessions = merged,
                    progressSummary = GamesRepository.computeProgressSummary(merged),
                    pendingOfflineCount = pending.size,
                    statusMessage = if (synced > 0) {
                        "Synced $synced offline game session${if (synced == 1) "" else "s"}."
                    } else {
                        current.statusMessage
                    }
                )
            }
        }
    }
}
