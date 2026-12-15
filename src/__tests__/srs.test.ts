import { describe, expect, it } from 'vitest';
import {
  DEFAULT_EASE,
  MIN_EASE,
  formatInterval,
  getIntervalPreviews,
  getMasteryStatus,
  getTodayDateKey,
  isCardDue,
  scheduleCard,
  updateStreak,
  xpForRating,
} from '../utils/srs';

const MINUTE_MS = 60_000;
const HOUR_MS = 3_600_000;
const DAY_MS = 86_400_000;

describe('SM-2 Spaced Repetition System (srs.ts)', () => {
  const now = new Date('2026-06-15T10:00:00.000Z').getTime();

  it('resets interval and repetition count on Again (rating = 1)', () => {
    const first = scheduleCard(undefined, 3, now, 'card-1'); // 1d
    const second = scheduleCard(first, 3, now + DAY_MS, 'card-1'); // 6d
    expect(second.reps).toBe(2);
    expect(second.interval).toBe(6);

    const lapsed = scheduleCard(second, 1, now + 7 * DAY_MS, 'card-1');
    expect(lapsed.reps).toBe(0);
    expect(lapsed.interval).toBe(0);
    expect(lapsed.lapses).toBe(1);
    expect(lapsed.ease).toBe(Number((DEFAULT_EASE - 0.2).toFixed(2)));
    expect(lapsed.dueAt).toBe(now + 7 * DAY_MS + 10 * MINUTE_MS);
    expect(lapsed.lastRating).toBe(1);
  });

  it('floors ease at MIN_EASE (1.3) after repeated lapses', () => {
    let state = scheduleCard(undefined, 1, now, 'card-floor');
    for (let i = 0; i < 10; i++) {
      state = scheduleCard(state, 1, now + (i + 1) * MINUTE_MS, 'card-floor');
    }
    expect(state.ease).toBe(MIN_EASE);
    expect(state.lapses).toBe(11);
  });

  it('progresses Good (3) through 1d -> 6d -> interval * ease', () => {
    const r1 = scheduleCard(undefined, 3, now, 'card-good');
    expect(r1.reps).toBe(1);
    expect(r1.interval).toBe(1);
    expect(r1.ease).toBe(DEFAULT_EASE);
    expect(r1.dueAt).toBe(now + DAY_MS);

    const r2 = scheduleCard(r1, 3, now + DAY_MS, 'card-good');
    expect(r2.reps).toBe(2);
    expect(r2.interval).toBe(6);
    expect(r2.dueAt).toBe(now + 7 * DAY_MS);

    const r3 = scheduleCard(r2, 3, now + 7 * DAY_MS, 'card-good');
    expect(r3.reps).toBe(3);
    expect(r3.interval).toBe(15); // Math.round(6 * 2.5)
    expect(r3.dueAt).toBe(now + 22 * DAY_MS);
  });

  it('increases interval and ease on Easy (rating = 4)', () => {
    const r1 = scheduleCard(undefined, 4, now, 'card-easy');
    expect(r1.reps).toBe(1);
    expect(r1.interval).toBe(4);
    expect(r1.ease).toBe(2.65);
    expect(r1.dueAt).toBe(now + 4 * DAY_MS);

    const r2 = scheduleCard(r1, 4, now + 4 * DAY_MS, 'card-easy');
    expect(r2.reps).toBe(2);
    expect(r2.interval).toBe(8);
    expect(r2.ease).toBe(2.8);

    const r3 = scheduleCard(r2, 4, now + 8 * DAY_MS, 'card-easy');
    expect(r3.reps).toBe(3);
    expect(r3.ease).toBe(2.95);
    expect(r3.interval).toBe(Math.round(8 * 2.95 * 1.3));
    expect(r3.interval).toBeGreaterThan(r2.interval);
  });

  it('schedules Hard (rating = 2) with 12h initial step and reduced ease', () => {
    const r1 = scheduleCard(undefined, 2, now, 'card-hard');
    expect(r1.reps).toBe(1);
    expect(r1.interval).toBe(0.5);
    expect(r1.ease).toBe(2.35);
    expect(r1.dueAt).toBe(now + 12 * HOUR_MS);

    const r2 = scheduleCard(r1, 2, now + 12 * HOUR_MS, 'card-hard');
    expect(r2.reps).toBe(2);
    expect(r2.interval).toBe(1);
  });

  it('filters due cards accurately with isCardDue', () => {
    expect(isCardDue(undefined, now)).toBe(true);

    const scheduled = scheduleCard(undefined, 3, now, 'card-due'); // due at now + 1 day
    expect(isCardDue(scheduled, now)).toBe(false);
    expect(isCardDue(scheduled, now + DAY_MS - 1)).toBe(false);
    expect(isCardDue(scheduled, now + DAY_MS)).toBe(true);
    expect(isCardDue(scheduled, now + DAY_MS + 5000)).toBe(true);

    const cards = [
      { id: 'unseen', progress: undefined },
      { id: 'future', progress: scheduled },
      { id: 'due-now', progress: { ...scheduled, cardId: 'due-now', dueAt: now } },
    ];
    const dueIds = cards.filter((c) => isCardDue(c.progress, now)).map((c) => c.id);
    expect(dueIds).toEqual(['unseen', 'due-now']);
  });

  it('formats intervals and computes previews, mastery status, XP, and streaks', () => {
    expect(formatInterval(0)).toBe('10m');
    expect(formatInterval(0.5)).toBe('12h');
    expect(formatInterval(1)).toBe('1d');
    expect(formatInterval(6)).toBe('6d');
    expect(formatInterval(45)).toBe('2mo');
    expect(formatInterval(365)).toBe('1y');

    expect(getIntervalPreviews(undefined, now)).toEqual({
      1: '10m',
      2: '12h',
      3: '1d',
      4: '4d',
    });

    expect(getMasteryStatus(undefined)).toBe('new');
    const learning = scheduleCard(undefined, 3, now, 'm1');
    expect(getMasteryStatus(learning)).toBe('learning');
    const mastered = scheduleCard(learning, 3, now + DAY_MS, 'm1');
    expect(getMasteryStatus(mastered)).toBe('mastered');

    expect(xpForRating(1)).toBe(2);
    expect(xpForRating(2)).toBe(6);
    expect(xpForRating(3)).toBe(10);
    expect(xpForRating(4)).toBe(15);

    const today = getTodayDateKey(now);
    const yesterday = getTodayDateKey(now - DAY_MS);
    expect(updateStreak(null, 0, now)).toEqual({ streak: 1, activeDate: today });
    expect(updateStreak(today, 3, now)).toEqual({ streak: 3, activeDate: today });
    expect(updateStreak(yesterday, 3, now)).toEqual({ streak: 4, activeDate: today });
    expect(updateStreak('2020-01-01', 5, now)).toEqual({ streak: 1, activeDate: today });
  });
});
