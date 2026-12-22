package com.kanjidojo.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.SpeechHelper
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.StudyMode
import com.kanjidojo.app.data.StudyPreferences
import com.kanjidojo.app.data.StudyState
import com.kanjidojo.app.notifications.ReminderScheduler
import com.kanjidojo.app.ui.KanjiDojoApp
import com.kanjidojo.app.widget.KanjiDojoWidgetProvider
import java.io.IOException

class MainActivity : ComponentActivity() {
    private lateinit var repository: KanjiRepository
    private lateinit var preferences: StudyPreferences
    private lateinit var speechHelper: SpeechHelper

    private var studyState by mutableStateOf(StudyState())
    private var activeMode by mutableStateOf(StudyMode.FLASHCARDS)
    private var modeNonce by mutableIntStateOf(0)
    private var notificationPermissionGranted by mutableStateOf(true)
    private var statusMessage by mutableStateOf<String?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationPermissionGranted = granted
        if (granted) {
            if (studyState.remindersEnabled) {
                ReminderScheduler.scheduleDaily(this, studyState.reminderHour, studyState.reminderMinute)
            }
            statusMessage = "Study reminders enabled"
        } else {
            statusMessage = "Notification permission denied"
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val payload = StudyPreferences.exportToJson(studyState)
            val stream = contentResolver.openOutputStream(uri)
                ?: throw IOException("Unable to open destination file")
            stream.use { output ->
                output.write(payload.toByteArray(Charsets.UTF_8))
                output.flush()
            }
            statusMessage = "Study backup exported"
        } catch (e: Exception) {
            Log.w(TAG, "Failed to export study backup", e)
            statusMessage = "Backup export failed"
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val stream = contentResolver.openInputStream(uri)
                ?: throw IOException("Unable to read selected file")
            val rawJson = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val imported = StudyPreferences.importFromJson(rawJson)
            if (imported != null) {
                studyState = imported
                applyStateSideEffects(imported)
                statusMessage = "Study backup restored"
            } else {
                statusMessage = "Invalid Kanji Dojo backup file"
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to import study backup", e)
            statusMessage = "Backup import failed"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        ReminderScheduler.ensureChannel(this)
        repository = KanjiRepository.fromAssets(assets)
        preferences = StudyPreferences(this)
        speechHelper = SpeechHelper(this)

        val loaded = preferences.load()
        studyState = loaded
        notificationPermissionGranted = hasNotificationPermission()
        parseModeFromIntent(intent)?.let { deepMode ->
            activeMode = deepMode
        }
        applyStateSideEffects(loaded)

        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setContent {
            KanjiDojoApp(
                repository = repository,
                initialState = studyState,
                initialMode = activeMode,
                modeNonce = modeNonce,
                notificationPermissionGranted = notificationPermissionGranted,
                onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
                onSendTestNotification = { sendTestReminder() },
                onExportBackup = {
                    val filename = "kanji-dojo-backup-${SrsEngine.getTodayDateKey()}.json"
                    exportBackupLauncher.launch(filename)
                },
                onImportBackup = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onStateChanged = { updated ->
                    studyState = updated
                    applyStateSideEffects(updated)
                },
                statusMessage = statusMessage,
                onDismissStatusMessage = { statusMessage = null },
                onSpeak = { text -> speechHelper.speak(text) },
                onStopSpeech = { speechHelper.stop() },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseModeFromIntent(intent)?.let { deepMode ->
            activeMode = deepMode
            modeNonce += 1
        }
    }

    override fun onResume() {
        super.onResume()
        notificationPermissionGranted = hasNotificationPermission()
    }

    override fun onDestroy() {
        if (::speechHelper.isInitialized) {
            speechHelper.release()
        }
        super.onDestroy()
    }

    private fun parseModeFromIntent(intent: Intent?): StudyMode? {
        val data = intent?.data ?: return null
        if (data.scheme != "kanjidojo" || data.host != "mode") return null
        val segment = data.lastPathSegment?.uppercase() ?: return null
        return StudyMode.entries.firstOrNull { it.name == segment }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationPermissionGranted = true
        }
    }

    private fun sendTestReminder() {
        if (!hasNotificationPermission()) {
            requestNotificationPermissionIfNeeded()
            return
        }
        val activeCards = repository.getVocabForSelection(studyState.levelFilter, studyState.selectedChapters)
        val now = System.currentTimeMillis()
        val dueCount = activeCards.count { SrsEngine.isCardDue(studyState.progressMap[it.id], now) }
        val sent = ReminderScheduler.sendTestNotification(this, dueCount, studyState.streak)
        statusMessage = if (sent) "Test reminder sent" else "Unable to send notification"
    }

    private fun applyStateSideEffects(state: StudyState) {
        preferences.save(state)
        speechHelper.setSpeechRate(state.ttsSpeed)
        if (state.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (state.remindersEnabled && hasNotificationPermission()) {
            ReminderScheduler.scheduleDaily(this, state.reminderHour, state.reminderMinute)
        } else {
            ReminderScheduler.cancel(this)
        }
        KanjiDojoWidgetProvider.refreshAll(this)
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}
