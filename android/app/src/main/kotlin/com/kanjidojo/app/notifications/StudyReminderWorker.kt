package com.kanjidojo.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.StudyPreferences

class StudyReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val state = StudyPreferences(applicationContext).load()
        if (!state.remindersEnabled) {
            return Result.success()
        }

        val repository = KanjiRepository.fromAssets(applicationContext.assets)
        val activeCards = repository.getVocabForSelection(
            level = state.levelFilter,
            selectedChapters = state.selectedChapters,
        )
        val now = System.currentTimeMillis()
        val dueCount = activeCards.count { card ->
            SrsEngine.isCardDue(state.progressMap[card.id], now)
        }

        ReminderScheduler.postReminderNotification(
            context = applicationContext,
            dueCount = dueCount,
            streak = state.streak,
            isTest = false,
        )
        return Result.success()
    }
}
