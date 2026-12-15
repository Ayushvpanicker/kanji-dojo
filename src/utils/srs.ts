import type { CardProgress, MasteryStatus, SrsRating } from '../types/kanji';

export const DEFAULT_EASE = 2.5;
export const MIN_EASE = 1.3;
const MINUTE_MS = 60_000;
const HOUR_MS = 3_600_000;
const DAY_MS = 86_400_000;
const RELEARN_DELAY_MS = 10 * MINUTE_MS;

export const RATING_LABELS: Record<SrsRating, { label: string; shortcut: string }> = {
  1: { label: 'Again', shortcut: '1' },
  2: { label: 'Hard', shortcut: '2' },
  3: { label: 'Good', shortcut: '3' },
  4: { label: 'Easy', shortcut: '4' },
};

/**
 * Computes the next SM-2 SRS state for a vocabulary card given a rating (1=Again, 2=Hard, 3=Good, 4=Easy).
 */
export function scheduleCard(
  prev: CardProgress | undefined,
  rating: SrsRating,
  now: number = Date.now(),
  cardId: string = prev?.cardId ?? '',
): CardProgress {
  const prevReps = prev?.reps ?? 0;
  const prevInterval = prev?.interval ?? 0;
  const prevEase = prev?.ease ?? DEFAULT_EASE;
  const prevLapses = prev?.lapses ?? 0;

  let reps = prevReps;
  let interval = prevInterval;
  let ease = prevEase;
  let lapses = prevLapses;
  let dueAt = now;

  switch (rating) {
    case 1: {
      // Again: reset repetition streak & interval, penalize ease
      reps = 0;
      interval = 0;
      lapses = prevLapses + 1;
      ease = Math.max(MIN_EASE, Number((prevEase - 0.2).toFixed(2)));
      dueAt = now + RELEARN_DELAY_MS;
      break;
    }
    case 2: {
      // Hard: short interval step and slight ease reduction
      ease = Math.max(MIN_EASE, Number((prevEase - 0.15).toFixed(2)));
      if (prevReps === 0) {
        interval = 0.5;
        reps = 1;
        dueAt = now + 12 * HOUR_MS;
      } else if (prevReps === 1) {
        interval = 1;
        reps = 2;
        dueAt = now + DAY_MS;
      } else {
        interval = Math.max(1, Math.round(prevInterval * 1.2));
        reps = prevReps + 1;
        dueAt = now + interval * DAY_MS;
      }
      break;
    }
    case 3: {
      // Good: standard SM-2 progression (1d -> 6d -> interval * ease)
      if (prevReps === 0) {
        interval = 1;
        reps = 1;
      } else if (prevReps === 1) {
        interval = 6;
        reps = 2;
      } else {
        interval = Math.max(prevInterval + 1, Math.round(prevInterval * prevEase));
        reps = prevReps + 1;
      }
      dueAt = now + interval * DAY_MS;
      break;
    }
    case 4: {
      // Easy: boost ease and apply 1.3x bonus on mature intervals
      ease = Number((prevEase + 0.15).toFixed(2));
      if (prevReps === 0) {
        interval = 4;
        reps = 1;
      } else if (prevReps === 1) {
        interval = 8;
        reps = 2;
      } else {
        interval = Math.max(prevInterval + 2, Math.round(prevInterval * ease * 1.3));
        reps = prevReps + 1;
      }
      dueAt = now + interval * DAY_MS;
      break;
    }
  }

  return {
    cardId,
    reps,
    interval,
    ease,
    lapses,
    dueAt,
    lastReviewedAt: now,
    lastRating: rating,
  };
}

/**
 * Formats an SRS interval (in days, with 0 representing the 10-minute relearning step).
 */
export function formatInterval(intervalDays: number): string {
  if (intervalDays <= 0) return '10m';
  if (intervalDays < 1) {
    const hours = Math.max(1, Math.round(intervalDays * 24));
    return `${hours}h`;
  }
  if (intervalDays < 30) {
    return `${Math.round(intervalDays)}d`;
  }
  if (intervalDays < 365) {
    const months = Math.max(1, Math.round(intervalDays / 30));
    return `${months}mo`;
  }
  const years = (intervalDays / 365).toFixed(1).replace(/\.0$/, '');
  return `${years}y`;
}

/**
 * Returns formatted next-interval labels for all 4 rating buttons.
 */
export function getIntervalPreviews(
  prev: CardProgress | undefined,
  now: number = Date.now(),
): Record<SrsRating, string> {
  return {
    1: formatInterval(scheduleCard(prev, 1, now).interval),
    2: formatInterval(scheduleCard(prev, 2, now).interval),
    3: formatInterval(scheduleCard(prev, 3, now).interval),
    4: formatInterval(scheduleCard(prev, 4, now).interval),
  };
}

/**
 * Returns true if the card has never been reviewed or its scheduled review timestamp has arrived.
 */
export function isCardDue(progress: CardProgress | undefined, now: number = Date.now()): boolean {
  if (!progress) return true;
  return progress.dueAt <= now;
}

/**
 * Categorizes a card's mastery state for badges and chapter progress bars.
 */
export function getMasteryStatus(progress: CardProgress | undefined): MasteryStatus {
  if (!progress) return 'new';
  if (progress.reps >= 2 && progress.interval >= 6) return 'mastered';
  return 'learning';
}

/**
 * Returns XP awarded for a flashcard rating.
 */
export function xpForRating(rating: SrsRating): number {
  switch (rating) {
    case 1:
      return 2;
    case 2:
      return 6;
    case 3:
      return 10;
    case 4:
      return 15;
  }
}

/**
 * Returns a YYYY-MM-DD key in local time for daily streak tracking.
 */
export function getTodayDateKey(now: number = Date.now()): string {
  const d = new Date(now);
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

/**
 * Updates daily streak given the previous active YYYY-MM-DD date and current streak count.
 */
export function updateStreak(
  lastActiveDate: string | null,
  currentStreak: number,
  now: number = Date.now(),
): { streak: number; activeDate: string } {
  const today = getTodayDateKey(now);
  if (lastActiveDate === today) {
    return { streak: Math.max(1, currentStreak), activeDate: today };
  }
  const yesterday = getTodayDateKey(now - DAY_MS);
  if (lastActiveDate === yesterday) {
    return { streak: currentStreak + 1, activeDate: today };
  }
  return { streak: 1, activeDate: today };
}
