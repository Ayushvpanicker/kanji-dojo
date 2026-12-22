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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.kanjidojo.app.data.StudyPreferences
import com.kanjidojo.app.data.StudyState
import com.kanjidojo.app.data.ThemeMode
import com.kanjidojo.app.data.ThemePreference
import com.kanjidojo.app.ui.components.ChibiSensei
import com.kanjidojo.app.ui.components.DeckSheet
import com.kanjidojo.app.ui.components.JapaneseBackdrop
import com.kanjidojo.app.ui.components.KanjiStrokeDialog
import com.kanjidojo.app.ui.components.SettingsSheet
import com.kanjidojo.app.ui.screens.FlashcardScreen
import com.kanjidojo.app.ui.screens.KanjiRushScreen
import com.kanjidojo.app.ui.screens.PracticeDojoScreen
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
    val prevReviewedToday: Int,
    val prevLastReviewDate: String?,
    val prevDailyHistory: Map<String, Int>,
    val prevTotalReviewsAllTime: Int,
)

private val PAT_TIPS = listOf(
    MascotMessage("コン！毎日5分でも続けよう！", "Even 5 minutes a day builds mastery."),
    MascotMessage("書き順を見ると覚えやすいよ！", "Tap any kanji chip to replay stroke order."),
    MascotMessage("声に出して読むと記憶に残るコン！", "Tap the audio button to hear pronunciation."),
    MascotMessage("例文で覚えるのがコツ！", "Try Sentence Forge to practice in context."),
    MascotMessage("集中タイム！今日もえらいコン！", "Great focus today — keep going!"),
)

private val NAV_ITEMS = listOf(
    Triple(StudyMode.FLASHCARDS, "Cards", Icons.Rounded.Style),
    Triple(StudyMode.CLOZE, "Forge", Icons.Rounded.EditNote),
    Triple(StudyMode.RUSH, "Rush", Icons.Rounded.Bolt),
    Triple(StudyMode.DOJO, "Dojo", Icons.Rounded.Brush),
    Triple(StudyMode.BROWSER, "Deck", Icons.AutoMirrored.Rounded.MenuBook),
)

@Composable
fun KanjiDojoApp(
    repository: KanjiRepository,
    initialState: StudyState = StudyState(),
    initialMode: StudyMode = StudyMode.FLASHCARDS,
    modeNonce: Int = 0,
    notificationPermissionGranted: Boolean = true,
    onRequestNotificationPermission: () -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onStateChanged: (StudyState) -> Unit = {},
    statusMessage: String? = null,
    onDismissStatusMessage: () -> Unit = {},
    onSpeak: (String) -> Unit = {},
    onStopSpeech: () -> Unit = {},
) {
    var state by remember { mutableStateOf(initialState) }
    var undoStack by remember { mutableStateOf<List<UndoSnapshot>>(emptyList()) }
    var mode by remember { mutableStateOf(initialMode) }
    var deckSheetOpen by remember { mutableStateOf(false) }
    var settingsSheetOpen by remember { mutableStateOf(false) }
    var inspectedKanji by remember { mutableStateOf<Pair<String, JlptLevel?>?>(null) }
    var mascotMood by remember { mutableStateOf(MascotMood.IDLE) }
    var mascotMessage by remember { mutableStateOf<MascotMessage?>(null) }
    var patCount by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(initialState) {
        if (initialState != state) {
            state = initialState
            undoStack = emptyList()
        }
    }

    LaunchedEffect(initialMode, modeNonce) {
        mode = initialMode
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onDismissStatusMessage()
    }

    fun updateState(transform: (StudyState) -> StudyState) {
        val next = transform(state)
        state = next
        onStateChanged(next)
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
    val effectiveReviewedToday = if (state.lastReviewDate == todayKey) state.reviewedToday else 0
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
            prevReviewedToday = state.reviewedToday,
            prevLastReviewDate = state.lastReviewDate,
            prevDailyHistory = state.dailyHistory,
            prevTotalReviewsAllTime = state.totalReviewsAllTime,
        )
        undoStack = undoStack.takeLast(MAX_UNDO_HISTORY - 1) + snapshot

        updateState { current ->
            val baseXp = if (current.xpDate == today) current.dailyXp else 0
            val nextProgress = SrsEngine.scheduleCard(current.progressMap[cardId], rating, now, cardId)
            val streakUpdate = SrsEngine.updateStreak(current.lastActiveDate, current.streak, now)
            val updated = current.copy(
                progressMap = current.progressMap + (cardId to nextProgress),
                dailyXp = baseXp + SrsEngine.xpForRating(rating),
                xpDate = today,
                streak = streakUpdate.streak,
                lastActiveDate = streakUpdate.activeDate,
            )
            StudyPreferences.recordDailyReview(updated, now)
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
                reviewedToday = last.prevReviewedToday,
                lastReviewDate = last.prevLastReviewDate,
                dailyHistory = last.prevDailyHistory,
                totalReviewsAllTime = last.prevTotalReviewsAllTime,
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

    fun addXpAndReview(amount: Int, recordReview: Boolean) {
        if (amount <= 0 && !recordReview) return
        val now = System.currentTimeMillis()
        val today = SrsEngine.getTodayDateKey(now)
        updateState { current ->
            val baseXp = if (current.xpDate == today) current.dailyXp else 0
            val streakUpdate = SrsEngine.updateStreak(current.lastActiveDate, current.streak, now)
            val updated = current.copy(
                dailyXp = baseXp + amount.coerceAtLeast(0),
                xpDate = today,
                streak = streakUpdate.streak,
                lastActiveDate = streakUpdate.activeDate,
            )
            if (recordReview) StudyPreferences.recordDailyReview(updated, now) else updated
        }
    }

    fun recordRushScore(score: Int) {
        if (score <= 0) return
        updateState { current ->
            val existingBest = current.rushHighScores["best"] ?: 0
            val nextScores = current.rushHighScores + ("best" to maxOf(existingBest, score))
            current.copy(rushHighScores = nextScores)
        }
        addXpAndReview(maxOf(5, score / 10), recordReview = true)
    }

    val darkTheme = when (state.themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    KanjiDojoTheme(darkTheme = darkTheme) {
        val colors = KanjiDojoTheme.colors

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 600.dp
            val isNarrowPhone = maxWidth < 380.dp
            val isShortLandscape = maxHeight < 500.dp

            Scaffold(
                containerColor = colors.bg,
                contentWindowInsets = WindowInsets(0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    KanjiTopBar(
                        xp = effectiveDailyXp,
                        streak = state.streak,
                        dueCount = dueCount,
                        reviewedToday = effectiveReviewedToday,
                        dailyGoal = state.dailyGoal,
                        isDark = colors.isDark,
                        isCompactWidth = isNarrowPhone,
                        onOpenDeck = { deckSheetOpen = true },
                        onOpenSettings = { settingsSheetOpen = true },
                        onToggleTheme = {
                            val nextPref = if (colors.isDark) ThemePreference.LIGHT else ThemePreference.DARK
                            val nextLegacy = if (colors.isDark) ThemeMode.LIGHT else ThemeMode.DARK
                            updateState { current ->
                                current.copy(themePreference = nextPref, theme = nextLegacy)
                            }
                        },
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        KanjiBottomNav(
                            selectedMode = mode,
                            onSelectMode = { mode = it },
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isExpanded) {
                        KanjiNavRail(
                            selectedMode = mode,
                            onSelectMode = { mode = it },
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .windowInsetsPadding(
                                if (isExpanded) {
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Bottom)
                                } else {
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                                },
                            )
                            .imePadding(),
                    ) {
                        JapaneseBackdrop(isDark = colors.isDark)

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 820.dp)
                                    .fillMaxSize(),
                            ) {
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
                                            onStopSpeech = onStopSpeech,
                                            onMoodChange = { mood, message -> updateMascot(mood, message) },
                                            hapticsEnabled = state.hapticsEnabled,
                                        )

                                        StudyMode.CLOZE -> SentenceForgeScreen(
                                            cards = activeDeckCards,
                                            fallbackPool = repository.vocabCards,
                                            kanjiFontStyle = state.kanjiFontStyle,
                                            hapticsEnabled = state.hapticsEnabled,
                                            onSpeak = onSpeak,
                                            onInspectKanji = { kanji, level ->
                                                inspectedKanji = kanji to level
                                            },
                                            onRecordAnswer = { _, isCorrect ->
                                                if (isCorrect) addXpAndReview(5, recordReview = true)
                                            },
                                            onMoodChange = ::updateMascot,
                                        )

                                        StudyMode.RUSH -> KanjiRushScreen(
                                            cards = activeDeckCards,
                                            fallbackPool = repository.vocabCards,
                                            bestScore = bestRushScore,
                                            kanjiFontStyle = state.kanjiFontStyle,
                                            hapticsEnabled = state.hapticsEnabled,
                                            onRecordScore = ::recordRushScore,
                                            onSpeak = onSpeak,
                                            onMoodChange = ::updateMascot,
                                        )

                                        StudyMode.DOJO -> PracticeDojoScreen(
                                            activeDeckCards = activeDeckCards,
                                            repository = repository,
                                            kanjiFontStyle = state.kanjiFontStyle,
                                            hapticsEnabled = state.hapticsEnabled,
                                            onInspectKanji = { kanji, level ->
                                                inspectedKanji = kanji to level
                                            },
                                            onSpeak = onSpeak,
                                            onStopSpeech = onStopSpeech,
                                            onEarnXp = { amount -> addXpAndReview(amount, recordReview = true) },
                                            onMoodChange = { mood, message -> updateMascot(mood, message) },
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
                                .padding(
                                    end = if (isShortLandscape) 8.dp else 12.dp,
                                    bottom = if (isShortLandscape) 6.dp else 12.dp,
                                ),
                        )
                    }
                }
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

        if (settingsSheetOpen) {
            SettingsSheet(
                state = state,
                dueCount = dueCount,
                notificationPermissionGranted = notificationPermissionGranted,
                onUpdateDailyGoal = { goal -> updateState { it.copy(dailyGoal = goal) } },
                onUpdateThemePreference = { pref ->
                    updateState {
                        it.copy(
                            themePreference = pref,
                            theme = if (pref == ThemePreference.DARK) ThemeMode.DARK else ThemeMode.LIGHT,
                        )
                    }
                },
                onUpdateReminders = { enabled, hour, minute ->
                    updateState {
                        it.copy(
                            remindersEnabled = enabled,
                            reminderHour = hour,
                            reminderMinute = minute,
                        )
                    }
                },
                onRequestNotificationPermission = onRequestNotificationPermission,
                onSendTestNotification = onSendTestNotification,
                onUpdateTtsSpeed = { speed -> updateState { it.copy(ttsSpeed = speed) } },
                onUpdateHaptics = { enabled -> updateState { it.copy(hapticsEnabled = enabled) } },
                onUpdateKeepScreenOn = { enabled -> updateState { it.copy(keepScreenOn = enabled) } },
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onResetProgress = {
                    undoStack = emptyList()
                    updateState { current ->
                        current.copy(
                            progressMap = emptyMap(),
                            dailyXp = 0,
                            xpDate = "",
                            streak = 0,
                            lastActiveDate = null,
                            rushHighScores = emptyMap(),
                            reviewedToday = 0,
                            lastReviewDate = null,
                            dailyHistory = emptyMap(),
                            totalReviewsAllTime = 0,
                        )
                    }
                },
                onDismiss = { settingsSheetOpen = false },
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
    reviewedToday: Int,
    dailyGoal: Int,
    isDark: Boolean,
    isCompactWidth: Boolean,
    onOpenDeck: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    val goalMet = reviewedToday >= dailyGoal
    Surface(
        color = colors.surface.copy(alpha = 0.96f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                    .padding(horizontal = if (isCompactWidth) 10.dp else 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accent)
                            .border(1.5.dp, colors.accent, RoundedCornerShape(8.dp)),
                    ) {
                        Text(
                            text = "漢",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (isCompactWidth) {
                        Text(
                            text = "Kanji Dojo",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.fg,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Column {
                            Text(
                                text = "漢字道場",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.fg,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Text(
                                text = "${reviewedToday}/${dailyGoal} goal · ${dueCount} due",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (goalMet) colors.ok else colors.muted,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 4.dp else 6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.bg,
                        border = BorderStroke(1.dp, colors.line),
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (isCompactWidth) 7.dp else 8.dp,
                                vertical = 6.dp,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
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

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(34.dp)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .background(colors.surface2.copy(alpha = 0.65f), RoundedCornerShape(9.dp)),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Open settings",
                            tint = colors.fg,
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
            windowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
            ),
        ) {
            NAV_ITEMS.forEach { (tabMode, label, icon) ->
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
                            maxLines = 1,
                            softWrap = false,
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

@Composable
private fun KanjiNavRail(
    selectedMode: StudyMode,
    onSelectMode: (StudyMode) -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Row(modifier = Modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = colors.surface,
            windowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Start + WindowInsetsSides.Bottom,
            ),
            modifier = Modifier.fillMaxHeight(),
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            NAV_ITEMS.forEach { (tabMode, label, icon) ->
                val selected = selectedMode == tabMode
                NavigationRailItem(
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
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = colors.accent,
                        selectedTextColor = colors.accent,
                        indicatorColor = colors.accentSoft,
                        unselectedIconColor = colors.muted,
                        unselectedTextColor = colors.muted,
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(colors.line),
        )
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
        similarGroups = KanjiRepository.previewSimilarGroups,
        readingPassages = KanjiRepository.previewPassages,
    )
}

@Preview(showBackground = true, name = "Flashcards - Paper & Ink")
@Composable
fun FlashcardLightPreview() {
    KanjiDojoApp(
        repository = createPreviewRepository(),
        initialState = StudyState(
            theme = ThemeMode.LIGHT,
            themePreference = ThemePreference.LIGHT,
            dailyXp = 45,
            streak = 4,
            reviewedToday = 12,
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
            themePreference = ThemePreference.DARK,
            dailyXp = 120,
            streak = 7,
            reviewedToday = 20,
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
            themePreference = ThemePreference.LIGHT,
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
            themePreference = ThemePreference.LIGHT,
            studyFilter = StudyFilter.ALL,
            rushHighScores = mapOf("best" to 240),
        ),
        initialMode = StudyMode.RUSH,
    )
}

@Preview(showBackground = true, name = "Practice Dojo")
@Composable
fun PracticeDojoPreview() {
    KanjiDojoApp(
        repository = createPreviewRepository(),
        initialState = StudyState(
            theme = ThemeMode.LIGHT,
            themePreference = ThemePreference.LIGHT,
            studyFilter = StudyFilter.ALL,
        ),
        initialMode = StudyMode.DOJO,
    )
}

@Preview(showBackground = true, widthDp = 840, heightDp = 500, name = "Tablet Landscape")
@Composable
fun TabletLandscapePreview() {
    KanjiDojoApp(
        repository = createPreviewRepository(),
        initialState = StudyState(
            theme = ThemeMode.LIGHT,
            themePreference = ThemePreference.LIGHT,
            dailyXp = 90,
            streak = 5,
            reviewedToday = 15,
            studyFilter = StudyFilter.ALL,
        ),
        initialMode = StudyMode.FLASHCARDS,
    )
}
