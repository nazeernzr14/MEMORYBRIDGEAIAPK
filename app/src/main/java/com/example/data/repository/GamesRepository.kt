package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.DailyGameActivityPoint
import com.example.data.model.GameCompletionStatus
import com.example.data.model.GameDifficulty
import com.example.data.model.GameId
import com.example.data.model.GamePlayCount
import com.example.data.model.GamePreferences
import com.example.data.model.GameProgressSummary
import com.example.data.model.GameSession
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class GamesRepository(context: Context) {

    private val appContext = context.applicationContext
    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    private val localQueue = GameSessionLocalQueue(appContext)

    fun getPendingOfflineSessions(patientUid: String): List<GameSession> =
        localQueue.getPendingForPatient(patientUid)

    fun observeGamePreferences(patientUid: String): Flow<GamePreferences> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(GamePreferences())
            close()
            return@callbackFlow
        }
        val listener = firestore.collection(COLLECTION_GAME_PREFERENCES)
            .document(patientUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "observeGamePreferences error: ${error.code}")
                    trySend(GamePreferences(patientUid = patientUid))
                    return@addSnapshotListener
                }
                val prefs = snapshot?.toObject(GamePreferences::class.java)
                    ?.copy(patientUid = patientUid)
                    ?: GamePreferences(patientUid = patientUid)
                trySend(prefs)
            }
        awaitClose { listener.remove() }
    }

    data class SessionsStreamUpdate(
        val sessions: List<GameSession>,
        val permissionRestricted: Boolean = false,
        val errorMessage: String? = null
    )

    fun observeGameSessions(patientUid: String): Flow<SessionsStreamUpdate> = callbackFlow {
        if (patientUid.isBlank()) {
            trySend(SessionsStreamUpdate(emptyList()))
            close()
            return@callbackFlow
        }
        val listener = firestore.collection(COLLECTION_GAME_SESSIONS)
            .whereEqualTo("patientUid", patientUid)
            .limit(250)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val isPermissionDenied =
                        error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    Log.w(TAG, "observeGameSessions error: ${error.code} - ${error.message}")
                    trySend(
                        SessionsStreamUpdate(
                            sessions = emptyList(),
                            permissionRestricted = isPermissionDenied,
                            errorMessage = if (isPermissionDenied) null else error.message
                        )
                    )
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(GameSession::class.java)?.copy(sessionId = doc.id)
                    }
                    ?.sortedByDescending { it.playedAt }
                    ?: emptyList()
                trySend(SessionsStreamUpdate(sessions = list))
            }
        awaitClose { listener.remove() }
    }

    /**
     * Records a completed or stopped game session using its unique sessionId as the document ID
     * (idempotent: prevents duplicates). Falls back to local offline queue if disconnected.
     */
    suspend fun recordGameSession(session: GameSession): Result<Boolean> {
        val now = System.currentTimeMillis()
        val normalized = session.copy(
            playedAt = if (session.playedAt > 0L) session.playedAt else now,
            dateKey = session.dateKey.ifBlank { dateKeyFromMillis(if (session.playedAt > 0L) session.playedAt else now) },
            updatedAt = now,
            score = session.score.coerceIn(0, 100000),
            maxScore = session.maxScore.coerceIn(1, 100000),
            attempts = session.attempts.coerceIn(0, 10000),
            durationSeconds = session.durationSeconds.coerceIn(0, 86400)
        )
        // Always stage locally first so offline play is never lost
        localQueue.enqueue(normalized)

        return try {
            val payload = hashMapOf(
                "sessionId" to normalized.sessionId,
                "patientUid" to normalized.patientUid,
                "gameId" to normalized.gameId,
                "gameName" to normalized.gameName.take(80),
                "difficulty" to normalized.difficulty,
                "score" to normalized.score,
                "maxScore" to normalized.maxScore,
                "attempts" to normalized.attempts,
                "durationSeconds" to normalized.durationSeconds,
                "completionStatus" to normalized.completionStatus,
                "playedAt" to normalized.playedAt,
                "dateKey" to normalized.dateKey,
                "updatedAt" to normalized.updatedAt
            )
            firestore.collection(COLLECTION_GAME_SESSIONS)
                .document(normalized.sessionId)
                .set(payload)
                .await()
            localQueue.remove(normalized.sessionId)
            Result.success(true)
        } catch (e: Exception) {
            Log.w(TAG, "Queued game session offline (${normalized.sessionId}): ${e.message}")
            // Return success(false) meaning saved locally and queued for sync
            Result.success(false)
        }
    }

    suspend fun flushPendingOfflineSessions(patientUid: String): Int {
        if (patientUid.isBlank()) return 0
        val pending = localQueue.getPendingForPatient(patientUid)
        var syncedCount = 0
        for (session in pending) {
            try {
                val payload = hashMapOf(
                    "sessionId" to session.sessionId,
                    "patientUid" to session.patientUid,
                    "gameId" to session.gameId,
                    "gameName" to session.gameName.take(80),
                    "difficulty" to session.difficulty,
                    "score" to session.score,
                    "maxScore" to session.maxScore,
                    "attempts" to session.attempts,
                    "durationSeconds" to session.durationSeconds,
                    "completionStatus" to session.completionStatus,
                    "playedAt" to session.playedAt,
                    "dateKey" to session.dateKey,
                    "updatedAt" to System.currentTimeMillis()
                )
                firestore.collection(COLLECTION_GAME_SESSIONS)
                    .document(session.sessionId)
                    .set(payload)
                    .await()
                localQueue.remove(session.sessionId)
                syncedCount++
            } catch (e: Exception) {
                Log.w(TAG, "Deferred offline session ${session.sessionId}: ${e.message}")
                break
            }
        }
        return syncedCount
    }

    suspend fun saveGamePreferences(
        patientUid: String,
        favouriteGameIds: List<String>,
        preferredDifficulty: GameDifficulty,
        shareProgressWithCaregivers: Boolean
    ): Result<Unit> {
        if (patientUid.isBlank()) return Result.failure(IllegalArgumentException("Missing patient UID"))
        val validFavourites = favouriteGameIds
            .distinct()
            .filter { GameId.fromId(it) != null }
            .take(10)
        return try {
            val payload = hashMapOf(
                "patientUid" to patientUid,
                "favouriteGameIds" to validFavourites,
                "preferredDifficulty" to preferredDifficulty.name,
                "shareProgressWithCaregivers" to shareProgressWithCaregivers,
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection(COLLECTION_GAME_PREFERENCES)
                .document(patientUid)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveGamePreferences failed", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "GamesRepository"
        const val COLLECTION_GAMES = "games"
        const val COLLECTION_GAME_SESSIONS = "gameSessions"
        const val COLLECTION_GAME_PREFERENCES = "gamePreferences"

        fun dateKeyFromMillis(millis: Long): String {
            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return formatter.format(Date(millis))
        }

        fun shortDayFromMillis(millis: Long): String {
            val formatter = SimpleDateFormat("EEE", Locale.US)
            return formatter.format(Date(millis))
        }

        fun mergeCloudAndPendingSessions(
            cloudSessions: List<GameSession>,
            pendingSessions: List<GameSession>
        ): List<GameSession> {
            val byId = LinkedHashMap<String, GameSession>()
            cloudSessions.forEach { byId[it.sessionId] = it }
            pendingSessions.forEach { pending ->
                if (!byId.containsKey(pending.sessionId)) {
                    byId[pending.sessionId] = pending
                }
            }
            return byId.values.sortedByDescending { it.playedAt }
        }

        fun computeProgressSummary(
            sessions: List<GameSession>,
            nowMillis: Long = System.currentTimeMillis()
        ): GameProgressSummary {
            val todayKey = dateKeyFromMillis(nowMillis)

            val last7Days = buildList {
                for (offset in 6 downTo 0) {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = nowMillis
                        add(Calendar.DAY_OF_YEAR, -offset)
                    }
                    val millis = cal.timeInMillis
                    add(dateKeyFromMillis(millis) to shortDayFromMillis(millis))
                }
            }
            val last7Keys = last7Days.map { it.first }.toSet()

            val todaySessions = sessions.filter { it.dateKey == todayKey }
            val weeklySessions = sessions.filter { it.dateKey in last7Keys }

            val sevenDayActivity = last7Days.map { (key, dayLabel) ->
                val dayItems = sessions.filter { it.dateKey == key }
                DailyGameActivityPoint(
                    dateKey = key,
                    shortDayLabel = dayLabel,
                    sessionsCount = dayItems.size,
                    completedCount = dayItems.count { it.statusEnum == GameCompletionStatus.COMPLETED }
                )
            }

            val mostPlayed = sessions
                .mapNotNull { session -> session.gameEnum?.let { it to session } }
                .groupBy { it.first }
                .map { (gameId, entries) ->
                    GamePlayCount(
                        gameId = gameId,
                        plays = entries.size,
                        bestScore = entries.maxOfOrNull { it.second.score } ?: 0
                    )
                }
                .sortedWith(compareByDescending<GamePlayCount> { it.plays }.thenByDescending { it.bestScore })

            val difficultyCounts = GameDifficulty.entries.associateWith { diff ->
                sessions.count { it.difficultyEnum == diff }
            }

            val recentlyPlayed = sessions
                .sortedByDescending { it.playedAt }
                .mapNotNull { it.gameEnum }
                .distinct()
                .take(5)

            val totalDurationSeconds = sessions.sumOf { it.durationSeconds.coerceAtLeast(0) }
            val dailyChallengeDone = todaySessions.any {
                it.gameId == GameId.DAILY_BRAIN_CHALLENGE.id &&
                    it.statusEnum == GameCompletionStatus.COMPLETED
            }

            return GameProgressSummary(
                todayDateKey = todayKey,
                dailySessionsCount = todaySessions.size,
                dailyCompletedCount = todaySessions.count { it.statusEnum == GameCompletionStatus.COMPLETED },
                dailyChallengeCompletedToday = dailyChallengeDone,
                weeklySessionsCount = weeklySessions.size,
                weeklyCompletedCount = weeklySessions.count { it.statusEnum == GameCompletionStatus.COMPLETED },
                totalGamesPlayed = sessions.size,
                totalGamesCompleted = sessions.count { it.statusEnum == GameCompletionStatus.COMPLETED },
                totalMinutesPlayed = (totalDurationSeconds + 59) / 60,
                activeDaysThisWeek = sevenDayActivity.count { it.sessionsCount > 0 },
                sevenDayActivity = sevenDayActivity,
                mostPlayedGames = mostPlayed,
                difficultyCounts = difficultyCounts,
                recentlyPlayedGameIds = recentlyPlayed
            )
        }
    }
}
