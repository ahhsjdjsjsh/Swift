package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedTurn(val question: String, val answer: String)
data class SavedConversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val turns: List<SavedTurn>
)

class ConversationHistoryRepository(context: Context) {
    private val prefs = context.getSharedPreferences("swiftask_conversations", Context.MODE_PRIVATE)

    fun load(): List<SavedConversation> = runCatching {
        val array = JSONArray(prefs.getString("items", "[]"))
        (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val turnsJson = item.optJSONArray("turns") ?: JSONArray()
            val turns = (0 until turnsJson.length()).mapNotNull { j ->
                val turn = turnsJson.optJSONObject(j) ?: return@mapNotNull null
                SavedTurn(turn.optString("question"), turn.optString("answer"))
            }
            SavedConversation(item.optString("id"), item.optString("title"),
                item.optLong("updatedAt"), turns)
        }.sortedByDescending { it.updatedAt }
    }.getOrDefault(emptyList())

    fun save(items: List<SavedConversation>) {
        val array = JSONArray()
        items.forEach { conversation ->
            val turns = JSONArray()
            conversation.turns.forEach { turn ->
                turns.put(JSONObject().put("question", turn.question).put("answer", turn.answer))
            }
            array.put(JSONObject().put("id", conversation.id).put("title", conversation.title)
                .put("updatedAt", conversation.updatedAt).put("turns", turns))
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
}
