package com.kanjidojo.app.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

object SrsEngine {
    const val DEFAULT_EASE = 2.5
    const val MIN_EASE = 1.3

    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 86_400_000L
    private const val RELEARN_DELAY_MS = 10L * MINUTE_MS
    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    data class StreakUpdate(
        val streak: Int,
        val activeDate: String,
    )

    fun scheduleCard(
        prev: CardProgress?,
        rating: SrsRating,
        now: Long = System.currentTimeMillis(),
        cardId: String = prev?.cardId ?: "",
    ): CardProgress {
        val prevReps = prev?.reps ?: 0
        val prevInterval = prev?.interval ?: 0.0
        val prevEase = prev?.ease ?: DEFAULT_EASE
        val prevLapses = prev?.lapses ?: 0

        var reps = prevReps
        var interval = prevInterval
        var ease = prevEase
        var lapses = prevLapses
        val dueAt: Long

        when (rating) {
            SrsRating.AGAIN -> {
                reps = 0
                interval = 0.0
                lapses = prevLapses + 1
                ease = max(MIN_EASE, roundTwoDecimals(prevEase - 0.2))
                dueAt = now + RELEARN_DELAY_MS
            }
            SrsRating.HARD -> {
                ease = max(MIN_EASE, roundTwoDecimals(prevEase - 0.15))
                if (prevReps == 0) {
                    interval = 0.5
                    reps = 1
                    dueAt = now + 12L * HOUR_MS
                } else if (prevReps == 1) {
                    interval = 1.0
                    reps = 2
                    dueAt = now + DAY_MS
                } else {
                    interval = max(1.0, jsRound(prevInterval * 1.2))
                    reps = prevReps + 1
                    dueAt = now + (interval * DAY_MS).toLong()
                }
            }
            SrsRating.GOOD -> {
                if (prevReps == 0) {
                    interval = 1.0
                    reps = 1
                } else if (prevReps == 1) {
                    interval = 6.0
                    reps = 2
                } else {
                    interval = max(prevInterval + 1.0, jsRound(prevInterval * prevEase))
                    reps = prevReps + 1
                }
                dueAt = now + (interval * DAY_MS).toLong()
            }
            SrsRating.EASY -> {
                ease = roundTwoDecimals(prevEase + 0.15)
                if (prevReps == 0) {
                    interval = 4.0
                    reps = 1
                } else if (prevReps == 1) {
                    interval = 8.0
                    reps = 2
                } else {
                    interval = max(prevInterval + 2.0, jsRound(prevInterval * ease * 1.3))
                    reps = prevReps + 1
                }
                dueAt = now + (interval * DAY_MS).toLong()
            }
        }

        return CardProgress(
            cardId = cardId,
            reps = reps,
            interval = interval,
            ease = ease,
            lapses = lapses,
            dueAt = dueAt,
            lastReviewedAt = now,
            lastRating = rating,
        )
    }

    fun formatInterval(intervalDays: Double): String {
        if (intervalDays <= 0.0) return "10m"
        if (intervalDays < 1.0) {
            val hours = max(1, jsRound(intervalDays * 24.0).toInt())
            return "${hours}h"
        }
        if (intervalDays < 30.0) {
            return "${jsRound(intervalDays).toInt()}d"
        }
        if (intervalDays < 365.0) {
            val months = max(1, jsRound(intervalDays / 30.0).toInt())
            return "${months}mo"
        }
        val yearsTenths = jsRound((intervalDays / 365.0) * 10.0) / 10.0
        val yearsText = if (yearsTenths % 1.0 == 0.0) {
            yearsTenths.toInt().toString()
        } else {
            yearsTenths.toString()
        }
        return "${yearsText}y"
    }

    fun getIntervalPreviews(
        prev: CardProgress?,
        now: Long = System.currentTimeMillis(),
    ): Map<SrsRating, String> = mapOf(
        SrsRating.AGAIN to formatInterval(scheduleCard(prev, SrsRating.AGAIN, now).interval),
        SrsRating.HARD to formatInterval(scheduleCard(prev, SrsRating.HARD, now).interval),
        SrsRating.GOOD to formatInterval(scheduleCard(prev, SrsRating.GOOD, now).interval),
        SrsRating.EASY to formatInterval(scheduleCard(prev, SrsRating.EASY, now).interval),
    )

    fun isCardDue(
        progress: CardProgress?,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        if (progress == null) return true
        return progress.dueAt <= now
    }

    fun getMasteryStatus(progress: CardProgress?): MasteryStatus {
        if (progress == null) return MasteryStatus.NEW
        if (progress.reps >= 2 && progress.interval >= 6.0) return MasteryStatus.MASTERED
        return MasteryStatus.LEARNING
    }

    fun xpForRating(rating: SrsRating): Int = when (rating) {
        SrsRating.AGAIN -> 2
        SrsRating.HARD -> 6
        SrsRating.GOOD -> 10
        SrsRating.EASY -> 15
    }

    fun getTodayDateKey(
        now: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String = Instant.ofEpochMilli(now).atZone(zoneId).toLocalDate().format(DATE_FORMATTER)

    fun updateStreak(
        lastActiveDate: String?,
        currentStreak: Int,
        now: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): StreakUpdate {
        val today = getTodayDateKey(now, zoneId)
        if (lastActiveDate == today) {
            return StreakUpdate(streak = max(1, currentStreak), activeDate = today)
        }
        val yesterday = getTodayDateKey(now - DAY_MS, zoneId)
        if (lastActiveDate == yesterday) {
            return StreakUpdate(streak = currentStreak + 1, activeDate = today)
        }
        return StreakUpdate(streak = 1, activeDate = today)
    }

    private fun jsRound(value: Double): Double = floor(value + 0.5)

    private fun roundTwoDecimals(value: Double): Double = round(value * 100.0) / 100.0
}
