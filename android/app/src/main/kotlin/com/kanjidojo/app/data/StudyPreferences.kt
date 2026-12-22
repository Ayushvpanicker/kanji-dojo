package com.kanjidojo.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException

class StudyPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): StudyState {
        val raw = prefs.getString(KEY_STATE, null) ?: return StudyState()
        return parseState(raw) ?: StudyState()
    }

    fun save(state: StudyState) {
        val json = exportToJson(state)
        prefs.edit().putString(KEY_STATE, json).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_STATE).apply()
    }

    companion object {
        private const val TAG = "StudyPreferences"
        const val PREFS_NAME = "kanji-dojo-state-v1"
        private const val KEY_STATE = "state"
        private const val HISTORY_DAYS = 7L

        fun exportToJson(state: StudyState): String = serializeState(state)

        fun importFromJson(jsonText: String): StudyState? {
            if (jsonText.isBlank()) return null
            return parseState(jsonText, requireKnownSchema = true)
        }

        fun recordDailyReview(
            state: StudyState,
            nowMillis: Long = System.currentTimeMillis(),
        ): StudyState {
            val today = SrsEngine.getTodayDateKey(nowMillis)
            val nextReviewedToday = if (state.lastReviewDate == today) {
                state.reviewedToday + 1
            } else {
                1
            }
            val updatedHistory = pruneHistory(
                history = state.dailyHistory + (today to nextReviewedToday),
                todayKey = today,
            )
            return state.copy(
                reviewedToday = nextReviewedToday,
                lastReviewDate = today,
                dailyHistory = updatedHistory,
                totalReviewsAllTime = state.totalReviewsAllTime + 1,
            )
        }

        fun computeDojoRank(masteredCount: Int, totalReviews: Int): DojoRank {
            val score = (masteredCount.coerceAtLeast(0) * 10) + totalReviews.coerceAtLeast(0)
            return when {
                score >= 600 -> DojoRank("名人", "Meijin", 600, null)
                score >= 350 -> DojoRank("達人", "Tatsujin", 350, 600)
                score >= 180 -> DojoRank("師範", "Shihan", 180, 350)
                score >= 75 -> DojoRank("二段", "Nidan", 75, 180)
                score >= 20 -> DojoRank("初段", "Shodan", 20, 75)
                else -> DojoRank("見習い", "Apprentice", 0, 20)
            }
        }

        fun evaluateAchievements(
            state: StudyState,
            masteredCount: Int,
            bestRushScore: Int,
        ): List<Achievement> = listOf(
            Achievement(
                id = "first_review",
                title = "First Step",
                description = "Complete your first review",
                unlocked = state.totalReviewsAllTime >= 1 || state.progressMap.isNotEmpty(),
            ),
            Achievement(
                id = "streak_3",
                title = "3-Day Flame",
                description = "Reach a 3-day study streak",
                unlocked = state.streak >= 3,
            ),
            Achievement(
                id = "reviews_50",
                title = "Dedicated Scholar",
                description = "Log 50 total reviews",
                unlocked = state.totalReviewsAllTime >= 50,
            ),
            Achievement(
                id = "rush_ace",
                title = "Rush Ace",
                description = "Score 100+ in Kanji Rush",
                unlocked = bestRushScore >= 100,
            ),
            Achievement(
                id = "master_10",
                title = "Ten Seals",
                description = "Master 10 vocabulary cards",
                unlocked = masteredCount >= 10,
            ),
            Achievement(
                id = "master_50",
                title = "Master Fifty",
                description = "Master 50 vocabulary cards",
                unlocked = masteredCount >= 50,
            ),
        )

        private fun pruneHistory(
            history: Map<String, Int>,
            todayKey: String,
        ): Map<String, Int> {
            val cutoffDate = try {
                LocalDate.parse(todayKey).minusDays(HISTORY_DAYS - 1L)
            } catch (e: DateTimeParseException) {
                Log.w(TAG, "Invalid date key for history pruning: $todayKey", e)
                return history.entries
                    .sortedByDescending { it.key }
                    .take(HISTORY_DAYS.toInt())
                    .associate { it.key to it.value }
            }
            val result = LinkedHashMap<String, Int>()
            history.entries
                .sortedBy { it.key }
                .forEach { (dateKey, count) ->
                    val parsed = try {
                        LocalDate.parse(dateKey)
                    } catch (e: DateTimeParseException) {
                        Log.w(TAG, "Skipping invalid history date key: $dateKey", e)
                        null
                    }
                    if (parsed != null && !parsed.isBefore(cutoffDate) && count >= 0) {
                        result[dateKey] = count
                    }
                }
            return result
        }

        private fun parseState(
            raw: String,
            requireKnownSchema: Boolean = false,
        ): StudyState? {
            return try {
                val root = JSONObject(raw)
                if (requireKnownSchema) {
                    val hasKnownKey = root.has("progressMap") ||
                        root.has("starredIds") ||
                        root.has("dailyXp") ||
                        root.has("dailyGoal") ||
                        root.has("themePreference") ||
                        root.has("selectedChapters")
                    if (!hasKnownKey) {
                        Log.w(TAG, "Imported JSON does not match StudyState schema")
                        return null
                    }
                }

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

                val dailyHistory = LinkedHashMap<String, Int>()
                val historyObj = root.optJSONObject("dailyHistory")
                if (historyObj != null) {
                    val keys = historyObj.keys()
                    while (keys.hasNext()) {
                        val dateKey = keys.next()
                        val count = historyObj.optInt(dateKey, 0)
                        if (count >= 0) dailyHistory[dateKey] = count
                    }
                }

                val storedXpDate = root.optString("xpDate", today)
                val dailyXp = if (storedXpDate == today) root.optInt("dailyXp", 0) else 0
                val lastActiveDate = if (root.has("lastActiveDate") && !root.isNull("lastActiveDate")) {
                    root.optString("lastActiveDate", "").takeIf { it.isNotEmpty() }
                } else {
                    null
                }
                val lastReviewDate = if (root.has("lastReviewDate") && !root.isNull("lastReviewDate")) {
                    root.optString("lastReviewDate", "").takeIf { it.isNotEmpty() }
                } else {
                    null
                }
                val reviewedToday = if (lastReviewDate == today) root.optInt("reviewedToday", 0).coerceAtLeast(0) else 0

                val legacyTheme = ThemeMode.fromWire(root.optString("theme", ThemeMode.LIGHT.wireValue))
                val themePref = if (root.has("themePreference") && !root.isNull("themePreference")) {
                    ThemePreference.fromWire(root.optString("themePreference", legacyTheme.wireValue))
                } else {
                    if (legacyTheme == ThemeMode.DARK) ThemePreference.DARK else ThemePreference.LIGHT
                }

                StudyState(
                    progressMap = progressMap,
                    starredIds = starredIds,
                    dailyXp = dailyXp,
                    xpDate = today,
                    streak = root.optInt("streak", 0).coerceAtLeast(0),
                    lastActiveDate = lastActiveDate,
                    theme = legacyTheme,
                    themePreference = themePref,
                    levelFilter = LevelFilter.fromWire(root.optString("levelFilter", LevelFilter.ALL.wireValue)),
                    selectedChapters = selectedChapters,
                    studyFilter = StudyFilter.fromWire(root.optString("studyFilter", StudyFilter.DUE.wireValue)),
                    cardDirection = CardDirection.fromWire(root.optString("cardDirection", CardDirection.JP_TO_EN.wireValue)),
                    furiganaVisible = root.optBoolean("furiganaVisible", true),
                    kanjiFontStyle = KanjiFontStyle.fromWire(root.optString("kanjiFontStyle", KanjiFontStyle.SERIF.wireValue)),
                    rushHighScores = rushHighScores,
                    dailyGoal = root.optInt("dailyGoal", 20).coerceIn(5, 200),
                    reviewedToday = reviewedToday,
                    lastReviewDate = lastReviewDate,
                    dailyHistory = pruneHistory(dailyHistory, today),
                    remindersEnabled = root.optBoolean("remindersEnabled", false),
                    reminderHour = root.optInt("reminderHour", 20).coerceIn(0, 23),
                    reminderMinute = root.optInt("reminderMinute", 0).coerceIn(0, 59),
                    hapticsEnabled = root.optBoolean("hapticsEnabled", true),
                    keepScreenOn = root.optBoolean("keepScreenOn", false),
                    ttsSpeed = root.optDouble("ttsSpeed", 1.0).toFloat().coerceIn(0.5f, 1.5f),
                    totalReviewsAllTime = root.optInt("totalReviewsAllTime", 0).coerceAtLeast(0),
                )
            } catch (e: JSONException) {
                Log.w(TAG, "Malformed persisted StudyState JSON", e)
                null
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
            root.put("themePreference", state.themePreference.wireValue)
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

            root.put("dailyGoal", state.dailyGoal)
            root.put("reviewedToday", state.reviewedToday)
            if (state.lastReviewDate != null) {
                root.put("lastReviewDate", state.lastReviewDate)
            } else {
                root.put("lastReviewDate", JSONObject.NULL)
            }

            val historyObj = JSONObject()
            for ((dateKey, count) in state.dailyHistory) {
                historyObj.put(dateKey, count)
            }
            root.put("dailyHistory", historyObj)

            root.put("remindersEnabled", state.remindersEnabled)
            root.put("reminderHour", state.reminderHour)
            root.put("reminderMinute", state.reminderMinute)
            root.put("hapticsEnabled", state.hapticsEnabled)
            root.put("keepScreenOn", state.keepScreenOn)
            root.put("ttsSpeed", state.ttsSpeed.toDouble())
            root.put("totalReviewsAllTime", state.totalReviewsAllTime)

            return root.toString()
        }
    }
}
