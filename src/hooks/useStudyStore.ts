import { useEffect, useState } from 'react';
import { getVocabForSelection } from '../data';
import type {
  CardDirection,
  CardProgress,
  KanjiFontStyle,
  LevelFilter,
  SrsRating,
  StudyFilter,
  ThemeMode,
  VocabCard,
} from '../types/kanji';
import {
  getMasteryStatus,
  getTodayDateKey,
  isCardDue,
  scheduleCard,
  updateStreak,
  xpForRating,
} from '../utils/srs';

export const STORAGE_KEY = 'kanji-dojo-state-v1';
const ALL_CHAPTERS = Array.from({ length: 20 }, (_, i) => i + 1);
const MAX_RUSH_SCORES = 10;
const MAX_UNDO_HISTORY = 40;

export interface PersistedStudyState {
  progressMap: Record<string, CardProgress>;
  starredIds: string[];
  dailyXp: number;
  xpDate: string;
  streak: number;
  lastActiveDate: string | null;
  theme: ThemeMode;
  levelFilter: LevelFilter;
  selectedChapters: number[];
  studyFilter: StudyFilter;
  cardDirection: CardDirection;
  furiganaVisible: boolean;
  kanjiFontStyle: KanjiFontStyle;
  rushHighScores: number[];
}

export interface StudyFilterPatch {
  levelFilter?: LevelFilter;
  selectedChapters?: number[];
  studyFilter?: StudyFilter;
  cardDirection?: CardDirection;
  furiganaVisible?: boolean;
  kanjiFontStyle?: KanjiFontStyle;
}

interface UndoSnapshot {
  cardId: string;
  prevProgress: CardProgress | undefined;
  prevDailyXp: number;
  prevXpDate: string;
  prevStreak: number;
  prevLastActiveDate: string | null;
}

function getDefaultTheme(): ThemeMode {
  if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
    if (window.matchMedia('(prefers-color-scheme: dark)').matches) {
      return 'dark';
    }
  }
  return 'light';
}

function createDefaultState(): PersistedStudyState {
  return {
    progressMap: {},
    starredIds: [],
    dailyXp: 0,
    xpDate: getTodayDateKey(),
    streak: 0,
    lastActiveDate: null,
    theme: getDefaultTheme(),
    levelFilter: 'all',
    selectedChapters: [...ALL_CHAPTERS],
    studyFilter: 'due',
    cardDirection: 'jp-to-en',
    furiganaVisible: true,
    kanjiFontStyle: 'serif',
    rushHighScores: [],
  };
}

function isValidLevel(value: unknown): value is LevelFilter {
  return value === 'all' || value === 'n3' || value === 'n4';
}

function isValidStudyFilter(value: unknown): value is StudyFilter {
  return value === 'due' || value === 'all' || value === 'starred' || value === 'unseen';
}

function isValidDirection(value: unknown): value is CardDirection {
  return value === 'jp-to-en' || value === 'en-to-jp';
}

function isValidTheme(value: unknown): value is ThemeMode {
  return value === 'light' || value === 'dark';
}

function isValidKanjiFontStyle(value: unknown): value is KanjiFontStyle {
  return value === 'serif' || value === 'brush' || value === 'maru';
}

function loadPersistedState(): PersistedStudyState {
  const defaults = createDefaultState();
  if (typeof window === 'undefined' || !window.localStorage) {
    return defaults;
  }

  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return defaults;
    const parsed = JSON.parse(raw) as Partial<PersistedStudyState> | null;
    if (!parsed || typeof parsed !== 'object') return defaults;

    const today = getTodayDateKey();
    const xpDate = typeof parsed.xpDate === 'string' ? parsed.xpDate : today;
    const dailyXp =
      xpDate === today && typeof parsed.dailyXp === 'number' && Number.isFinite(parsed.dailyXp)
        ? Math.max(0, parsed.dailyXp)
        : 0;

    const selectedChapters = Array.isArray(parsed.selectedChapters)
      ? parsed.selectedChapters.filter(
          (n): n is number => typeof n === 'number' && Number.isInteger(n) && n >= 1 && n <= 20,
        )
      : defaults.selectedChapters;

    const starredIds = Array.isArray(parsed.starredIds)
      ? Array.from(new Set(parsed.starredIds.filter((id): id is string => typeof id === 'string')))
      : [];

    const rushHighScores = Array.isArray(parsed.rushHighScores)
      ? parsed.rushHighScores
          .filter((n): n is number => typeof n === 'number' && Number.isFinite(n) && n > 0)
          .sort((a, b) => b - a)
          .slice(0, MAX_RUSH_SCORES)
      : [];

    const progressMap: Record<string, CardProgress> = {};
    if (parsed.progressMap && typeof parsed.progressMap === 'object') {
      for (const [id, entry] of Object.entries(parsed.progressMap)) {
        if (
          entry &&
          typeof entry === 'object' &&
          typeof entry.reps === 'number' &&
          typeof entry.interval === 'number' &&
          typeof entry.ease === 'number' &&
          typeof entry.dueAt === 'number'
        ) {
          progressMap[id] = {
            cardId: typeof entry.cardId === 'string' ? entry.cardId : id,
            reps: entry.reps,
            interval: entry.interval,
            ease: entry.ease,
            lapses: typeof entry.lapses === 'number' ? entry.lapses : 0,
            dueAt: entry.dueAt,
            lastReviewedAt: typeof entry.lastReviewedAt === 'number' ? entry.lastReviewedAt : 0,
            lastRating:
              entry.lastRating === 1 ||
              entry.lastRating === 2 ||
              entry.lastRating === 3 ||
              entry.lastRating === 4
                ? entry.lastRating
                : 3,
          };
        }
      }
    }

    return {
      progressMap,
      starredIds,
      dailyXp,
      xpDate: today,
      streak:
        typeof parsed.streak === 'number' && Number.isFinite(parsed.streak)
          ? Math.max(0, parsed.streak)
          : 0,
      lastActiveDate: typeof parsed.lastActiveDate === 'string' ? parsed.lastActiveDate : null,
      theme: isValidTheme(parsed.theme) ? parsed.theme : defaults.theme,
      levelFilter: isValidLevel(parsed.levelFilter) ? parsed.levelFilter : defaults.levelFilter,
      selectedChapters,
      studyFilter: isValidStudyFilter(parsed.studyFilter)
        ? parsed.studyFilter
        : defaults.studyFilter,
      cardDirection: isValidDirection(parsed.cardDirection)
        ? parsed.cardDirection
        : defaults.cardDirection,
      furiganaVisible:
        typeof parsed.furiganaVisible === 'boolean'
          ? parsed.furiganaVisible
          : defaults.furiganaVisible,
      kanjiFontStyle: isValidKanjiFontStyle(parsed.kanjiFontStyle)
        ? parsed.kanjiFontStyle
        : defaults.kanjiFontStyle,
      rushHighScores,
    };
  } catch {
    return defaults;
  }
}

export function useStudyStore() {
  const [state, setState] = useState<PersistedStudyState>(loadPersistedState);
  const [undoStack, setUndoStack] = useState<UndoSnapshot[]>([]);

  useEffect(() => {
    if (typeof document !== 'undefined') {
      document.documentElement.setAttribute('data-theme', state.theme);
    }
  }, [state.theme]);

  useEffect(() => {
    if (typeof window === 'undefined' || !window.localStorage) return;
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // Ignore quota or storage security errors gracefully
    }
  }, [state]);

  const todayKey = getTodayDateKey();
  const effectiveDailyXp = state.xpDate === todayKey ? state.dailyXp : 0;

  const starredSet = new Set(state.starredIds);
  const activeDeckCards: VocabCard[] = getVocabForSelection(
    state.levelFilter,
    state.selectedChapters,
  );

  const now = Date.now();
  let dueCount = 0;
  let masteredCount = 0;
  let unseenCount = 0;
  let starredInDeckCount = 0;

  for (const card of activeDeckCards) {
    const prog = state.progressMap[card.id];
    if (isCardDue(prog, now)) dueCount += 1;
    if (!prog) unseenCount += 1;
    if (getMasteryStatus(prog) === 'mastered') masteredCount += 1;
    if (starredSet.has(card.id)) starredInDeckCount += 1;
  }

  const studyQueue: VocabCard[] = activeDeckCards.filter((card) => {
    const prog = state.progressMap[card.id];
    switch (state.studyFilter) {
      case 'due':
        return isCardDue(prog, now);
      case 'starred':
        return starredSet.has(card.id);
      case 'unseen':
        return !prog;
      case 'all':
        return true;
    }
  });

  function rateCard(cardId: string, rating: SrsRating): CardProgress {
    const timestamp = Date.now();
    const today = getTodayDateKey(timestamp);
    const nextProgress = scheduleCard(state.progressMap[cardId], rating, timestamp, cardId);
    const earnedXp = xpForRating(rating);

    const snapshot: UndoSnapshot = {
      cardId,
      prevProgress: state.progressMap[cardId],
      prevDailyXp: state.dailyXp,
      prevXpDate: state.xpDate,
      prevStreak: state.streak,
      prevLastActiveDate: state.lastActiveDate,
    };

    setUndoStack((prev) => [...prev.slice(-(MAX_UNDO_HISTORY - 1)), snapshot]);
    setState((prev) => {
      const baseXp = prev.xpDate === today ? prev.dailyXp : 0;
      const updatedProgress = scheduleCard(prev.progressMap[cardId], rating, timestamp, cardId);
      const nextStreak = updateStreak(prev.lastActiveDate, prev.streak, timestamp);
      return {
        ...prev,
        progressMap: {
          ...prev.progressMap,
          [cardId]: updatedProgress,
        },
        dailyXp: baseXp + earnedXp,
        xpDate: today,
        streak: nextStreak.streak,
        lastActiveDate: nextStreak.activeDate,
      };
    });

    return nextProgress;
  }

  function undoLastRating(): string | null {
    const last = undoStack[undoStack.length - 1];
    if (!last) return null;

    setUndoStack((prev) => prev.slice(0, -1));
    setState((prev) => {
      const nextProgressMap = { ...prev.progressMap };
      if (last.prevProgress) {
        nextProgressMap[last.cardId] = last.prevProgress;
      } else {
        delete nextProgressMap[last.cardId];
      }
      return {
        ...prev,
        progressMap: nextProgressMap,
        dailyXp: last.prevDailyXp,
        xpDate: last.prevXpDate,
        streak: last.prevStreak,
        lastActiveDate: last.prevLastActiveDate,
      };
    });

    return last.cardId;
  }

  function toggleStar(cardId: string): void {
    setState((prev) => {
      const exists = prev.starredIds.includes(cardId);
      return {
        ...prev,
        starredIds: exists
          ? prev.starredIds.filter((id) => id !== cardId)
          : [...prev.starredIds, cardId],
      };
    });
  }

  function setFilter(patch: StudyFilterPatch): void {
    setState((prev) => ({
      ...prev,
      ...(patch.levelFilter !== undefined ? { levelFilter: patch.levelFilter } : {}),
      ...(patch.selectedChapters !== undefined
        ? {
            selectedChapters: Array.from(new Set(patch.selectedChapters)).sort((a, b) => a - b),
          }
        : {}),
      ...(patch.studyFilter !== undefined ? { studyFilter: patch.studyFilter } : {}),
      ...(patch.cardDirection !== undefined ? { cardDirection: patch.cardDirection } : {}),
      ...(patch.furiganaVisible !== undefined ? { furiganaVisible: patch.furiganaVisible } : {}),
      ...(patch.kanjiFontStyle !== undefined ? { kanjiFontStyle: patch.kanjiFontStyle } : {}),
    }));
  }

  function toggleChapter(chapterNo: number): void {
    setState((prev) => {
      const exists = prev.selectedChapters.includes(chapterNo);
      const next = exists
        ? prev.selectedChapters.filter((n) => n !== chapterNo)
        : [...prev.selectedChapters, chapterNo].sort((a, b) => a - b);
      return {
        ...prev,
        selectedChapters: next,
      };
    });
  }

  function setTheme(theme: ThemeMode): void {
    setState((prev) => ({ ...prev, theme }));
  }

  function toggleTheme(): void {
    setState((prev) => ({ ...prev, theme: prev.theme === 'light' ? 'dark' : 'light' }));
  }

  function addXp(amount: number): void {
    if (!Number.isFinite(amount) || amount <= 0) return;
    const timestamp = Date.now();
    const today = getTodayDateKey(timestamp);
    setState((prev) => {
      const baseXp = prev.xpDate === today ? prev.dailyXp : 0;
      const nextStreak = updateStreak(prev.lastActiveDate, prev.streak, timestamp);
      return {
        ...prev,
        dailyXp: baseXp + Math.round(amount),
        xpDate: today,
        streak: nextStreak.streak,
        lastActiveDate: nextStreak.activeDate,
      };
    });
  }

  function recordRushScore(score: number): void {
    if (!Number.isFinite(score) || score <= 0) return;
    const rounded = Math.round(score);
    setState((prev) => ({
      ...prev,
      rushHighScores: [...prev.rushHighScores, rounded]
        .sort((a, b) => b - a)
        .slice(0, MAX_RUSH_SCORES),
    }));
  }

  function resetProgress(): void {
    setUndoStack([]);
    setState((prev) => ({
      ...prev,
      progressMap: {},
      dailyXp: 0,
      xpDate: getTodayDateKey(),
      streak: 0,
      lastActiveDate: null,
      rushHighScores: [],
    }));
  }

  return {
    // State
    progressMap: state.progressMap,
    starredIds: state.starredIds,
    starredSet,
    dailyXp: effectiveDailyXp,
    streak: state.streak,
    theme: state.theme,
    levelFilter: state.levelFilter,
    selectedChapters: state.selectedChapters,
    studyFilter: state.studyFilter,
    cardDirection: state.cardDirection,
    furiganaVisible: state.furiganaVisible,
    kanjiFontStyle: state.kanjiFontStyle,
    rushHighScores: state.rushHighScores,
    bestRushScore: state.rushHighScores[0] ?? 0,
    canUndo: undoStack.length > 0,

    // Derived queues & counts
    activeDeckCards,
    studyQueue,
    dueCount,
    masteredCount,
    unseenCount,
    starredInDeckCount,

    // Actions
    rateCard,
    undoLastRating,
    toggleStar,
    setFilter,
    toggleChapter,
    setTheme,
    toggleTheme,
    addXp,
    recordRushScore,
    resetProgress,
  };
}

export type StudyStore = ReturnType<typeof useStudyStore>;
