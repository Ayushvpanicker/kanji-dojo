package com.kanjidojo.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class StudyPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): StudyState {
        val raw = prefs.getString(KEY_STATE, null) ?: return StudyState()
        return parseState(raw)
    }

    fun save(state: StudyState) {
        val json = serializeState(state)
        prefs.edit().putString(KEY_STATE, json).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_STATE).apply()
    }

    private fun parseState(raw: String): StudyState {
        return try {
            val root = JSONObject(raw)
            val today = SrsEngine.getTodayDateKey()

            val progressMap = LinkedHashMap<String, CardProgress>()
            val progressObj = root.optJSONObject("progressMap")
            if (progressObj != null) {
                val keys = progressObj.keys()
                while (keys.hasNext()) {
                    val cardId = keys.next()
                    val item = progressObj.optJSONObject(cardId) ?: continue
                    progressMap[cardId] = CardProgress(
                        cardId = item.optString("cardId", cardId),
                        reps = item.optInt("reps", 0),
                        interval = item.optDouble("interval", 0.0),
                        ease = item.optDouble("ease", SrsEngine.DEFAULT_EASE),
                        lapses = item.optInt("lapses", 0),
                        dueAt = item.optLong("dueAt", 0L),
                        lastReviewedAt = item.optLong("lastReviewedAt", 0L),
                        lastRating = SrsRating.fromValue(item.optInt("lastRating", SrsRating.GOOD.value)),
                    )
                }
            }

            val starredIds = LinkedHashSet<String>()
            val starredArr = root.optJSONArray("starredIds")
            if (starredArr != null) {
                for (i in 0 until starredArr.length()) {
                    val id = starredArr.optString(i, "")
                    if (id.isNotEmpty()) starredIds.add(id)
                }
            }

            val selectedChapters = LinkedHashSet<Int>()
            val chaptersArr = root.optJSONArray("selectedChapters")
            if (chaptersArr != null) {
                for (i in 0 until chaptersArr.length()) {
                    val ch = chaptersArr.optInt(i, -1)
                    if (ch in 1..20) selectedChapters.add(ch)
                }
            } else {
                selectedChapters.addAll(1..20)
            }

            val rushHighScores = LinkedHashMap<String, Int>()
            val scoresObj = root.optJSONObject("rushHighScores")
            if (scoresObj != null) {
                val keys = scoresObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    rushHighScores[key] = scoresObj.optInt(key, 0)
                }
            }

            val storedXpDate = root.optString("xpDate", today)
            val dailyXp = if (storedXpDate == today) root.optInt("dailyXp", 0) else 0
            val lastActiveDate = if (root.has("lastActiveDate") && !root.isNull("lastActiveDate")) {
                root.optString("lastActiveDate", "")
                    .takeIf { it.isNotEmpty() }
            } else {
                null
            }

            StudyState(
                progressMap = progressMap,
                starredIds = starredIds,
                dailyXp = dailyXp,
                xpDate = today,
                streak = root.optInt("streak", 0),
                lastActiveDate = lastActiveDate,
                theme = ThemeMode.fromWire(root.optString("theme", ThemeMode.LIGHT.wireValue)),
                levelFilter = LevelFilter.fromWire(root.optString("levelFilter", LevelFilter.ALL.wireValue)),
                selectedChapters = selectedChapters,
                studyFilter = StudyFilter.fromWire(root.optString("studyFilter", StudyFilter.DUE.wireValue)),
                cardDirection = CardDirection.fromWire(root.optString("cardDirection", CardDirection.JP_TO_EN.wireValue)),
                furiganaVisible = root.optBoolean("furiganaVisible", true),
                kanjiFontStyle = KanjiFontStyle.fromWire(root.optString("kanjiFontStyle", KanjiFontStyle.SERIF.wireValue)),
                rushHighScores = rushHighScores,
            )
        } catch (e: JSONException) {
            Log.w(TAG, "Malformed persisted StudyState JSON; resetting to defaults", e)
            StudyState()
        }
    }

    private fun serializeState(state: StudyState): String {
        val root = JSONObject()

        val progressObj = JSONObject()
        for ((cardId, progress) in state.progressMap) {
            val item = JSONObject().apply {
                put("cardId", progress.cardId)
                put("reps", progress.reps)
                put("interval", progress.interval)
                put("ease", progress.ease)
                put("lapses", progress.lapses)
                put("dueAt", progress.dueAt)
                put("lastReviewedAt", progress.lastReviewedAt)
                put("lastRating", progress.lastRating.value)
            }
            progressObj.put(cardId, item)
        }
        root.put("progressMap", progressObj)

        val starredArr = JSONArray()
        for (id in state.starredIds) {
            starredArr.put(id)
        }
        root.put("starredIds", starredArr)

        root.put("dailyXp", state.dailyXp)
        root.put("xpDate", state.xpDate.ifEmpty { SrsEngine.getTodayDateKey() })
        root.put("streak", state.streak)
        if (state.lastActiveDate != null) {
            root.put("lastActiveDate", state.lastActiveDate)
        } else {
            root.put("lastActiveDate", JSONObject.NULL)
        }
        root.put("theme", state.theme.wireValue)
        root.put("levelFilter", state.levelFilter.wireValue)

        val chaptersArr = JSONArray()
        for (ch in state.selectedChapters.sorted()) {
            chaptersArr.put(ch)
        }
        root.put("selectedChapters", chaptersArr)

        root.put("studyFilter", state.studyFilter.wireValue)
        root.put("cardDirection", state.cardDirection.wireValue)
        root.put("furiganaVisible", state.furiganaVisible)
        root.put("kanjiFontStyle", state.kanjiFontStyle.wireValue)

        val scoresObj = JSONObject()
        for ((key, score) in state.rushHighScores) {
            scoresObj.put(key, score)
        }
        root.put("rushHighScores", scoresObj)

        return root.toString()
    }

    companion object {
        private const val TAG = "StudyPreferences"
        const val PREFS_NAME = "kanji-dojo-state-v1"
        private const val KEY_STATE = "state"
    }
}
