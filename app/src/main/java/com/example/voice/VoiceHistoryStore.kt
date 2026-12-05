package com.example.voice

import android.content.Context
import com.example.data.model.VoiceHistoryEntry
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only Voice Command History store scoped per patient UID.
 * Persists entries ONLY when the patient explicitly enables history saving,
 * and allows deleting individual entries or clearing all history anytime.
 */
class VoiceHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "memorybridge_voice_history",
        Context.MODE_PRIVATE
    )

    private fun keyFor(patientUid: String): String = "voice_history_$patientUid"

    fun loadHistory(patientUid: String): List<VoiceHistoryEntry> {
        if (patientUid.isBlank()) return emptyList()
        val raw = prefs.getString(keyFor(patientUid), null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        VoiceHistoryEntry(
                            id = obj.optString("id"),
                            spokenQuery = obj.optString("spokenQuery"),
                            assistantResponse = obj.optString("assistantResponse"),
                            wasAiGenerated = obj.optBoolean("wasAiGenerated", false),
                            timestampMillis = obj.optLong("timestampMillis", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.timestampMillis }
        }.getOrDefault(emptyList())
    }

    fun appendEntry(
        patientUid: String,
        entry: VoiceHistoryEntry,
        maxEntries: Int = 50
    ): List<VoiceHistoryEntry> {
        if (patientUid.isBlank()) return emptyList()
        val updated = (listOf(entry) + loadHistory(patientUid)).take(maxEntries)
        saveList(patientUid, updated)
        return updated
    }

    fun deleteEntry(patientUid: String, entryId: String): List<VoiceHistoryEntry> {
        if (patientUid.isBlank()) return emptyList()
        val updated = loadHistory(patientUid).filterNot { it.id == entryId }
        saveList(patientUid, updated)
        return updated
    }

    fun clearHistory(patientUid: String) {
        if (patientUid.isBlank()) return
        prefs.edit().remove(keyFor(patientUid)).apply()
    }

    private fun saveList(patientUid: String, entries: List<VoiceHistoryEntry>) {
        val array = JSONArray()
        entries.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("spokenQuery", item.spokenQuery)
                    put("assistantResponse", item.assistantResponse)
                    put("wasAiGenerated", item.wasAiGenerated)
                    put("timestampMillis", item.timestampMillis)
                }
            )
        }
        prefs.edit().putString(keyFor(patientUid), array.toString()).apply()
    }
}
