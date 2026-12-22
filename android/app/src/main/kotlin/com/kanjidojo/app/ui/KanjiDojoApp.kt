package com.kanjidojo.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.CardProgress
import com.kanjidojo.app.data.JlptLevel
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.MascotMessage
import com.kanjidojo.app.data.MascotMood
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.SrsRating
import com.kanjidojo.app.data.StudyFilter
import com.kanjidojo.app.data.StudyMode
import com.kanjidojo.app.data.StudyState
import com.kanjidojo.app.data.ThemeMode
import com.kanjidojo.app.ui.components.ChibiSensei
import com.kanjidojo.app.ui.components.DeckSheet
import com.kanjidojo.app.ui.components.JapaneseBackdrop
import com.kanjidojo.app.ui.components.KanjiStrokeDialog
import com.kanjidojo.app.ui.screens.FlashcardScreen
import com.kanjidojo.app.ui.screens.KanjiRushScreen
import com.kanjidojo.app.ui.screens.SentenceForgeScreen
import com.kanjidojo.app.ui.screens.VocabBrowserScreen
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay

private const val MAX_UNDO_HISTORY = 40
private val M3Decel = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

private data class UndoSnapshot(
    val cardId: String,
    val prevProgress: CardProgress?,
    val prevDailyXp: Int,
    val prevXpDate: String,
    val prevStreak: Int,
    val prevLastActiveDate: String?,
)

private val PAT_TIPS = listOf(
    MascotMessage("コン！毎日5分でも続けよう！", "Even 5 minutes a day builds mastery."),
    MascotMessage("書き順を見ると覚えやすいよ！", "Tap any kanji chip to replay stroke order."),
    MascotMessage("声に出して読むと記憶に残るコン！", "Tap the audio button to hear pronunciation."),
    MascotMessage("例文で覚えるのがコツ！", "Try Sentence Forge to practice in context."),
    MascotMessage("集中タイム！今日もえらいコン！", "Great focus today — keep going!"),
)

@Composable
fun KanjiDojoApp(
    repository: KanjiRepository,
    initialState: StudyState = StudyState(),
    initialMode: StudyMode = StudyMode.FLASHCARDS,
    onStateChange: (StudyState) -> Unit = {},
    onSpeak: (String) -> Unit = {},
) {
    var state by remember { mutableStateOf(initialState) }
    var undoStack by remember { mutableStateOf<List<UndoSnapshot>>(emptyList()) }
    var mode by remember { mutableStateOf(initialMode) }
    var deckSheetOpen by remember { mutableStateOf(false) }
    var inspectedKanji by remember { mutableStateOf<Pair<String, JlptLevel?>?>(null) }
    var mascotMood by remember { mutableStateOf(MascotMood.IDLE) }
    var mascotMessage by remember { mutableStateOf<MascotMessage?>(null) }
    var patCount by remember { mutableIntStateOf(0) }

    fun updateState(transform: (StudyState) -> StudyState) {
        val next = transform(state)
        state = next
        onStateChange(next)
    }

    fun updateMascot(mood: MascotMood, message: MascotMessage? = null) {
        mascotMood = mood
        mascotMessage = message
    }

    LaunchedEffect(mascotMood, mascotMessage) {
        if (mascotMood != MascotMood.IDLE) {
            delay(3600L)
            mascotMood = MascotMood.IDLE
            mascotMessage = null
        }
    }

    val activeDeckCards = remember(repository, state.levelFilter, state.selectedChapters) {
        repository.getVocabForSelection(state.levelFilter, state.selectedChapters)
    }

    val studyQueue = remember(activeDeckCards, state.studyFilter, state.progressMap, state.starredIds) {
        val now = System.currentTimeMillis()
        when (state.studyFilter) {
            StudyFilter.DUE -> activeDeckCards.filter { SrsEngine.isCardDue(state.progressMap[it.id], now) }
            StudyFilter.UNSEEN -> activeDeckCards.filter { state.progressMap[it.id] == null }
            StudyFilter.STARRED -> activeDeckCards.filter { it.id in state.starredIds }
            StudyFilter.ALL -> activeDeckCards
        }
    }

    val dueCount = remember(activeDeckCards, state.progressMap) {
        val now = System.currentTimeMillis()
        activeDeckCards.count { SrsEngine.isCardDue(state.progressMap[it.id], now) }
    }

    val todayKey = SrsEngine.getTodayDateKey()
    val effectiveDailyXp = if (state.xpDate == todayKey) state.dailyXp else 0
    val bestRushScore = state.rushHighScores.values.maxOrNull() ?: 0

    fun rateCard(cardId: String, rating: SrsRating) {
        val now = System.currentTimeMillis()
        val today = SrsEngine.getTodayDateKey(now)
        val snapshot = UndoSnapshot(
            cardId = cardId,
            prevProgress = state.progressMap[cardId],
            prevDailyXp = state.dailyXp,
            prevXpDate = state.xpDate,
            prevStreak = state.streak,
            prevLastActiveDate = state.lastActiveDate,
        )
        undoStack = (undoStack.takeLast(MAX_UNDO_HISTORY - 1)) + snapshot

        updateState { current ->
            val baseXp = if (current.xpDate == today) current.dailyXp else 0
            val nextProgress = SrsEngine.scheduleCard(current.progressMap[cardId], rating, now, cardId)
            val streakUpdate = SrsEngine.updateStreak(current.lastActiveDate, current.streak, now)
            current.copy(
                progressMap = current.progressMap + (cardId to nextProgress),
                dailyXp = baseXp + SrsEngine.xpForRating(rating),
                xpDate = today,
                streak = streakUpdate.streak,
                lastActiveDate = streakUpdate.activeDate,
            )
        }
    }

    fun undoLastRating(): String? {
        val last = undoStack.lastOrNull() ?: return null
        undoStack = undoStack.dropLast(1)
        updateState { current ->
            val nextProgressMap = if (last.prevProgress != null) {
                current.progressMap + (last.cardId to last.prevProgress)
            } else {
                current.progressMap - last.cardId
            }
            current.copy(
                progressMap = nextProgressMap,
                dailyXp = last.prevDailyXp,
                xpDate = last.prevXpDate,
                streak = last.prevStreak,
                lastActiveDate = last.prevLastActiveDate,
            )
        }
        return last.cardId
    }

    fun toggleStar(cardId: String) {
        updateState { current ->
            val nextStarred = if (cardId in current.starredIds) {
                current.starredIds - cardId
            } else {
                current.starredIds + cardId
            }
            current.copy(starredIds = nextStarred)
        }
    }

    fun addXp(amount: Int) {
        if (amount <= 0) return
        val now = System.currentTimeMillis()
        val today = SrsEngine.getTodayDateKey(now)
        updateState { current ->
            val baseXp = if (current.xpDate == today) current.dailyXp else 0
            val streakUpdate = SrsEngine.updateStreak(current.lastActiveDate, current.streak, now)
            current.copy(
                dailyXp = baseXp + amount,
                xpDate = today,
                streak = streakUpdate.streak,
                lastActiveDate = streakUpdate.activeDate,
            )
        }
    }

    fun recordRushScore(score: Int) {
        if (score <= 0) return
        updateState { current ->
            val existingBest = current.rushHighScores["best"] ?: 0
            val nextScores = current.rushHighScores + ("best" to maxOf(existingBest, score))
            current.copy(rushHighScores = nextScores)
        }
        addXp(maxOf(5, score / 10))
    }

    KanjiDojoTheme(darkTheme = state.theme == ThemeMode.DARK) {
        val colors = KanjiDojoTheme.colors

        Scaffold(
            containerColor = colors.bg,
            topBar = {
                KanjiTopBar(
                    xp = effectiveDailyXp,
                    streak = state.streak,
                    dueCount = dueCount,
                    isDark = colors.isDark,
                    onOpenDeck = { deckSheetOpen = true },
                    onToggleTheme = {
                        updateState { current ->
                            current.copy(
                                theme = if (current.theme == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT,
                            )
                        }
                    },
                )
            },
            bottomBar = {
                KanjiBottomNav(
                    selectedMode = mode,
                    onSelectMode = { mode = it },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                JapaneseBackdrop(isDark = colors.isDark)

                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        fadeIn(tween(200, easing = M3Decel)) togetherWith fadeOut(tween(140))
                    },
                    label = "StudyModeSwitch",
                ) { activeMode ->
                    when (activeMode) {
                        StudyMode.FLASHCARDS -> FlashcardScreen(
                            activeDeckCards = activeDeckCards,
                            studyQueue = studyQueue,
                            studyFilter = state.studyFilter,
                            progressMap = state.progressMap,
                            starredIds = state.starredIds,
                            cardDirection = state.cardDirection,
                            furiganaVisible = state.furiganaVisible,
                            kanjiFontStyle = state.kanjiFontStyle,
                            canUndo = undoStack.isNotEmpty(),
                            repository = repository,
                            onRateCard = ::rateCard,
                            onUndo = ::undoLastRating,
                            onToggleStar = ::toggleStar,
                            onToggleFurigana = {
                                updateState { it.copy(furiganaVisible = !it.furiganaVisible) }
                            },
                            onChangeDirection = { direction ->
                                updateState { it.copy(cardDirection = direction) }
                            },
                            onChangeFontStyle = { fontStyle ->
                                updateState { it.copy(kanjiFontStyle = fontStyle) }
                            },
                            onSelectStudyFilter = { filter ->
                                updateState { it.copy(studyFilter = filter) }
                            },
                            onInspectKanji = { kanji, level ->
                                inspectedKanji = kanji to level
                            },
                            onSpeak = onSpeak,
                            onMoodChange = { mood, message -> updateMascot(mood, message) },
                        )

                        StudyMode.CLOZE -> SentenceForgeScreen(
                            cards = activeDeckCards,
                            fallbackPool = repository.vocabCards,
                            kanjiFontStyle = state.kanjiFontStyle,
                            onSpeak = onSpeak,
                            onInspectKanji = { kanji, level ->
                                inspectedKanji = kanji to level
                            },
                            onRecordAnswer = { _, isCorrect ->
                                if (isCorrect) addXp(5)
                            },
                            onMoodChange = ::updateMascot,
                        )

                        StudyMode.RUSH -> KanjiRushScreen(
                            cards = activeDeckCards,
                            fallbackPool = repository.vocabCards,
                            bestScore = bestRushScore,
                            kanjiFontStyle = state.kanjiFontStyle,
                            onRecordScore = ::recordRushScore,
                            onSpeak = onSpeak,
                            onMoodChange = ::updateMascot,
                        )

                        StudyMode.BROWSER -> VocabBrowserScreen(
                            cards = activeDeckCards,
                            progressMap = state.progressMap,
                            starredIds = state.starredIds,
                            kanjiFontStyle = state.kanjiFontStyle,
                            onToggleStar = ::toggleStar,
                            onSpeak = onSpeak,
                            onInspectKanji = { kanji, level ->
                                inspectedKanji = kanji to level
                            },
                        )
                    }
                }

                ChibiSensei(
                    mood = mascotMood,
                    message = mascotMessage,
                    onPat = {
                        val tip = PAT_TIPS[patCount % PAT_TIPS.size]
                        val nextMood = if (patCount % 3 == 2) MascotMood.CELEBRATE else MascotMood.HAPPY
                        patCount += 1
                        updateMascot(nextMood, tip)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 12.dp),
                )
            }
        }

        if (deckSheetOpen) {
            DeckSheet(
                levelFilter = state.levelFilter,
                selectedChapters = state.selectedChapters,
                studyFilter = state.studyFilter,
                progressMap = state.progressMap,
                starredIds = state.starredIds,
                repository = repository,
                onSelectLevel = { level -> updateState { it.copy(levelFilter = level) } },
                onSelectChapters = { chapters -> updateState { it.copy(selectedChapters = chapters) } },
                onToggleChapter = { chapterNo ->
                    updateState { current ->
                        val next = if (chapterNo in current.selectedChapters) {
                            current.selectedChapters - chapterNo
                        } else {
                            current.selectedChapters + chapterNo
                        }
                        current.copy(selectedChapters = next)
                    }
                },
                onSelectStudyFilter = { filter -> updateState { it.copy(studyFilter = filter) } },
                onDismiss = { deckSheetOpen = false },
            )
        }

        inspectedKanji?.let { (char, level) ->
            KanjiStrokeDialog(
                kanji = char,
                repository = repository,
                preferredLevel = level,
                fontStyle = state.kanjiFontStyle,
                onSelectKanji = { nextChar ->
                    inspectedKanji = nextChar to level
                },
                onSpeak = onSpeak,
                onDismiss = { inspectedKanji = null },
            )
        }
    }
}

@Composable
private fun KanjiTopBar(
    xp: Int,
    streak: Int,
    dueCount: Int,
    isDark: Boolean,
    onOpenDeck: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Surface(
        color = colors.surface.copy(alpha = 0.96f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accent)
                            .border(1.5.dp, colors.accent, RoundedCornerShape(8.dp)),
                    ) {
                        Text(
                            text = "漢",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Column {
                        Text(
                            text = "漢字道場",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.fg,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Kanji Dojo",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.bg,
                        border = BorderStroke(1.dp, colors.line),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${xp}XP",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted,
                            )
                            Text(
                                text = "${streak}d",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.warn,
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted,
                            )
                            Text(
                                text = "${dueCount} due",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.indigo,
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenDeck,
                        modifier = Modifier
                            .size(34.dp)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .background(colors.surface2.copy(alpha = 0.65f), RoundedCornerShape(9.dp)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Open deck filter sheet",
                            tint = colors.fg,
                            modifier = Modifier.size(17.dp),
                        )
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .size(34.dp)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .background(colors.surface2.copy(alpha = 0.65f), RoundedCornerShape(9.dp)),
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDark) "Switch to light theme" else "Switch to dark theme",
                            tint = if (isDark) colors.warn else colors.fg,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.line),
            )
        }
    }
}

@Composable
private fun KanjiBottomNav(
    selectedMode: StudyMode,
    onSelectMode: (StudyMode) -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.line),
        )
        NavigationBar(
            containerColor = colors.surface,
            tonalElevation = 0.dp,
        ) {
            val items = listOf(
                Triple(StudyMode.FLASHCARDS, "Cards", Icons.Rounded.Style),
                Triple(StudyMode.CLOZE, "Forge", Icons.Rounded.EditNote),
                Triple(StudyMode.RUSH, "Rush", Icons.Rounded.Bolt),
                Triple(StudyMode.BROWSER, "Deck", Icons.AutoMirrored.Rounded.MenuBook),
            )
            items.forEach { (tabMode, label, icon) ->
                val selected = selectedMode == tabMode
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectMode(tabMode) },
                    icon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = tabMode.label,
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.accent,
                        selectedTextColor = colors.accent,
                        indicatorColor = colors.accentSoft,
                        unselectedIconColor = colors.muted,
                        unselectedTextColor = colors.muted,
                    ),
                )
            }
        }
    }
}

private fun createPreviewRepository(): KanjiRepository {
    val chaptersByLevel = mapOf(
        JlptLevel.N3 to KanjiRepository.previewChapters.filter { it.level == JlptLevel.N3 },
        JlptLevel.N4 to KanjiRepository.previewChapters.filter { it.level == JlptLevel.N4 },
    )
    return KanjiRepository(
        chapters = chaptersByLevel,
        kanjiList = KanjiRepository.previewKanjiMap.values.toList(),
        vocabCards = KanjiRepository.previewSampleCards,
        strokes = KanjiRepository.previewStrokes,
    )
}

@Preview(showBackground = true, name = "Flashcards - Paper & Ink")
@Composable
fun FlashcardLightPreview() {
    KanjiDojoApp(
        repository = createPreviewRepository(),
        initialState = StudyState(
            theme = ThemeMode.LIGHT,
            dailyXp = 45,
            streak = 4,
            studyFilter = StudyFilter.ALL,
        ),
        initialMode = StudyMode.FLASHCARDS,
    )
}

@Preview(showBackground = true, name = "Flashcards - Sumi Dark")
@Composable
fun FlashcardDarkPreview() {
    KanjiDojoApp(
        repository = createPreviewRepository(),
        initialState = StudyState(
            theme = ThemeMode.DARK,
            dailyXp = 120,
            streak = 7,
            studyFilter = StudyFilter.ALL,
        ),
        initialMode = StudyMode.FLASHCARDS,
    )
}

@Preview(showBackground = true, name = "Sentence Forge")
@Composable
fun SentenceForgePreview() {
    KanjiDojoApp(
        repository = createPreviewRepository(),
        initialState = StudyState(
            theme = ThemeMode.LIGHT,
            studyFilter = StudyFilter.ALL,
        ),
        initialMode = StudyMode.CLOZE,
    )
}

@Preview(showBackground = true, name = "Kanji Rush")
@Composable
fun KanjiRushPreview() {
    KanjiDojoApp(
        repository = createPreviewRepository(),
        initialState = StudyState(
            theme = ThemeMode.LIGHT,
            studyFilter = StudyFilter.ALL,
            rushHighScores = mapOf("best" to 240),
        ),
        initialMode = StudyMode.RUSH,
    )
}
