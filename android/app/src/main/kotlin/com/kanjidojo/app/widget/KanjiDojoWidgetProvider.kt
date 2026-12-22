package com.kanjidojo.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.kanjidojo.app.MainActivity
import com.kanjidojo.app.R
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.StudyPreferences

class KanjiDojoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private const val WIDGET_REQUEST_CODE = 2001

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val componentName = ComponentName(context, KanjiDojoWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(componentName)
            if (ids.isNotEmpty()) {
                updateWidgets(context, manager, ids)
            }
        }

        private fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val state = StudyPreferences(context).load()
            val repository = KanjiRepository.fromAssets(context.assets)
            val activeCards = repository.getVocabForSelection(
                level = state.levelFilter,
                selectedChapters = state.selectedChapters,
            )
            val now = System.currentTimeMillis()
            val dueCount = activeCards.count { card ->
                SrsEngine.isCardDue(state.progressMap[card.id], now)
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = "com.kanjidojo.app.OPEN_MODE"
                data = Uri.parse("kanjidojo://mode/FLASHCARDS")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                WIDGET_REQUEST_CODE,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_kanji_dojo).apply {
                    setTextViewText(R.id.widget_due_count, "$dueCount due")
                    setTextViewText(R.id.widget_today_progress, "${state.reviewedToday}/${state.dailyGoal} today")
                    setTextViewText(R.id.widget_streak, "${state.streak}d streak")
                    setTextViewText(R.id.widget_xp, "${state.dailyXp} XP")
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
