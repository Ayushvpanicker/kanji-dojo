package com.kanjidojo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.SpeechHelper
import com.kanjidojo.app.data.StudyPreferences
import com.kanjidojo.app.ui.KanjiDojoApp

class MainActivity : ComponentActivity() {
    private lateinit var speechHelper: SpeechHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repository = KanjiRepository.fromAssets(assets)
        val preferences = StudyPreferences(this)
        val initialState = preferences.load()
        speechHelper = SpeechHelper(this)

        enableEdgeToEdge()
        setContent {
            KanjiDojoApp(
                repository = repository,
                initialState = initialState,
                onStateChange = { updated -> preferences.save(updated) },
                onSpeak = { text -> speechHelper.speak(text) },
            )
        }
    }

    override fun onDestroy() {
        if (::speechHelper.isInitialized) {
            speechHelper.release()
        }
        super.onDestroy()
    }
}
