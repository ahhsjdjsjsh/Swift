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

    fun loadPoliceDepartment(): List<SavedTurn> = loadTurns("police_department_turns")

    fun savePoliceDepartment(turns: List<SavedTurn>) = saveTurns("police_department_turns", turns)

    fun loadHospital(): List<SavedTurn> = loadTurns("hospital_turns")

    fun saveHospital(turns: List<SavedTurn>) = saveTurns("hospital_turns", turns)

    fun loadNewsNetwork(): List<SavedTurn> = loadTurns("news_network_turns")

    fun saveNewsNetwork(turns: List<SavedTurn>) = saveTurns("news_network_turns", turns)

    fun loadGovernment(): List<SavedTurn> = loadTurns("government_turns")

    fun saveGovernment(turns: List<SavedTurn>) = saveTurns("government_turns", turns)

    fun loadSIS(): List<SavedTurn> = loadTurns("sis_turns")

    fun saveSIS(turns: List<SavedTurn>) = saveTurns("sis_turns", turns)

    fun loadMilitaryUnit(): List<SavedTurn> = loadTurns("military_unit_turns")

    fun saveMilitaryUnit(turns: List<SavedTurn>) = saveTurns("military_unit_turns", turns)

    fun loadAdmin(): List<SavedTurn> = loadTurns("admin_turns")

    fun saveAdmin(turns: List<SavedTurn>) = saveTurns("admin_turns", turns)

    private fun loadTurns(key: String): List<SavedTurn> = runCatching {
        val array = JSONArray(prefs.getString(key, "[]"))
        (0 until array.length()).mapNotNull { i ->
            val turn = array.optJSONObject(i) ?: return@mapNotNull null
            SavedTurn(turn.optString("question"), turn.optString("answer"))
        }
    }.getOrDefault(emptyList())

    private fun saveTurns(key: String, turns: List<SavedTurn>) {
        val array = JSONArray()
        turns.forEach { turn -> array.put(JSONObject().put("question", turn.question).put("answer", turn.answer)) }
        prefs.edit().putString(key, array.toString()).apply()
    }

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
