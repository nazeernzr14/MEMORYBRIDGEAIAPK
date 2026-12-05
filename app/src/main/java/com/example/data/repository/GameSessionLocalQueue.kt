package com.example.data.repository

import android.content.Context
import com.example.data.model.GameCompletionStatus
import com.example.data.model.GameDifficulty
import com.example.data.model.GameSession
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local SharedPreferences queue for offline-capable game session sync.
 * Deduplicates by sessionId so re-flushing never creates duplicate Firestore documents.
 */
class GameSessionLocalQueue(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun enqueue(session: GameSession) {
        if (session.sessionId.isBlank() || session.patientUid.isBlank()) return
        val existing = getAll().filterNot { it.sessionId == session.sessionId }.toMutableList()
        existing.add(session)
        // Keep queue bounded cleanly to most recent 50 sessions
        val trimmed = if (existing.size > MAX_QUEUE_SIZE) {
            existing.sortedByDescending { it.playedAt }.take(MAX_QUEUE_SIZE)
        } else {
            existing
        }
        saveAll(trimmed)
    }

    @Synchronized
    fun getPendingForPatient(patientUid: String): List<GameSession> {
        if (patientUid.isBlank()) return emptyList()
        return getAll()
            .filter { it.patientUid == patientUid }
            .sortedBy { it.playedAt }
    }

    @Synchronized
    fun remove(sessionId: String) {
        if (sessionId.isBlank()) return
        val remaining = getAll().filterNot { it.sessionId == sessionId }
        saveAll(remaining)
    }

    @Synchronized
    fun getAll(): List<GameSession> {
        val raw = prefs.getString(KEY_PENDING_SESSIONS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val sessionId = obj.optString("sessionId", "")
                    val patientUid = obj.optString("patientUid", "")
                    val gameId = obj.optString("gameId", "")
                    if (sessionId.isBlank() || patientUid.isBlank() || gameId.isBlank()) continue
                    add(
                        GameSession(
                            sessionId = sessionId,
                            patientUid = patientUid,
                            gameId = gameId,
                            gameName = obj.optString("gameName", ""),
                            difficulty = GameDifficulty.fromWire(obj.optString("difficulty")).name,
                            score = obj.optInt("score", 0),
                            maxScore = obj.optInt("maxScore", 100),
                            attempts = obj.optInt("attempts", 0),
                            durationSeconds = obj.optInt("durationSeconds", 0),
                            completionStatus = GameCompletionStatus.fromWire(
                                obj.optString("completionStatus")
                            ).name,
                            playedAt = obj.optLong("playedAt", 0L),
                            dateKey = obj.optString("dateKey", ""),
                            updatedAt = obj.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAll(sessions: List<GameSession>) {
        val array = JSONArray()
        sessions.forEach { s ->
            val obj = JSONObject()
                .put("sessionId", s.sessionId)
                .put("patientUid", s.patientUid)
                .put("gameId", s.gameId)
                .put("gameName", s.gameName)
                .put("difficulty", s.difficulty)
                .put("score", s.score)
                .put("maxScore", s.maxScore)
                .put("attempts", s.attempts)
                .put("durationSeconds", s.durationSeconds)
                .put("completionStatus", s.completionStatus)
                .put("playedAt", s.playedAt)
                .put("dateKey", s.dateKey)
                .put("updatedAt", s.updatedAt)
            array.put(obj)
        }
        prefs.edit().putString(KEY_PENDING_SESSIONS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "memorybridge_games_offline_queue"
        private const val KEY_PENDING_SESSIONS = "pending_sessions_json"
        private const val MAX_QUEUE_SIZE = 50
    }
}
