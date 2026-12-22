package com.kanjidojo.app.data

import android.content.res.AssetManager
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

class KanjiRepository(
    val chapters: Map<JlptLevel, List<ChapterInfo>>,
    val kanjiList: List<KanjiEntry>,
    val vocabCards: List<VocabCard>,
    val strokes: Map<String, List<StrokeSegment>>,
    val similarGroups: List<SimilarGroup> = emptyList(),
    val readingPassages: List<ReadingPassage> = emptyList(),
) {
    val vocabById: Map<String, VocabCard> = vocabCards.associateBy { it.id }

    private val kanjiEntriesByChar: Map<String, List<KanjiEntry>> = kanjiList.groupBy { it.kanji }

    fun getKanjiEntry(char: String, preferredLevel: JlptLevel? = null): KanjiEntry? {
        val matches = kanjiEntriesByChar[char].orEmpty()
        if (matches.isEmpty()) return null
        if (preferredLevel != null) {
            matches.firstOrNull { it.level == preferredLevel }?.let { return it }
        }
        return matches.first()
    }

    fun getVocabForKanji(char: String, levelFilter: LevelFilter = LevelFilter.ALL): List<VocabCard> {
        val filtered = vocabCards.filter { card ->
            val levelMatches = when (levelFilter) {
                LevelFilter.ALL -> true
                LevelFilter.N3 -> card.level == JlptLevel.N3
                LevelFilter.N4 -> card.level == JlptLevel.N4
            }
            levelMatches && (card.primaryKanji == char || char in card.kanjiChars)
        }
        if (levelFilter != LevelFilter.ALL) return filtered

        val seen = HashSet<String>()
        return filtered.filter { card -> seen.add("${card.word}|${card.reading}") }
    }

    fun getStrokesForKanji(char: String): List<StrokeSegment> = strokes[char].orEmpty()

    fun getChaptersForLevel(level: LevelFilter): List<ChapterInfo> = when (level) {
        LevelFilter.N3 -> chapters[JlptLevel.N3].orEmpty()
        LevelFilter.N4 -> chapters[JlptLevel.N4].orEmpty()
        LevelFilter.ALL -> chapters[JlptLevel.N4].orEmpty() + chapters[JlptLevel.N3].orEmpty()
    }

    fun getVocabForSelection(
        level: LevelFilter,
        selectedChapters: Set<Int>,
        deduplicateCrossLevel: Boolean = true,
    ): List<VocabCard> {
        if (selectedChapters.isEmpty()) return emptyList()
        val filtered = vocabCards.filter { card ->
            val levelMatches = when (level) {
                LevelFilter.ALL -> true
                LevelFilter.N3 -> card.level == JlptLevel.N3
                LevelFilter.N4 -> card.level == JlptLevel.N4
            }
            levelMatches && card.chapterNo in selectedChapters
        }
        if (level != LevelFilter.ALL || !deduplicateCrossLevel) {
            return filtered
        }

        val seen = HashSet<String>()
        return filtered.filter { card -> seen.add("${card.word}|${card.reading}") }
    }

    companion object {
        private const val TAG = "KanjiRepository"

        data class ParsedVocab(
            val chapters: Map<JlptLevel, List<ChapterInfo>>,
            val kanjiList: List<KanjiEntry>,
            val vocabCards: List<VocabCard>,
            val similarGroups: List<SimilarGroup> = emptyList(),
            val readingPassages: List<ReadingPassage> = emptyList(),
        )

        fun fromAssets(assetManager: AssetManager): KanjiRepository {
            val vocabJson = readAssetText(assetManager, "vocab.json")
            val strokesJson = readAssetText(assetManager, "strokes.json")

            val parsedVocab = if (vocabJson.isNotEmpty()) {
                parseVocabJson(vocabJson)
            } else {
                ParsedVocab(emptyMap(), emptyList(), emptyList())
            }
            val parsedStrokes = if (strokesJson.isNotEmpty()) {
                parseStrokesJson(strokesJson)
            } else {
                emptyMap()
            }

            return KanjiRepository(
                chapters = parsedVocab.chapters,
                kanjiList = parsedVocab.kanjiList,
                vocabCards = parsedVocab.vocabCards,
                strokes = parsedStrokes,
                similarGroups = parsedVocab.similarGroups,
                readingPassages = parsedVocab.readingPassages,
            )
        }

        fun parseVocabJson(jsonText: String): ParsedVocab {
            return try {
                val root = JSONObject(jsonText)
                val chaptersObj = root.optJSONObject("chapters") ?: JSONObject()
                val n3Chapters = parseChapterArray(chaptersObj.optJSONArray("n3"), JlptLevel.N3)
                val n4Chapters = parseChapterArray(chaptersObj.optJSONArray("n4"), JlptLevel.N4)
                val chaptersMap = mapOf(
                    JlptLevel.N3 to n3Chapters,
                    JlptLevel.N4 to n4Chapters,
                )

                val kanjiList = parseKanjiArray(root.optJSONArray("kanji"))
                val vocabList = parseVocabArray(root.optJSONArray("vocab"))
                val similarGroups = parseSimilarArray(root.optJSONArray("similar"))
                val readingPassages = parsePassagesArray(root.optJSONArray("passages"))

                ParsedVocab(chaptersMap, kanjiList, vocabList, similarGroups, readingPassages)
            } catch (e: JSONException) {
                Log.w(TAG, "Failed to parse vocab.json", e)
                ParsedVocab(emptyMap(), emptyList(), emptyList())
            }
        }

        fun parseStrokesJson(jsonText: String): Map<String, List<StrokeSegment>> {
            return try {
                val root = JSONObject(jsonText)
                val result = LinkedHashMap<String, List<StrokeSegment>>(root.length())
                val keys = root.keys()
                while (keys.hasNext()) {
                    val kanjiChar = keys.next()
                    val strokeArray = root.optJSONArray(kanjiChar) ?: continue
                    val segments = ArrayList<StrokeSegment>(strokeArray.length())
                    for (i in 0 until strokeArray.length()) {
                        val tuple = strokeArray.optJSONArray(i) ?: continue
                        if (tuple.length() < 7) continue
                        val path = tuple.optString(0, "")
                        if (path.isEmpty()) continue
                        segments.add(
                            StrokeSegment(
                                path = path,
                                startX = tuple.optDouble(1, 0.0).toFloat(),
                                startY = tuple.optDouble(2, 0.0).toFloat(),
                                midX = tuple.optDouble(3, 0.0).toFloat(),
                                midY = tuple.optDouble(4, 0.0).toFloat(),
                                endX = tuple.optDouble(5, 0.0).toFloat(),
                                endY = tuple.optDouble(6, 0.0).toFloat(),
                            ),
                        )
                    }
                    if (segments.isNotEmpty()) {
                        result[kanjiChar] = segments
                    }
                }
                result
            } catch (e: JSONException) {
                Log.w(TAG, "Failed to parse strokes.json", e)
                emptyMap()
            }
        }

        private fun readAssetText(assetManager: AssetManager, fileName: String): String {
            return try {
                assetManager.open(fileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (e: IOException) {
                Log.w(TAG, "Failed to read asset $fileName", e)
                ""
            }
        }

        private fun parseChapterArray(array: JSONArray?, fallbackLevel: JlptLevel): List<ChapterInfo> {
            if (array == null) return emptyList()
            val list = ArrayList<ChapterInfo>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val levelStr = obj.optString("level", fallbackLevel.wireValue)
                list.add(
                    ChapterInfo(
                        level = JlptLevel.fromWire(levelStr),
                        no = obj.optInt("no", i + 1),
                        title = obj.optString("title", ""),
                        titleReading = obj.optString("titleReading", ""),
                        titleEn = obj.optString("titleEn", ""),
                        kanjiChars = jsonArrayToStringList(obj.optJSONArray("kanjiChars")),
                        vocabCount = obj.optInt("vocabCount", 0),
                    ),
                )
            }
            return list
        }

        private fun parseKanjiArray(array: JSONArray?): List<KanjiEntry> {
            if (array == null) return emptyList()
            val list = ArrayList<KanjiEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val kanji = obj.optString("kanji", "")
                if (kanji.isEmpty()) continue
                val secValue = if (obj.has("sec") && !obj.isNull("sec")) obj.optString("sec") else null
                list.add(
                    KanjiEntry(
                        kanji = kanji,
                        level = JlptLevel.fromWire(obj.optString("level", "n3")),
                        chapterNo = obj.optInt("chapterNo", 1),
                        chapterTitle = obj.optString("chapterTitle", ""),
                        chapterTitleEn = obj.optString("chapterTitleEn", ""),
                        sec = secValue,
                        kun = jsonArrayToStringList(obj.optJSONArray("kun")),
                        on = jsonArrayToStringList(obj.optJSONArray("on")),
                        meaning = obj.optString("meaning", ""),
                        vocabIds = jsonArrayToStringList(obj.optJSONArray("vocabIds")),
                    ),
                )
            }
            return list
        }

        private fun parseVocabArray(array: JSONArray?): List<VocabCard> {
            if (array == null) return emptyList()
            val list = ArrayList<VocabCard>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val word = obj.optString("word", "")
                if (id.isEmpty() || word.isEmpty()) continue
                list.add(
                    VocabCard(
                        id = id,
                        word = word,
                        reading = obj.optString("reading", ""),
                        romaji = obj.optString("romaji", ""),
                        meaning = obj.optString("meaning", ""),
                        sentence = obj.optString("sentence", ""),
                        level = JlptLevel.fromWire(obj.optString("level", "n3")),
                        chapterNo = obj.optInt("chapterNo", 1),
                        chapterTitle = obj.optString("chapterTitle", ""),
                        chapterTitleEn = obj.optString("chapterTitleEn", ""),
                        kanjiChars = jsonArrayToStringList(obj.optJSONArray("kanjiChars")),
                        primaryKanji = obj.optString("primaryKanji", ""),
                    ),
                )
            }
            return list
        }

        private fun parseSimilarArray(array: JSONArray?): List<SimilarGroup> {
            if (array == null) return emptyList()
            val list = ArrayList<SimilarGroup>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val kanji = jsonArrayToStringList(obj.optJSONArray("kanji"))
                if (kanji.isEmpty()) continue
                list.add(
                    SimilarGroup(
                        kanji = kanji,
                        meanings = obj.optString("meanings", ""),
                        diff = obj.optString("diff", ""),
                    ),
                )
            }
            return list
        }

        private fun parsePassagesArray(array: JSONArray?): List<ReadingPassage> {
            if (array == null) return emptyList()
            val list = ArrayList<ReadingPassage>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val japanese = obj.optString("japanese", "")
                if (japanese.isEmpty()) continue
                list.add(
                    ReadingPassage(
                        chapterNo = obj.optInt("chapterNo", i + 1),
                        kanji = jsonArrayToStringList(obj.optJSONArray("kanji")),
                        japanese = japanese,
                        english = obj.optString("english", ""),
                    ),
                )
            }
            return list.sortedBy { it.chapterNo }
        }

        private fun jsonArrayToStringList(array: JSONArray?): List<String> {
            if (array == null) return emptyList()
            val list = ArrayList<String>(array.length())
            for (i in 0 until array.length()) {
                val value = array.optString(i, "")
                if (value.isNotEmpty()) list.add(value)
            }
            return list
        }

        val previewSampleCards: List<VocabCard> = listOf(
            VocabCard(
                id = "n3-0001",
                word = "起きる",
                reading = "おきる",
                romaji = "okiru",
                meaning = "to get up; to happen",
                sentence = "毎朝六時に起きる。",
                level = JlptLevel.N3,
                chapterNo = 1,
                chapterTitle = "生活",
                chapterTitleEn = "Daily life",
                kanjiChars = listOf("起"),
                primaryKanji = "起",
            ),
            VocabCard(
                id = "n4-0001",
                word = "住所",
                reading = "じゅうしょ",
                romaji = "juusho",
                meaning = "address",
                sentence = "ここに住所を書いてください。",
                level = JlptLevel.N4,
                chapterNo = 1,
                chapterTitle = "住所",
                chapterTitleEn = "Address",
                kanjiChars = listOf("住", "所"),
                primaryKanji = "住",
            ),
            VocabCard(
                id = "n3-0002",
                word = "起こす",
                reading = "おこす",
                romaji = "okosu",
                meaning = "to wake someone; to cause",
                sentence = "七時に妹を起こした。",
                level = JlptLevel.N3,
                chapterNo = 1,
                chapterTitle = "生活",
                chapterTitleEn = "Daily life",
                kanjiChars = listOf("起"),
                primaryKanji = "起",
            ),
            VocabCard(
                id = "n3-0010",
                word = "洗濯",
                reading = "せんたく",
                romaji = "sentaku",
                meaning = "laundry, washing",
                sentence = "晴れた日に洗濯をする。",
                level = JlptLevel.N3,
                chapterNo = 1,
                chapterTitle = "生活",
                chapterTitleEn = "Daily life",
                kanjiChars = listOf("洗", "濯"),
                primaryKanji = "洗",
            ),
        )

        val previewKanjiMap: Map<String, KanjiEntry> = mapOf(
            "起" to KanjiEntry(
                kanji = "起",
                level = JlptLevel.N3,
                chapterNo = 1,
                chapterTitle = "生活",
                chapterTitleEn = "Daily life",
                sec = "生活1",
                kun = listOf("お-きる", "お-こる", "お-こす"),
                on = listOf("キ"),
                meaning = "get up, wake, happen",
                vocabIds = listOf("n3-0001", "n3-0002"),
            ),
            "住" to KanjiEntry(
                kanji = "住",
                level = JlptLevel.N4,
                chapterNo = 1,
                chapterTitle = "住所",
                chapterTitleEn = "Address",
                kun = listOf("す-む"),
                on = listOf("ジュウ"),
                meaning = "to live",
                vocabIds = listOf("n4-0001"),
            ),
        )

        val previewChapters: List<ChapterInfo> = listOf(
            ChapterInfo(
                level = JlptLevel.N3,
                no = 1,
                title = "生活",
                titleReading = "せいかつ",
                titleEn = "Daily life",
                kanjiChars = listOf("起", "寝", "洗", "濯"),
                vocabCount = 105,
            ),
            ChapterInfo(
                level = JlptLevel.N4,
                no = 1,
                title = "住所",
                titleReading = "じゅうしょ",
                titleEn = "Address",
                kanjiChars = listOf("住", "所", "名", "前"),
                vocabCount = 32,
            ),
        )

        val previewStrokes: Map<String, List<StrokeSegment>> = mapOf(
            "住" to listOf(
                StrokeSegment("M30.88,19.88c0.2,2.01-0.06,4.65-0.72,6.38c-4.2,11-8.54,20.32-18.16,33.71", 30.9f, 19.9f, 23.8f, 40.9f, 12f, 60f),
                StrokeSegment("M26.03,41c0.72,0.75,1.25,1.94,1.25,3.23c0,11.62-0.19,33.52-0.26,45.4c-0.02,2.58-0.02,4.7-0.02,6.12", 26f, 41f, 27.2f, 68.2f, 27f, 95.7f),
                StrokeSegment("M55.25,15.88c5.64,3.21,9.5,6.62,12.56,11.66", 55.2f, 15.9f, 62.3f, 20.9f, 67.8f, 27.5f),
                StrokeSegment("M43,41.32c1.75,0.31,3.75,0.22,5.87,0.03c11-0.97,23.69-2.1,36.3-2.56c1.72-0.06,3.28,0.09,4.7,0.46", 43f, 41.3f, 66.4f, 39.9f, 89.9f, 39.2f),
                StrokeSegment("M64.25,42.59c1,1.07,1.5,2.41,1.5,3.96c0,5.98,0.5,35.17,0.25,41.15", 64.2f, 42.6f, 65.9f, 65f, 66f, 87.7f),
                StrokeSegment("M45.25,63.69c1.03,0.53,4.42,0.34,5.47,0.23c12.58-1.32,17.02-1.73,31.14-2.61c1.28-0.08,4.1-0.22,6.02,0.25", 45.2f, 63.7f, 66.5f, 62.4f, 87.9f, 61.6f),
                StrokeSegment("M35.5,90.36c2.36,0.52,5.24,0.51,7.94,0.25c13.02-1.23,35.55-2.61,47.17-2.65c2.83-0.01,6.23,0.45,7.64,0.88", 35.5f, 90.4f, 66.9f, 88.9f, 98.2f, 88.8f),
            ),
        )

        val previewSimilarGroups: List<SimilarGroup> = listOf(
            SimilarGroup(
                kanji = listOf("未", "末"),
                meanings = "未 (ミ, not yet) · 末 (すえ・マツ, end)",
                diff = "未: top line SHORT (未来 みらい) · 末: top line LONG (週末 しゅうまつ)",
            ),
            SimilarGroup(
                kanji = listOf("持", "待", "特"),
                meanings = "持 (も-つ・ジ, hold) · 待 (ま-つ・タイ, wait) · 特 (トク, special)",
                diff = "持: hand radical 扌 · 待: going radical 彳 · 特: cow radical 牛",
            ),
        )

        val previewPassages: List<ReadingPassage> = listOf(
            ReadingPassage(
                chapterNo = 1,
                kanji = listOf("起", "住", "洗"),
                japanese = "毎朝六時に起きて、湯を沸かして顔を洗います。",
                english = "I get up at six every morning, heat water, and wash my face.",
            ),
        )
    }
}
