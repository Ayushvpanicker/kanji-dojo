package com.kanjidojo.app

import com.kanjidojo.app.data.MasteryStatus
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.SrsRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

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
}
