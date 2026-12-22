package com.kanjidojo.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.Achievement
import com.kanjidojo.app.data.DojoRank
import com.kanjidojo.app.data.MasteryStatus
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.StudyPreferences
import com.kanjidojo.app.data.StudyState
import com.kanjidojo.app.data.ThemePreference
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private data class DayBarEntry(
    val dateKey: String,
    val dayLabel: String,
    val count: Int,
    val isToday: Boolean,
)

private val DAILY_GOAL_OPTIONS = listOf(10, 20, 30, 50)
private val REMINDER_PRESETS = listOf(
    8 to 0,
    12 to 30,
    19 to 0,
    21 to 0,
)
private val TTS_SPEED_OPTIONS = listOf(
    0.7f to "0.7x",
    1.0f to "1.0x",
    1.2f to "1.2x",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    state: StudyState,
    dueCount: Int,
    notificationPermissionGranted: Boolean,
    onUpdateDailyGoal: (Int) -> Unit,
    onUpdateThemePreference: (ThemePreference) -> Unit,
    onUpdateReminders: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onUpdateTtsSpeed: (Float) -> Unit,
    onUpdateHaptics: (Boolean) -> Unit,
    onUpdateKeepScreenOn: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onResetProgress: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmResetVisible by remember { mutableStateOf(false) }

    val weekBars = remember(state.dailyHistory, state.reviewedToday, state.lastReviewDate) {
        buildLastSevenDays(state)
    }
    val weekTotal = weekBars.sumOf { it.count }
    val masteredCount = remember(state.progressMap) {
        state.progressMap.values.count { SrsEngine.getMasteryStatus(it) == MasteryStatus.MASTERED }
    }
    val bestRushScore = remember(state.rushHighScores) {
        state.rushHighScores.values.maxOrNull() ?: 0
    }
    val dojoScore = masteredCount * 10 + state.totalReviewsAllTime
    val dojoRank = remember(masteredCount, state.totalReviewsAllTime) {
        StudyPreferences.computeDojoRank(masteredCount, state.totalReviewsAllTime)
    }
    val achievements = remember(state, masteredCount, bestRushScore) {
        StudyPreferences.evaluateAchievements(state, masteredCount, bestRushScore)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.fg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "設定 · Study Preferences",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.fg,
                    )
                    Text(
                        text = "$dueCount due · ${state.reviewedToday}/${state.dailyGoal} reviewed today",
                        style = TextStyle(
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum",
                            color = colors.muted,
                        ),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close settings",
                        tint = colors.muted,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = colors.line)
            Spacer(modifier = Modifier.height(14.dp))

            SectionHeader(
                title = "DOJO RANK & MILESTONES",
                trailing = "$dojoScore pts",
            )
            Spacer(modifier = Modifier.height(8.dp))
            DojoRankMilestonesCard(
                rank = dojoRank,
                score = dojoScore,
                achievements = achievements,
            )

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(
                title = "7-DAY STUDY ACTIVITY",
                trailing = "$weekTotal total",
            )
            Spacer(modifier = Modifier.height(8.dp))
            WeeklyActivityCard(
                bars = weekBars,
                dailyGoal = state.dailyGoal,
            )

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(
                title = "DAILY GOAL",
                trailing = "${state.dailyGoal} cards/day",
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                DAILY_GOAL_OPTIONS.forEach { goal ->
                    val selected = state.dailyGoal == goal
                    Surface(
                        onClick = { onUpdateDailyGoal(goal) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) colors.accentSoft else colors.surface2,
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.line),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = goal.toString(),
                                style = TextStyle(
                                    fontFamily = MonoFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                    color = if (selected) colors.accent else colors.fg,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(
                title = "DAILY REMINDERS",
                trailing = if (state.remindersEnabled) {
                    formatClock(state.reminderHour, state.reminderMinute)
                } else {
                    "Off"
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface2.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily study reminder",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.fg,
                            )
                            Text(
                                text = "One local notification each day",
                                fontSize = 12.sp,
                                color = colors.muted,
                            )
                        }
                        Switch(
                            checked = state.remindersEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateReminders(enabled, state.reminderHour, state.reminderMinute)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                        )
                    }

                    if (!notificationPermissionGranted) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.warnSoft,
                            border = BorderStroke(1.dp, colors.warn.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "Notification permission required",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.warn,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = onRequestNotificationPermission,
                                    border = BorderStroke(1.dp, colors.warn),
                                ) {
                                    Text("Enable", fontSize = 12.sp, color = colors.warn)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TimeStepper(
                            label = "Hour",
                            valueText = state.reminderHour.toString().padStart(2, '0'),
                            onDecrement = {
                                val nextHour = (state.reminderHour + 23) % 24
                                onUpdateReminders(state.remindersEnabled, nextHour, state.reminderMinute)
                            },
                            onIncrement = {
                                val nextHour = (state.reminderHour + 1) % 24
                                onUpdateReminders(state.remindersEnabled, nextHour, state.reminderMinute)
                            },
                        )

                        Text(
                            text = ":",
                            fontFamily = MonoFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.muted,
                        )

                        TimeStepper(
                            label = "Minute",
                            valueText = state.reminderMinute.toString().padStart(2, '0'),
                            onDecrement = {
                                val nextMin = (state.reminderMinute + 55) % 60
                                onUpdateReminders(state.remindersEnabled, state.reminderHour, nextMin)
                            },
                            onIncrement = {
                                val nextMin = (state.reminderMinute + 5) % 60
                                onUpdateReminders(state.remindersEnabled, state.reminderHour, nextMin)
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        REMINDER_PRESETS.forEach { (h, m) ->
                            val active = state.reminderHour == h && state.reminderMinute == m
                            Surface(
                                onClick = {
                                    onUpdateReminders(state.remindersEnabled, h, m)
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) colors.indigoSoft else colors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) colors.indigo else colors.line,
                                ),
                            ) {
                                Text(
                                    text = formatClock(h, m),
                                    style = TextStyle(
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                        color = if (active) colors.indigo else colors.fg,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onSendTestNotification,
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Send Test Notification",
                            color = colors.fg,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(title = "APPEARANCE")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .padding(4.dp),
            ) {
                ThemePreference.entries.forEach { pref ->
                    val selected = state.themePreference == pref
                    Surface(
                        onClick = { onUpdateThemePreference(pref) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (selected) colors.surface else colors.surface2,
                        border = if (selected) BorderStroke(1.dp, colors.line) else null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = pref.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.muted,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(title = "AUDIO & FEEDBACK")
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface2.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Japanese TTS speech rate",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.fg,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TTS_SPEED_OPTIONS.forEach { (rate, label) ->
                            val selected = abs(state.ttsSpeed - rate) < 0.05f
                            Surface(
                                onClick = { onUpdateTtsSpeed(rate) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) colors.indigoSoft else colors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) colors.indigo else colors.line,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = TextStyle(
                                            fontFamily = MonoFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontFeatureSettings = "tnum",
                                            color = if (selected) colors.indigo else colors.fg,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = colors.line)

                    SettingSwitchRow(
                        title = "Haptic feedback",
                        subtitle = "Tactile pulse on card flips, swipes, and matches",
                        checked = state.hapticsEnabled,
                        onCheckedChange = onUpdateHaptics,
                    )

                    HorizontalDivider(color = colors.line)

                    SettingSwitchRow(
                        title = "Keep screen awake",
                        subtitle = "Prevent screen sleep during study sessions",
                        checked = state.keepScreenOn,
                        onCheckedChange = onUpdateKeepScreenOn,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(title = "BACKUP & RESTORE")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onExportBackup,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = colors.indigo,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export JSON", color = colors.fg, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        tint = colors.ok,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import JSON", color = colors.fg, fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!confirmResetVisible) {
                OutlinedButton(
                    onClick = { confirmResetVisible = true },
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reset Progress",
                        color = colors.accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Reset all SRS intervals, streaks, and XP?",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Export a JSON backup first if you want to restore later.",
                            fontSize = 12.sp,
                            color = colors.fg,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedButton(
                                onClick = { confirmResetVisible = false },
                                border = BorderStroke(1.dp, colors.line),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp),
                            ) {
                                Text("Cancel", color = colors.fg)
                            }
                            Button(
                                onClick = {
                                    confirmResetVisible = false
                                    onResetProgress()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Restore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Confirm Reset")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    trailing: String? = null,
) {
    val colors = KanjiDojoTheme.colors
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = colors.muted,
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = colors.muted,
                ),
            )
        }
    }
}

@Composable
private fun DojoRankMilestonesCard(
    rank: DojoRank,
    score: Int,
    achievements: List<Achievement>,
) {
    val colors = KanjiDojoTheme.colors
    val nextMin = rank.nextMinScore
    val rankFraction = if (nextMin != null && nextMin > rank.minScore) {
        ((score - rank.minScore).toFloat() / (nextMin - rank.minScore).toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surface2.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(1.5.dp, colors.accent),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = rank.titleJp,
                            fontFamily = FontFamily.Serif,
                            fontSize = if (rank.titleJp.length >= 3) 13.sp else 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${rank.titleJp} · ${rank.titleEn}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.fg,
                        )
                        Text(
                            text = if (nextMin != null) "$score / $nextMin" else "MAX",
                            style = TextStyle(
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum",
                                color = colors.muted,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { rankFraction },
                        color = colors.accent,
                        trackColor = colors.line,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            achievements.chunked(2).forEach { pair ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    pair.forEach { ach ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (ach.unlocked) colors.okSoft else colors.surface,
                            border = BorderStroke(
                                1.dp,
                                if (ach.unlocked) colors.ok.copy(alpha = 0.55f) else colors.line,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = if (ach.unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                    contentDescription = if (ach.unlocked) "Unlocked" else "Locked",
                                    tint = if (ach.unlocked) colors.ok else colors.muted,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ach.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (ach.unlocked) colors.fg else colors.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = ach.description,
                                        fontSize = 10.sp,
                                        color = colors.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyActivityCard(
    bars: List<DayBarEntry>,
    dailyGoal: Int,
) {
    val colors = KanjiDojoTheme.colors
    val maxCount = max(dailyGoal, bars.maxOfOrNull { it.count } ?: 1)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surface2.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp),
            ) {
                val count = bars.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.44f).coerceAtMost(28.dp.toPx())
                val chartHeight = size.height - 6.dp.toPx()

                val goalY = chartHeight * (1f - (dailyGoal.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f))
                drawLine(
                    color = colors.accent.copy(alpha = 0.55f),
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                )

                bars.forEachIndexed { idx, entry ->
                    val ratio = if (maxCount > 0) entry.count.toFloat() / maxCount.toFloat() else 0f
                    val barHeight = max(4.dp.toPx(), chartHeight * ratio)
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val top = chartHeight - barHeight

                    val barColor = when {
                        entry.count >= dailyGoal -> colors.ok
                        entry.count > 0 -> colors.indigo
                        else -> colors.line
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                bars.forEach { entry ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = entry.count.toString(),
                            style = TextStyle(
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = if (entry.isToday) FontWeight.Bold else FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                                color = if (entry.count >= dailyGoal) colors.ok else colors.fg,
                            ),
                        )
                        Text(
                            text = entry.dayLabel,
                            fontSize = 10.sp,
                            fontWeight = if (entry.isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (entry.isToday) colors.accent else colors.muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeStepper(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onDecrement,
            shape = RoundedCornerShape(10.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease $label",
                    tint = colors.fg,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = valueText,
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    color = colors.fg,
                ),
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = colors.muted,
            )
        }
        Surface(
            onClick = onIncrement,
            shape = RoundedCornerShape(10.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $label",
                    tint = colors.fg,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.fg,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.muted,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
        )
    }
}

private fun formatClock(hour: Int, minute: Int): String =
    "${hour.coerceIn(0, 23).toString().padStart(2, '0')}:${minute.coerceIn(0, 59).toString().padStart(2, '0')}"

private fun buildLastSevenDays(state: StudyState): List<DayBarEntry> {
    val today = LocalDate.now()
    val todayKey = SrsEngine.getTodayDateKey()
    return (6L downTo 0L).map { offset ->
        val date = today.minusDays(offset)
        val key = date.toString()
        val count = if (key == todayKey && state.lastReviewDate == todayKey) {
            max(state.reviewedToday, state.dailyHistory[key] ?: 0)
        } else {
            state.dailyHistory[key] ?: 0
        }
        DayBarEntry(
            dateKey = key,
            dayLabel = date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH),
            count = count,
            isToday = offset == 0L,
        )
    }
}
