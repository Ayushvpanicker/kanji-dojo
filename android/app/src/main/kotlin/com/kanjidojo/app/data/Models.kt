package com.kanjidojo.app.data

import androidx.compose.runtime.Immutable

enum class JlptLevel(val wireValue: String, val label: String) {
    N3("n3", "N3"),
    N4("n4", "N4");

    companion object {
        fun fromWire(value: String): JlptLevel = when (value.lowercase()) {
            "n4" -> N4
            else -> N3
        }
    }
}

enum class LevelFilter(val wireValue: String, val label: String) {
    ALL("all", "All"),
    N3("n3", "N3"),
    N4("n4", "N4");

    companion object {
        fun fromWire(value: String): LevelFilter = when (value.lowercase()) {
            "n3" -> N3
            "n4" -> N4
            else -> ALL
        }
    }
}

enum class StudyFilter(val wireValue: String, val label: String) {
    DUE("due", "Due"),
    ALL("all", "All"),
    STARRED("starred", "Starred"),
    UNSEEN("unseen", "Unseen");

    companion object {
        fun fromWire(value: String): StudyFilter = when (value.lowercase()) {
            "all" -> ALL
            "starred" -> STARRED
            "unseen" -> UNSEEN
            else -> DUE
        }
    }
}

enum class CardDirection(val wireValue: String, val label: String) {
    JP_TO_EN("jp-to-en", "JP -> EN"),
    EN_TO_JP("en-to-jp", "EN -> JP");

    companion object {
        fun fromWire(value: String): CardDirection = when (value.lowercase()) {
            "en-to-jp" -> EN_TO_JP
            else -> JP_TO_EN
        }
    }
}

enum class KanjiFontStyle(val wireValue: String, val label: String, val jpLabel: String) {
    SERIF("serif", "Mincho", "明朝"),
    BRUSH("brush", "Brush", "筆"),
    MARU("maru", "Maru", "丸");

    companion object {
        fun fromWire(value: String): KanjiFontStyle = when (value.lowercase()) {
            "brush" -> BRUSH
            "maru" -> MARU
            else -> SERIF
        }
    }
}

enum class StudyMode(val label: String, val shortLabel: String) {
    FLASHCARDS("Flashcards", "Cards"),
    CLOZE("Sentence Forge", "Forge"),
    RUSH("Kanji Rush", "Rush"),
    DOJO("Dojo", "Dojo"),
    BROWSER("Vocab Deck", "Deck"),
}

enum class DojoSubTab(val label: String) {
    DRAW("Draw"),
    TWINS("Twins"),
    READ("Read"),
}

enum class ThemeMode(val wireValue: String) {
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromWire(value: String): ThemeMode = when (value.lowercase()) {
            "dark" -> DARK
            else -> LIGHT
        }
    }
}

enum class ThemePreference(val wireValue: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromWire(value: String): ThemePreference = when (value.lowercase()) {
            "system" -> SYSTEM
            "dark" -> DARK
            else -> LIGHT
        }
    }
}

enum class SrsRating(val value: Int, val label: String, val stampKanji: String) {
    AGAIN(1, "Again", "再"),
    HARD(2, "Hard", "難"),
    GOOD(3, "Good", "良"),
    EASY(4, "Easy", "優");

    companion object {
        fun fromValue(value: Int): SrsRating = entries.firstOrNull { it.value == value } ?: GOOD
    }
}

enum class MasteryStatus {
    NEW,
    LEARNING,
    MASTERED,
}

enum class MascotMood {
    IDLE,
    THINKING,
    HAPPY,
    ENCOURAGE,
    CELEBRATE,
}

@Immutable
data class MascotMessage(
    val jp: String,
    val en: String,
)

@Immutable
data class VocabCard(
    val id: String,
    val word: String,
    val reading: String,
    val romaji: String,
    val meaning: String,
    val sentence: String,
    val level: JlptLevel,
    val chapterNo: Int,
    val chapterTitle: String,
    val chapterTitleEn: String,
    val kanjiChars: List<String>,
    val primaryKanji: String,
)

@Immutable
data class KanjiEntry(
    val kanji: String,
    val level: JlptLevel,
    val chapterNo: Int,
    val chapterTitle: String,
    val chapterTitleEn: String,
    val sec: String? = null,
    val kun: List<String>,
    val on: List<String>,
    val meaning: String,
    val vocabIds: List<String>,
)

@Immutable
data class ChapterInfo(
    val level: JlptLevel,
    val no: Int,
    val title: String,
    val titleReading: String,
    val titleEn: String,
    val kanjiChars: List<String>,
    val vocabCount: Int,
)

@Immutable
data class StrokeSegment(
    val path: String,
    val startX: Float,
    val startY: Float,
    val midX: Float,
    val midY: Float,
    val endX: Float,
    val endY: Float,
)

@Immutable
data class SimilarGroup(
    val kanji: List<String>,
    val meanings: String,
    val diff: String,
)

@Immutable
data class ReadingPassage(
    val chapterNo: Int,
    val kanji: List<String>,
    val japanese: String,
    val english: String,
)

@Immutable
data class DojoRank(
    val titleJp: String,
    val titleEn: String,
    val minScore: Int,
    val nextMinScore: Int?,
)

@Immutable
data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
)

@Immutable
data class CardProgress(
    val cardId: String,
    val reps: Int,
    val interval: Double,
    val ease: Double,
    val lapses: Int,
    val dueAt: Long,
    val lastReviewedAt: Long,
    val lastRating: SrsRating,
)

@Immutable
data class StudyState(
    val progressMap: Map<String, CardProgress> = emptyMap(),
    val starredIds: Set<String> = emptySet(),
    val dailyXp: Int = 0,
    val xpDate: String = "",
    val streak: Int = 0,
    val lastActiveDate: String? = null,
    val theme: ThemeMode = ThemeMode.LIGHT,
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val levelFilter: LevelFilter = LevelFilter.ALL,
    val selectedChapters: Set<Int> = (1..20).toSet(),
    val studyFilter: StudyFilter = StudyFilter.DUE,
    val cardDirection: CardDirection = CardDirection.JP_TO_EN,
    val furiganaVisible: Boolean = true,
    val kanjiFontStyle: KanjiFontStyle = KanjiFontStyle.SERIF,
    val rushHighScores: Map<String, Int> = emptyMap(),
    val dailyGoal: Int = 20,
    val reviewedToday: Int = 0,
    val lastReviewDate: String? = null,
    val dailyHistory: Map<String, Int> = emptyMap(),
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val hapticsEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    val totalReviewsAllTime: Int = 0,
)
