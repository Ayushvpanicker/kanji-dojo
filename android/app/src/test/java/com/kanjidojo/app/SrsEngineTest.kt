package com.kanjidojo.app

import com.kanjidojo.app.data.MasteryStatus
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.SrsRating
import com.kanjidojo.app.data.StudyPreferences
import com.kanjidojo.app.data.StudyState
import com.kanjidojo.app.notifications.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class SrsEngineTest {
    private val minuteMs = 60_000L
    private val hourMs = 3_600_000L
    private val dayMs = 86_400_000L
    private val baseNow = 1_781_517_600_000L // 2026-06-15T10:00:00Z
    private val utcZone = ZoneId.of("UTC")

    @Test
    fun againResetsIntervalAndRepsAndIncrementsLapses() {
        val first = SrsEngine.scheduleCard(null, SrsRating.GOOD, baseNow, "card-1")
        val second = SrsEngine.scheduleCard(first, SrsRating.GOOD, baseNow + dayMs, "card-1")
        assertEquals(2, second.reps)
        assertEquals(6.0, second.interval, 0.001)

        val lapsed = SrsEngine.scheduleCard(second, SrsRating.AGAIN, baseNow + 7L * dayMs, "card-1")
        assertEquals(0, lapsed.reps)
        assertEquals(0.0, lapsed.interval, 0.001)
        assertEquals(1, lapsed.lapses)
        assertEquals(2.3, lapsed.ease, 0.001)
        assertEquals(baseNow + 7L * dayMs + 10L * minuteMs, lapsed.dueAt)
        assertEquals(SrsRating.AGAIN, lapsed.lastRating)
    }

    @Test
    fun repeatedLapsesFloorEaseAtMinEase() {
        var state = SrsEngine.scheduleCard(null, SrsRating.AGAIN, baseNow, "card-floor")
        for (i in 1..10) {
            state = SrsEngine.scheduleCard(state, SrsRating.AGAIN, baseNow + i * minuteMs, "card-floor")
        }
        assertEquals(SrsEngine.MIN_EASE, state.ease, 0.001)
        assertEquals(11, state.lapses)
    }

    @Test
    fun easyIncreasesIntervalAndEase() {
        val r1 = SrsEngine.scheduleCard(null, SrsRating.EASY, baseNow, "card-easy")
        assertEquals(1, r1.reps)
        assertEquals(4.0, r1.interval, 0.001)
        assertEquals(2.65, r1.ease, 0.001)
        assertEquals(baseNow + 4L * dayMs, r1.dueAt)

        val r2 = SrsEngine.scheduleCard(r1, SrsRating.EASY, baseNow + 4L * dayMs, "card-easy")
        assertEquals(2, r2.reps)
        assertEquals(8.0, r2.interval, 0.001)
        assertEquals(2.8, r2.ease, 0.001)

        val r3 = SrsEngine.scheduleCard(r2, SrsRating.EASY, baseNow + 8L * dayMs, "card-easy")
        assertEquals(3, r3.reps)
        assertEquals(2.95, r3.ease, 0.001)
        assertEquals(31.0, r3.interval, 0.001)
        assertTrue(r3.interval > r2.interval)
    }

    @Test
    fun goodAndHardFollowSm2Schedule() {
        val g1 = SrsEngine.scheduleCard(null, SrsRating.GOOD, baseNow, "card-good")
        val g2 = SrsEngine.scheduleCard(g1, SrsRating.GOOD, baseNow + dayMs, "card-good")
        val g3 = SrsEngine.scheduleCard(g2, SrsRating.GOOD, baseNow + 7L * dayMs, "card-good")
        assertEquals(1.0, g1.interval, 0.001)
        assertEquals(6.0, g2.interval, 0.001)
        assertEquals(15.0, g3.interval, 0.001)

        val h1 = SrsEngine.scheduleCard(null, SrsRating.HARD, baseNow, "card-hard")
        assertEquals(1, h1.reps)
        assertEquals(0.5, h1.interval, 0.001)
        assertEquals(2.35, h1.ease, 0.001)
        assertEquals(baseNow + 12L * hourMs, h1.dueAt)

        val h2 = SrsEngine.scheduleCard(h1, SrsRating.HARD, baseNow + 12L * hourMs, "card-hard")
        assertEquals(2, h2.reps)
        assertEquals(1.0, h2.interval, 0.001)
    }

    @Test
    fun dueFilteringAndIntervalFormattingWork() {
        assertTrue(SrsEngine.isCardDue(null, baseNow))

        val scheduled = SrsEngine.scheduleCard(null, SrsRating.GOOD, baseNow, "card-due")
        assertFalse(SrsEngine.isCardDue(scheduled, baseNow))
        assertFalse(SrsEngine.isCardDue(scheduled, baseNow + dayMs - 1L))
        assertTrue(SrsEngine.isCardDue(scheduled, baseNow + dayMs))
        assertTrue(SrsEngine.isCardDue(scheduled, baseNow + dayMs + 5_000L))

        assertEquals("10m", SrsEngine.formatInterval(0.0))
        assertEquals("12h", SrsEngine.formatInterval(0.5))
        assertEquals("1d", SrsEngine.formatInterval(1.0))
        assertEquals("6d", SrsEngine.formatInterval(6.0))
        assertEquals("2mo", SrsEngine.formatInterval(45.0))
        assertEquals("1y", SrsEngine.formatInterval(365.0))

        val previews = SrsEngine.getIntervalPreviews(null, baseNow)
        assertEquals("10m", previews[SrsRating.AGAIN])
        assertEquals("12h", previews[SrsRating.HARD])
        assertEquals("1d", previews[SrsRating.GOOD])
        assertEquals("4d", previews[SrsRating.EASY])
    }

    @Test
    fun masteryStatusXpAndStreakLogicWork() {
        assertEquals(MasteryStatus.NEW, SrsEngine.getMasteryStatus(null))
        val learning = SrsEngine.scheduleCard(null, SrsRating.GOOD, baseNow, "m1")
        assertEquals(MasteryStatus.LEARNING, SrsEngine.getMasteryStatus(learning))
        val mastered = SrsEngine.scheduleCard(learning, SrsRating.GOOD, baseNow + dayMs, "m1")
        assertEquals(MasteryStatus.MASTERED, SrsEngine.getMasteryStatus(mastered))

        assertEquals(2, SrsEngine.xpForRating(SrsRating.AGAIN))
        assertEquals(6, SrsEngine.xpForRating(SrsRating.HARD))
        assertEquals(10, SrsEngine.xpForRating(SrsRating.GOOD))
        assertEquals(15, SrsEngine.xpForRating(SrsRating.EASY))

        val today = SrsEngine.getTodayDateKey(baseNow, utcZone)
        val yesterday = SrsEngine.getTodayDateKey(baseNow - dayMs, utcZone)
        assertEquals(
            SrsEngine.StreakUpdate(streak = 1, activeDate = today),
            SrsEngine.updateStreak(null, 0, baseNow, utcZone),
        )
        assertEquals(
            SrsEngine.StreakUpdate(streak = 3, activeDate = today),
            SrsEngine.updateStreak(today, 3, baseNow, utcZone),
        )
        assertEquals(
            SrsEngine.StreakUpdate(streak = 4, activeDate = today),
            SrsEngine.updateStreak(yesterday, 3, baseNow, utcZone),
        )
        assertEquals(
            SrsEngine.StreakUpdate(streak = 1, activeDate = today),
            SrsEngine.updateStreak("2020-01-01", 5, baseNow, utcZone),
        )
    }

    @Test
    fun recordDailyReviewHandlesSameDayRolloverAndSevenDayWindow() {
        val defaultZone = ZoneId.systemDefault()
        val day1Morning = ZonedDateTime.of(2026, 6, 10, 9, 0, 0, 0, defaultZone).toInstant().toEpochMilli()
        val day1Evening = ZonedDateTime.of(2026, 6, 10, 21, 0, 0, 0, defaultZone).toInstant().toEpochMilli()

        var state = StudyPreferences.recordDailyReview(StudyState(), day1Morning)
        val day1Key = SrsEngine.getTodayDateKey(day1Morning, defaultZone)
        assertEquals(1, state.reviewedToday)
        assertEquals(day1Key, state.lastReviewDate)
        assertEquals(1, state.dailyHistory[day1Key])

        state = StudyPreferences.recordDailyReview(state, day1Evening)
        assertEquals(2, state.reviewedToday)
        assertEquals(2, state.dailyHistory[day1Key])

        // Step forward across 8 more consecutive days to verify day rollover reset & 7-day rolling cap
        for (offset in 1L..8L) {
            val dayMillis = ZonedDateTime.of(2026, 6, 10, 12, 0, 0, 0, defaultZone)
                .plusDays(offset)
                .toInstant()
                .toEpochMilli()
            state = StudyPreferences.recordDailyReview(state, dayMillis)
            assertEquals(1, state.reviewedToday)
            assertEquals(SrsEngine.getTodayDateKey(dayMillis, defaultZone), state.lastReviewDate)
        }

        // 2 reviews on day1 + 8 reviews on subsequent days = 10 all-time reviews across day rollovers
        assertEquals(10, state.totalReviewsAllTime)

        assertEquals(7, state.dailyHistory.size)
        assertFalse(state.dailyHistory.containsKey(day1Key))
        val day2Key = SrsEngine.getTodayDateKey(
            ZonedDateTime.of(2026, 6, 11, 12, 0, 0, 0, defaultZone).toInstant().toEpochMilli(),
            defaultZone,
        )
        assertFalse(state.dailyHistory.containsKey(day2Key))
        val latestKey = SrsEngine.getTodayDateKey(
            ZonedDateTime.of(2026, 6, 18, 12, 0, 0, 0, defaultZone).toInstant().toEpochMilli(),
            defaultZone,
        )
        assertEquals(1, state.dailyHistory[latestKey])
    }

    @Test
    fun reminderInitialDelaySchedulesFutureTodayOrRollsOverToTomorrow() {
        val nowMillis = ZonedDateTime.of(2026, 6, 15, 14, 30, 0, 0, utcZone).toInstant().toEpochMilli()

        // Target 20:00 today -> 5h 30m later
        val laterTodayDelay = ReminderScheduler.computeInitialDelayMillis(20, 0, nowMillis, utcZone)
        assertEquals(5L * hourMs + 30L * minuteMs, laterTodayDelay)

        // Target 14:30 (already reached) -> rolls over 24h to tomorrow
        val exactNowDelay = ReminderScheduler.computeInitialDelayMillis(14, 30, nowMillis, utcZone)
        assertEquals(24L * hourMs, exactNowDelay)

        // Target 08:00 (already passed today) -> 17h 30m later (next day 08:00)
        val nextDayDelay = ReminderScheduler.computeInitialDelayMillis(8, 0, nowMillis, utcZone)
        assertEquals(17L * hourMs + 30L * minuteMs, nextDayDelay)
    }

    @Test
    fun computeDojoRankProgressesThroughAllSixRanks() {
        val apprentice = StudyPreferences.computeDojoRank(masteredCount = 0, totalReviews = 0)
        assertEquals("見習い", apprentice.titleJp)
        assertEquals("Apprentice", apprentice.titleEn)
        assertEquals(0, apprentice.minScore)
        assertEquals(20, apprentice.nextMinScore)

        val shodan = StudyPreferences.computeDojoRank(masteredCount = 2, totalReviews = 0)
        assertEquals("初段", shodan.titleJp)
        assertEquals("Shodan", shodan.titleEn)
        assertEquals(20, shodan.minScore)
        assertEquals(75, shodan.nextMinScore)

        val nidan = StudyPreferences.computeDojoRank(masteredCount = 5, totalReviews = 25)
        assertEquals("二段", nidan.titleJp)
        assertEquals("Nidan", nidan.titleEn)
        assertEquals(75, nidan.minScore)
        assertEquals(180, nidan.nextMinScore)

        val shihan = StudyPreferences.computeDojoRank(masteredCount = 10, totalReviews = 80)
        assertEquals("師範", shihan.titleJp)
        assertEquals("Shihan", shihan.titleEn)
        assertEquals(180, shihan.minScore)
        assertEquals(350, shihan.nextMinScore)

        val tatsujin = StudyPreferences.computeDojoRank(masteredCount = 25, totalReviews = 100)
        assertEquals("達人", tatsujin.titleJp)
        assertEquals("Tatsujin", tatsujin.titleEn)
        assertEquals(350, tatsujin.minScore)
        assertEquals(600, tatsujin.nextMinScore)

        val meijin = StudyPreferences.computeDojoRank(masteredCount = 50, totalReviews = 100)
        assertEquals("名人", meijin.titleJp)
        assertEquals("Meijin", meijin.titleEn)
        assertEquals(600, meijin.minScore)
        assertEquals(null, meijin.nextMinScore)
    }

    @Test
    fun evaluateAchievementsUnlocksMilestonesAccurately() {
        val fresh = StudyPreferences.evaluateAchievements(
            state = StudyState(),
            masteredCount = 0,
            bestRushScore = 0,
        )
        assertEquals(6, fresh.size)
        assertTrue(fresh.none { it.unlocked })

        val midUnlocked = StudyPreferences.evaluateAchievements(
            state = StudyState(totalReviewsAllTime = 50, streak = 3),
            masteredCount = 10,
            bestRushScore = 100,
        ).associateBy { it.id }

        assertTrue(midUnlocked.getValue("first_review").unlocked)
        assertTrue(midUnlocked.getValue("streak_3").unlocked)
        assertTrue(midUnlocked.getValue("reviews_50").unlocked)
        assertTrue(midUnlocked.getValue("rush_ace").unlocked)
        assertTrue(midUnlocked.getValue("master_10").unlocked)
        assertFalse(midUnlocked.getValue("master_50").unlocked)

        val allUnlocked = StudyPreferences.evaluateAchievements(
            state = StudyState(totalReviewsAllTime = 50, streak = 3),
            masteredCount = 50,
            bestRushScore = 120,
        )
        assertTrue(allUnlocked.all { it.unlocked })
    }
}
