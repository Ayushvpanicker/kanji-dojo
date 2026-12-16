import { useEffect, useRef, useState } from 'react';
import {
  animate,
  AnimatePresence,
  motion,
  useMotionValue,
  useReducedMotion,
  useTransform,
} from 'framer-motion';
import {
  ArrowLeftRight,
  Award,
  ChevronLeft,
  ChevronRight,
  Eye,
  EyeOff,
  HelpCircle,
  RotateCcw,
  Sparkles,
  Star,
  Undo2,
  Volume2,
} from 'lucide-react';
import { getKanjiEntry } from '../../data';
import type {
  CardDirection,
  CardProgress,
  JlptLevel,
  KanjiFontStyle,
  MascotMessage,
  MascotMood,
  SrsRating,
  StudyFilter,
  VocabCard,
} from '../../types/kanji';
import { getIntervalPreviews, getMasteryStatus, RATING_LABELS } from '../../utils/srs';

export interface FlashcardStageProps {
  activeDeckCards: VocabCard[];
  studyQueue: VocabCard[];
  studyFilter: StudyFilter;
  progressMap: Record<string, CardProgress>;
  starredSet: Set<string>;
  cardDirection: CardDirection;
  furiganaVisible: boolean;
  kanjiFontStyle?: KanjiFontStyle;
  canUndo: boolean;
  shortcutsDisabled?: boolean;
  onRateCard: (cardId: string, rating: SrsRating) => void;
  onUndo: () => string | null;
  onToggleStar: (cardId: string) => void;
  onToggleFurigana: () => void;
  onChangeDirection: (direction: CardDirection) => void;
  onChangeFontStyle?: (style: KanjiFontStyle) => void;
  onSelectStudyFilter: (filter: StudyFilter) => void;
  onInspectKanji: (kanji: string, preferredLevel?: JlptLevel) => void;
  onSpeak: (text: string) => void;
  onMoodChange?: (mood: MascotMood, message?: MascotMessage) => void;
}

const M3_EASE = [0.05, 0.7, 0.1, 1.0] as const;
const SWIPE_LOCK_PX = 8;
const SWIPE_THRESHOLD_PX = 90;
const SWIPE_VELOCITY_PX_MS = 0.45;

const FONT_STYLE_CLASSES: Record<KanjiFontStyle, string> = {
  serif: 'font-serif',
  brush: 'font-brush',
  maru: 'font-maru',
};

const FONT_OPTIONS: { id: KanjiFontStyle; jp: string; label: string }[] = [
  { id: 'serif', jp: '明朝', label: 'Mincho' },
  { id: 'brush', jp: '筆', label: 'Brush' },
  { id: 'maru', jp: '丸', label: 'Maru' },
];

const HANKO_RATING_STAMPS: Record<SrsRating, { kanji: string; label: string; colorClass: string }> = {
  1: { kanji: '再', label: 'Again', colorClass: 'border-accent text-accent bg-accent-soft' },
  2: { kanji: '難', label: 'Hard', colorClass: 'border-warn text-warn bg-surface' },
  3: { kanji: '良', label: 'Good', colorClass: 'border-ok text-ok bg-ok-soft' },
  4: { kanji: '優', label: 'Easy', colorClass: 'border-indigo text-indigo bg-indigo-soft' },
};

const RATING_STYLES: Record<SrsRating, string> = {
  1: 'border-accent/45 bg-accent-soft text-accent hover:bg-accent hover:text-white',
  2: 'border-warn/45 bg-surface text-warn hover:bg-warn hover:text-white',
  3: 'border-ok/45 bg-ok-soft text-ok hover:bg-ok hover:text-white',
  4: 'border-indigo/45 bg-indigo-soft text-indigo hover:bg-indigo hover:text-white',
};

function renderHighlightedSentence(sentence: string, word: string) {
  if (!sentence) return null;

  const exactIdx = sentence.indexOf(word);
  if (exactIdx !== -1) {
    return (
      <>
        {sentence.slice(0, exactIdx)}
        <strong className="font-bold text-accent">{word}</strong>
        {sentence.slice(exactIdx + word.length)}
      </>
    );
  }

  // Fallback for conjugated verbs/adjectives: match longest kanji-containing prefix + trailing kana
  const kanjiPrefix = word.match(/^[\u4e00-\u9faf\u3400-\u4dbf々]+/)?.[0];
  if (kanjiPrefix) {
    const escaped = kanjiPrefix.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const regex = new RegExp(`${escaped}[ぁ-ん]*`);
    const match = regex.exec(sentence);
    if (match && match.index !== undefined) {
      return (
        <>
          {sentence.slice(0, match.index)}
          <strong className="font-bold text-accent">{match[0]}</strong>
          {sentence.slice(match.index + match[0].length)}
        </>
      );
    }
  }

  return sentence;
}

function isEditableTarget(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) return false;
  const tag = target.tagName;
  return (
    tag === 'INPUT' ||
    tag === 'TEXTAREA' ||
    tag === 'SELECT' ||
    target.isContentEditable
  );
}

export function FlashcardStage({
  activeDeckCards,
  studyQueue,
  studyFilter,
  progressMap,
  starredSet,
  cardDirection,
  furiganaVisible,
  kanjiFontStyle,
  canUndo,
  shortcutsDisabled = false,
  onRateCard,
  onUndo,
  onToggleStar,
  onToggleFurigana,
  onChangeDirection,
  onChangeFontStyle,
  onSelectStudyFilter,
  onInspectKanji,
  onSpeak,
  onMoodChange,
}: FlashcardStageProps) {
  const [cursorIndex, setCursorIndex] = useState(0);
  const [isFlipped, setIsFlipped] = useState(false);
  const [showContextClue, setShowContextClue] = useState(false);
  const [sessionReviewed, setSessionReviewed] = useState(0);
  const [sessionCompleted, setSessionCompleted] = useState(false);
  const [localFontStyle, setLocalFontStyle] = useState<KanjiFontStyle>('serif');
  const [stampSeal, setStampSeal] = useState<{
    key: number;
    kanji: string;
    label: string;
    colorClass: string;
  } | null>(null);

  const reduceMotion = useReducedMotion();
  const dragX = useMotionValue(0);
  const dragRotate = useTransform(dragX, [-180, 0, 180], [-6, 0, 6]);
  const dragOpacity = useTransform(dragX, [-220, 0, 220], [0.72, 1, 0.72]);
  const leftDragBadgeOpacity = useTransform(dragX, [-110, -24, 0], [1, 0.25, 0]);
  const rightDragBadgeOpacity = useTransform(dragX, [0, 24, 110], [0, 0.25, 1]);

  const gestureRef = useRef<{
    pointerId: number;
    startX: number;
    startY: number;
    startTime: number;
    lockedAxis: 'x' | 'y' | null;
  } | null>(null);
  const suppressClickRef = useRef(false);
  const suppressTimerRef = useRef<number | null>(null);

  const activeFontStyle = onChangeFontStyle
    ? (kanjiFontStyle ?? 'serif')
    : (kanjiFontStyle ?? localFontStyle);
  const fontClass = FONT_STYLE_CLASSES[activeFontStyle];

  // Clamp cursor if queue shrinks
  const safeIndex = studyQueue.length > 0 ? Math.min(cursorIndex, studyQueue.length - 1) : 0;
  const currentCard = !sessionCompleted ? studyQueue[safeIndex] : undefined;

  // Reset flip & clue whenever the active card or filter changes
  useEffect(() => {
    setIsFlipped(false);
    setShowContextClue(false);
    dragX.set(0);
    gestureRef.current = null;
  }, [currentCard?.id, studyFilter, dragX]);

  useEffect(() => {
    return () => {
      if (suppressTimerRef.current !== null) {
        window.clearTimeout(suppressTimerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    setCursorIndex(0);
    setSessionCompleted(false);
  }, [studyFilter]);

  useEffect(() => {
    if (!stampSeal) return;
    const timer = window.setTimeout(() => setStampSeal(null), 700);
    return () => window.clearTimeout(timer);
  }, [stampSeal]);

  function handleFontSelect(style: KanjiFontStyle) {
    if (onChangeFontStyle) {
      onChangeFontStyle(style);
    } else {
      setLocalFontStyle(style);
    }
  }

  function handleFlip() {
    if (!currentCard) return;
    setIsFlipped((prev) => {
      const next = !prev;
      if (next) {
        onMoodChange?.('thinking', {
          jp: '意味を覚えてる？',
          en: 'Check the reading & kanji breakdown!',
        });
      }
      return next;
    });
  }

  function handleRate(rating: SrsRating) {
    if (!currentCard) return;
    onRateCard(currentCard.id, rating);
    setSessionReviewed((c) => c + 1);
    setIsFlipped(false);
    setShowContextClue(false);

    const stamp = HANKO_RATING_STAMPS[rating];
    setStampSeal({ key: Date.now(), ...stamp });

    if (rating === 1) {
      onMoodChange?.('encourage', {
        jp: '大丈夫、もう一回！',
        en: 'No worries, we will review it soon!',
      });
    } else if (rating === 2) {
      onMoodChange?.('encourage', {
        jp: 'ナイス粘り！',
        en: 'Tough one conquered!',
      });
    } else if (rating === 3) {
      onMoodChange?.('happy', {
        jp: 'いい調子だよ！',
        en: 'Great recall!',
      });
    } else {
      onMoodChange?.('celebrate', {
        jp: '完璧！すごいね！',
        en: 'Effortless mastery!',
      });
    }

    if (studyFilter === 'all' || studyFilter === 'starred') {
      if (safeIndex + 1 >= studyQueue.length) {
        setSessionCompleted(true);
      } else {
        setCursorIndex(safeIndex + 1);
      }
    } else {
      // In 'due' or 'unseen' mode, rated card leaves the queue; keep index clamped
      if (studyQueue.length <= 1) {
        setCursorIndex(0);
      } else if (safeIndex >= studyQueue.length - 1) {
        setCursorIndex(studyQueue.length - 2);
      }
    }
  }

  function handleUndo() {
    if (!canUndo) return;
    const restoredId = onUndo();
    if (!restoredId) return;
    setSessionReviewed((c) => Math.max(0, c - 1));
    setSessionCompleted(false);
    setIsFlipped(false);

    const idx = studyQueue.findIndex((c) => c.id === restoredId);
    if (idx !== -1) {
      setCursorIndex(idx);
    } else {
      setCursorIndex(0);
    }
  }

  function handleStep(delta: -1 | 1) {
    if (studyQueue.length === 0) return;
    setIsFlipped(false);
    setShowContextClue(false);
    setSessionCompleted(false);
    setCursorIndex((safeIndex + delta + studyQueue.length) % studyQueue.length);
  }

  function scheduleClearSuppressClick() {
    if (suppressTimerRef.current !== null) {
      window.clearTimeout(suppressTimerRef.current);
    }
    suppressTimerRef.current = window.setTimeout(() => {
      suppressClickRef.current = false;
      suppressTimerRef.current = null;
    }, 60);
  }

  function resetDragPosition() {
    if (reduceMotion) {
      dragX.set(0);
      return;
    }
    animate(dragX, 0, { type: 'spring', stiffness: 450, damping: 34 });
  }

  function handlePointerDown(e: React.PointerEvent<HTMLDivElement>) {
    if (!currentCard) return;
    if (e.pointerType === 'mouse' && e.button !== 0) return;
    if (e.target instanceof HTMLElement && e.target.closest('button')) return;

    suppressClickRef.current = false;
    gestureRef.current = {
      pointerId: e.pointerId,
      startX: e.clientX,
      startY: e.clientY,
      startTime: performance.now(),
      lockedAxis: null,
    };
  }

  function handlePointerMove(e: React.PointerEvent<HTMLDivElement>) {
    const g = gestureRef.current;
    if (!g || g.pointerId !== e.pointerId) return;

    const dx = e.clientX - g.startX;
    const dy = e.clientY - g.startY;

    if (g.lockedAxis === null) {
      if (Math.abs(dx) < SWIPE_LOCK_PX && Math.abs(dy) < SWIPE_LOCK_PX) {
        return;
      }
      if (Math.abs(dy) > Math.abs(dx)) {
        g.lockedAxis = 'y';
        dragX.set(0);
        return;
      }
      g.lockedAxis = 'x';
      suppressClickRef.current = true;
      e.currentTarget.setPointerCapture?.(e.pointerId);
    }

    if (g.lockedAxis === 'x') {
      dragX.set(reduceMotion ? 0 : dx);
    }
  }

  function handlePointerUp(e: React.PointerEvent<HTMLDivElement>) {
    const g = gestureRef.current;
    if (!g || g.pointerId !== e.pointerId) return;
    gestureRef.current = null;

    if (e.currentTarget.hasPointerCapture?.(e.pointerId)) {
      e.currentTarget.releasePointerCapture?.(e.pointerId);
    }

    if (g.lockedAxis === 'y') {
      resetDragPosition();
      return;
    }

    const dx = e.clientX - g.startX;
    const elapsed = Math.max(1, performance.now() - g.startTime);
    const velocity = Math.abs(dx) / elapsed;

    if (Math.abs(dx) >= SWIPE_LOCK_PX) {
      suppressClickRef.current = true;
      scheduleClearSuppressClick();
    }

    const passedThreshold =
      (g.lockedAxis === 'x' || Math.abs(dx) >= SWIPE_LOCK_PX) &&
      (Math.abs(dx) >= SWIPE_THRESHOLD_PX || velocity > SWIPE_VELOCITY_PX_MS);

    if (!passedThreshold) {
      resetDragPosition();
      return;
    }

    dragX.set(0);
    if (isFlipped) {
      handleRate(dx > 0 ? 3 : 1);
    } else {
      handleStep(dx < 0 ? 1 : -1);
    }
  }

  function handlePointerCancel(e: React.PointerEvent<HTMLDivElement>) {
    const g = gestureRef.current;
    if (!g || g.pointerId !== e.pointerId) return;
    gestureRef.current = null;
    if (e.currentTarget.hasPointerCapture?.(e.pointerId)) {
      e.currentTarget.releasePointerCapture?.(e.pointerId);
    }
    resetDragPosition();
  }

  function handleCardClick() {
    if (suppressClickRef.current) {
      suppressClickRef.current = false;
      return;
    }
    handleFlip();
  }

  // Global keyboard shortcuts for FlashcardStage
  useEffect(() => {
    if (shortcutsDisabled) return;

    function handleKeyDown(e: KeyboardEvent) {
      if (e.ctrlKey || e.metaKey || e.altKey) return;
      if (isEditableTarget(e.target)) return;

      const key = e.key.toLowerCase();

      if (e.code === 'Space' || e.key === ' ') {
        // Avoid double-toggling when a <button> or [role="button"] already handles Space
        if (
          e.target instanceof HTMLElement &&
          (e.target.tagName === 'BUTTON' || e.target.getAttribute('role') === 'button')
        ) {
          return;
        }
        if (currentCard) {
          e.preventDefault();
          setIsFlipped((prev) => !prev);
        }
        return;
      }

      if (key === 'f') {
        e.preventDefault();
        onToggleFurigana();
        return;
      }

      if (key === 'z') {
        if (canUndo) {
          e.preventDefault();
          handleUndo();
        }
        return;
      }

      if (!currentCard) return;

      if (!isFlipped && e.key === 'ArrowLeft') {
        e.preventDefault();
        handleStep(-1);
        return;
      }

      if (!isFlipped && e.key === 'ArrowRight') {
        e.preventDefault();
        handleStep(1);
        return;
      }

      if (key === 's') {
        e.preventDefault();
        onToggleStar(currentCard.id);
        return;
      }

      if (key === 'a') {
        e.preventDefault();
        onSpeak(currentCard.word);
        return;
      }

      if (isFlipped && (key === '1' || key === '2' || key === '3' || key === '4')) {
        e.preventDefault();
        handleRate(Number(key) as SrsRating);
      }
    }

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  });

  // Session progress calculation
  const totalInSession = sessionReviewed + studyQueue.length;
  const sessionPct =
    totalInSession > 0 ? Math.min(100, Math.round((sessionReviewed / totalInSession) * 100)) : 0;

  // Empty state: no chapters selected
  if (activeDeckCards.length === 0) {
    return (
      <section aria-label="Flashcard study area" className="mx-auto max-w-2xl py-8">
        <div className="washi-surface rounded-2xl border border-line p-8 text-center">
          <div className="mx-auto mb-3 inline-flex h-12 w-12 items-center justify-center rounded-xl border border-accent/30 bg-accent-soft font-serif text-2xl font-bold text-accent">
            漢
          </div>
          <h2 className="font-serif text-xl font-bold text-fg">No Chapters Selected</h2>
          <p className="mt-2 text-sm text-muted">
            Choose one or more chapters in the Deck Sidebar to load vocabulary flashcards.
          </p>
        </div>
      </section>
    );
  }

  // Celebratory Deck Complete / Queue Empty state
  if (!currentCard) {
    const masteredInDeck = activeDeckCards.filter(
      (c) => getMasteryStatus(progressMap[c.id]) === 'mastered',
    ).length;

    const isStarredEmpty = studyFilter === 'starred' && studyQueue.length === 0;

    return (
      <section aria-label="Flashcard study area" className="mx-auto max-w-2xl py-6">
        <div className="washi-surface animate-pop-feedback rounded-2xl border border-line p-8 text-center">
          <div className="mx-auto mb-4 inline-flex h-16 w-16 items-center justify-center rounded-2xl border-2 border-accent bg-accent-soft font-serif text-3xl font-bold text-accent">
            {isStarredEmpty ? '★' : '完'}
          </div>
          <h2 className="font-serif text-2xl font-bold text-fg">
            {isStarredEmpty
              ? 'No Starred Cards in Selection'
              : studyFilter === 'due'
                ? 'All Due Cards Complete!'
                : 'Deck Session Complete!'}
          </h2>
          <p className="mt-2 text-sm text-muted">
            {isStarredEmpty
              ? 'Star tricky words while studying to build a focused review list.'
              : `You completed ${sessionReviewed} review${sessionReviewed === 1 ? '' : 's'} this session. ${masteredInDeck} of ${activeDeckCards.length} cards mastered in your active deck.`}
          </p>

          <div className="mt-6 flex flex-wrap items-center justify-center gap-2.5">
            {studyQueue.length > 0 && sessionCompleted && (
              <button
                type="button"
                onClick={() => {
                  setCursorIndex(0);
                  setSessionCompleted(false);
                }}
                className="inline-flex items-center gap-1.5 rounded-xl border border-accent bg-accent px-4 py-2 text-sm font-semibold text-white transition-opacity hover:opacity-90"
              >
                <RotateCcw className="h-4 w-4" />
                Review Deck Again
              </button>
            )}

            {studyFilter !== 'all' && (
              <button
                type="button"
                onClick={() => onSelectStudyFilter('all')}
                className="inline-flex items-center gap-1.5 rounded-xl border border-accent bg-accent-soft px-4 py-2 text-sm font-semibold text-accent transition-colors hover:bg-accent hover:text-white"
              >
                <Sparkles className="h-4 w-4" />
                Browse All ({activeDeckCards.length})
              </button>
            )}

            {canUndo && (
              <button
                type="button"
                onClick={handleUndo}
                className="inline-flex items-center gap-1.5 rounded-xl border border-line bg-surface px-4 py-2 text-sm font-medium text-fg transition-colors hover:bg-surface-2"
              >
                <Undo2 className="h-4 w-4" />
                Undo Last Rating
              </button>
            )}
          </div>
        </div>
      </section>
    );
  }

  const cardProgress = progressMap[currentCard.id];
  const intervalPreviews = getIntervalPreviews(cardProgress);
  const isStarred = starredSet.has(currentCard.id);
  const mastery = getMasteryStatus(cardProgress);

  const masteryBadge =
    mastery === 'mastered'
      ? { label: 'Mastered', cls: 'border-ok/30 bg-ok-soft text-ok' }
      : mastery === 'learning'
        ? { label: 'Learning', cls: 'border-indigo/30 bg-indigo-soft text-indigo' }
        : { label: 'New', cls: 'border-line bg-surface-2 text-muted' };

  return (
    <section aria-label="Flashcard study area" className="mx-auto max-w-2xl">
      {/* Top Session Progress & Quick Controls */}
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-3">
          <span className="font-mono text-xs text-muted tabular-nums">
            Card {safeIndex + 1} / {studyQueue.length}
          </span>
          <span className="font-mono text-xs text-ok tabular-nums">
            {sessionReviewed} reviewed
          </span>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          {/* 3-Way Japanese Font Switcher */}
          <div
            role="group"
            aria-label="Japanese font style"
            className="inline-flex items-center rounded-lg border border-line bg-surface-2 p-0.5"
          >
            {FONT_OPTIONS.map((opt) => {
              const active = activeFontStyle === opt.id;
              return (
                <button
                  key={opt.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => handleFontSelect(opt.id)}
                  className={`inline-flex items-center gap-1 rounded-md px-2 py-0.5 text-[11px] font-medium transition-colors ${
                    active
                      ? 'bg-surface text-accent shadow-xs font-semibold'
                      : 'text-muted hover:text-fg'
                  }`}
                >
                  <span className={FONT_STYLE_CLASSES[opt.id]}>{opt.jp}</span>
                  <span>{opt.label}</span>
                </button>
              );
            })}
          </div>

          <button
            type="button"
            onClick={() =>
              onChangeDirection(cardDirection === 'jp-to-en' ? 'en-to-jp' : 'jp-to-en')
            }
            aria-label="Toggle card direction"
            className="inline-flex items-center gap-1 rounded-lg border border-line bg-surface px-2.5 py-1 text-xs font-medium text-fg transition-colors hover:bg-surface-2"
          >
            <ArrowLeftRight className="h-3.5 w-3.5 text-muted" />
            <span>{cardDirection === 'jp-to-en' ? 'JP → EN' : 'EN → JP'}</span>
          </button>

          <button
            type="button"
            onClick={onToggleFurigana}
            aria-pressed={furiganaVisible}
            aria-label="Toggle furigana (F)"
            className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 text-xs font-medium transition-colors ${
              furiganaVisible
                ? 'border-indigo/40 bg-indigo-soft text-indigo'
                : 'border-line bg-surface text-muted hover:text-fg'
            }`}
          >
            {furiganaVisible ? <Eye className="h-3.5 w-3.5" /> : <EyeOff className="h-3.5 w-3.5" />}
            <span>Furigana</span>
          </button>

          <button
            type="button"
            onClick={handleUndo}
            disabled={!canUndo}
            aria-label="Undo last rating (Z)"
            className="inline-flex items-center gap-1 rounded-lg border border-line bg-surface px-2.5 py-1 text-xs font-medium text-fg transition-colors hover:bg-surface-2 disabled:opacity-40"
          >
            <Undo2 className="h-3.5 w-3.5" />
            <span>Undo</span>
          </button>
        </div>
      </div>

      {/* Session Progress Bar */}
      <div className="mb-5 h-1.5 w-full overflow-hidden rounded-full bg-line/70">
        <div
          className="h-full rounded-full bg-accent transition-all duration-300"
          style={{ width: `${studyFilter === 'due' || studyFilter === 'unseen' ? sessionPct : Math.round(((safeIndex + 1) / studyQueue.length) * 100)}%` }}
        />
      </div>

      {/* Tactile 3D Flashcard with Horizontal Swipe */}
      <motion.div
        data-testid="flashcard-swipe-surface"
        onPointerDown={handlePointerDown}
        onPointerMove={handlePointerMove}
        onPointerUp={handlePointerUp}
        onPointerCancel={handlePointerCancel}
        style={
          reduceMotion
            ? undefined
            : { x: dragX, rotate: dragRotate, opacity: dragOpacity }
        }
        className="perspective-1200 relative touch-pan-y"
      >
        {studyQueue.length > 1 && (
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-x-3 top-2 -bottom-2 rounded-2xl border border-line bg-surface-2/60"
          />
        )}

        {/* Directional Swipe Feedback Badges */}
        <motion.div
          aria-hidden="true"
          style={{ opacity: rightDragBadgeOpacity }}
          className={`pointer-events-none absolute top-5 left-5 z-20 rounded-lg border px-3 py-1 text-xs font-bold tracking-wider uppercase shadow-sm ${
            isFlipped
              ? 'border-ok/60 bg-ok-soft text-ok'
              : 'border-line bg-surface text-fg'
          }`}
        >
          {isFlipped ? 'Good' : 'Prev'}
        </motion.div>

        <motion.div
          aria-hidden="true"
          style={{ opacity: leftDragBadgeOpacity }}
          className={`pointer-events-none absolute top-5 right-5 z-20 rounded-lg border px-3 py-1 text-xs font-bold tracking-wider uppercase shadow-sm ${
            isFlipped
              ? 'border-accent/60 bg-accent-soft text-accent'
              : 'border-line bg-surface text-fg'
          }`}
        >
          {isFlipped ? 'Again' : 'Next'}
        </motion.div>

        {/* Animated Hanko Rating Stamp Pop */}
        <AnimatePresence>
          {stampSeal && (
            <motion.div
              key={stampSeal.key}
              aria-hidden="true"
              initial={
                reduceMotion
                  ? { opacity: 0 }
                  : { opacity: 0, scale: 1.45, rotate: -16 }
              }
              animate={{ opacity: 1, scale: 1, rotate: -8 }}
              exit={{ opacity: 0, scale: 0.92 }}
              transition={{ duration: 0.24, ease: M3_EASE }}
              className={`hanko-stamp-ring pointer-events-none absolute top-4 right-5 z-20 flex h-14 w-14 flex-col items-center justify-center shadow-md ${stampSeal.colorClass}`}
            >
              <span className="font-brush text-2xl font-bold leading-none">
                {stampSeal.kanji}
              </span>
              <span className="mt-0.5 font-mono text-[9px] font-bold uppercase tracking-wider">
                {stampSeal.label}
              </span>
            </motion.div>
          )}
        </AnimatePresence>

        <div
          role="button"
          tabIndex={0}
          aria-label={isFlipped ? 'Flashcard back — press Space to flip to front' : 'Flashcard front — press Space to flip to back'}
          data-flipped={isFlipped}
          onClick={handleCardClick}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              handleFlip();
            }
          }}
          className={`preserve-3d relative min-h-[380px] w-full cursor-pointer rounded-2xl transition-transform duration-500 ease-[cubic-bezier(0.22,1,0.36,1)] select-none focus:outline-none focus-visible:ring-2 focus-visible:ring-accent ${
            isFlipped ? 'rotate-y-180' : ''
          }`}
        >
          {/* FRONT FACE */}
          <div
            aria-hidden={isFlipped}
            className="backface-hidden washi-surface absolute inset-0 flex flex-col justify-between rounded-2xl border border-line p-6"
          >
            {/* Card Header: Badges + Hanko Seal + Quick Actions */}
            <div className="flex items-start justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2">
                <span className="inline-flex h-7 w-7 items-center justify-center rounded border border-accent/60 bg-accent-soft font-serif text-xs font-bold text-accent">
                  {currentCard.primaryKanji || '漢'}
                </span>
                <span className="rounded-md border border-line bg-surface-2 px-2 py-0.5 font-mono text-[11px] font-medium text-fg uppercase">
                  {currentCard.level} · Ch {currentCard.chapterNo}
                </span>
                <span className="hidden text-xs text-muted sm:inline">
                  {currentCard.chapterTitle} ({currentCard.chapterTitleEn})
                </span>
                <span
                  className={`rounded-md border px-2 py-0.5 text-[11px] font-medium ${masteryBadge.cls}`}
                >
                  {masteryBadge.label}
                </span>
              </div>

              <div className="flex items-center gap-1.5">
                {cardDirection === 'jp-to-en' && (
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onSpeak(currentCard.word);
                    }}
                    aria-label="Pronounce word (A)"
                    title="Pronounce (A)"
                    className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-surface text-muted transition-colors hover:border-accent hover:text-accent"
                  >
                    <Volume2 className="h-4 w-4" />
                  </button>
                )}
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onToggleStar(currentCard.id);
                  }}
                  aria-pressed={isStarred}
                  aria-label={isStarred ? 'Unstar card (S)' : 'Star card (S)'}
                  title="Star (S)"
                  className={`inline-flex h-8 w-8 items-center justify-center rounded-lg border transition-colors ${
                    isStarred
                      ? 'border-warn/50 bg-warn/10 text-warn'
                      : 'border-line bg-surface text-muted hover:text-fg'
                  }`}
                >
                  <Star className={`h-4 w-4 ${isStarred ? 'fill-current' : ''}`} />
                </button>
              </div>
            </div>

            {/* Card Center Prompt */}
            <motion.div
              key={`front-${currentCard.id}`}
              initial={reduceMotion ? false : { opacity: 0, y: 8 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.22, ease: M3_EASE }}
              className="my-auto flex flex-col items-center py-6 text-center"
            >
              {cardDirection === 'jp-to-en' ? (
                <>
                  {furiganaVisible && (
                    <span className="font-maru mb-1.5 text-base font-medium tracking-wider text-accent">
                      {currentCard.reading}
                    </span>
                  )}
                  <h2
                    data-testid="flashcard-word"
                    className={`${fontClass} text-5xl font-bold tracking-tight text-fg sm:text-6xl`}
                  >
                    {currentCard.word}
                  </h2>

                  {currentCard.sentence && (
                    <div className="mt-5">
                      {showContextClue ? (
                        <div className="rounded-xl border border-line bg-surface-2/70 px-4 py-2.5 text-sm text-fg">
                          <p className="leading-relaxed">{currentCard.sentence}</p>
                        </div>
                      ) : (
                        <button
                          type="button"
                          onClick={(e) => {
                            e.stopPropagation();
                            setShowContextClue(true);
                          }}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface-2/60 px-3 py-1 text-xs font-medium text-muted transition-colors hover:border-accent hover:text-accent"
                        >
                          <HelpCircle className="h-3.5 w-3.5" />
                          Show sentence clue
                        </button>
                      )}
                    </div>
                  )}
                </>
              ) : (
                <>
                  <span className="mb-2 text-xs font-semibold tracking-wider text-muted uppercase">
                    Recall Japanese Word
                  </span>
                  <h2 className="font-serif text-3xl font-bold text-fg sm:text-4xl">
                    {currentCard.meaning}
                  </h2>
                  {showContextClue ? (
                    <p className="mt-4 rounded-lg border border-line bg-surface-2/70 px-3.5 py-1.5 text-sm text-indigo">
                      Reading hint: {currentCard.reading}
                    </p>
                  ) : (
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        setShowContextClue(true);
                      }}
                      className="mt-4 inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface-2/60 px-3 py-1 text-xs font-medium text-muted transition-colors hover:border-indigo hover:text-indigo"
                    >
                      <HelpCircle className="h-3.5 w-3.5" />
                      Show reading clue
                    </button>
                  )}
                </>
              )}
            </motion.div>

            {/* Card Footer Prompt */}
            <div className="flex items-center justify-between border-t border-line/70 pt-3 text-xs text-muted">
              <span>Click or Space to flip · Swipe or ←/→</span>
              <span className="font-mono text-[11px]">{currentCard.id}</span>
            </div>
          </div>

          {/* BACK FACE */}
          <div
            aria-hidden={!isFlipped}
            className="backface-hidden rotate-y-180 washi-surface absolute inset-0 flex flex-col justify-between overflow-y-auto rounded-2xl border border-line p-6"
          >
            {/* Back Header */}
            <div className="flex items-start justify-between gap-2">
              <div className="flex min-w-0 flex-wrap items-baseline gap-x-3 gap-y-1">
                <span className={`${fontClass} text-2xl font-bold text-fg sm:text-3xl`}>
                  {currentCard.word}
                </span>
                <span
                  data-testid="flashcard-back-reading"
                  className="font-maru text-2xl font-bold tracking-wide text-accent sm:text-3xl"
                >
                  {currentCard.reading}
                </span>
                <span className="font-mono text-sm text-muted">{currentCard.romaji}</span>
              </div>

              <div className="flex shrink-0 items-center gap-1.5">
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onSpeak(currentCard.word);
                  }}
                  aria-label="Pronounce word (A)"
                  className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-surface text-muted transition-colors hover:border-accent hover:text-accent"
                >
                  <Volume2 className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onToggleStar(currentCard.id);
                  }}
                  aria-pressed={isStarred}
                  aria-label={isStarred ? 'Unstar card (S)' : 'Star card (S)'}
                  className={`inline-flex h-8 w-8 items-center justify-center rounded-lg border transition-colors ${
                    isStarred
                      ? 'border-warn/50 bg-warn/10 text-warn'
                      : 'border-line bg-surface text-muted hover:text-fg'
                  }`}
                >
                  <Star className={`h-4 w-4 ${isStarred ? 'fill-current' : ''}`} />
                </button>
              </div>
            </div>

            {/* Meaning */}
            <div className="my-4">
              <span className="text-[11px] font-semibold tracking-wider text-muted uppercase">
                Meaning
              </span>
              <p className="mt-1 text-xl font-bold text-fg sm:text-2xl">{currentCard.meaning}</p>
            </div>

            {/* Clickable Kanji Breakdown Chips */}
            {currentCard.kanjiChars.length > 0 && (
              <div className="mb-4">
                <span className="mb-1.5 block text-[11px] font-semibold tracking-wider text-muted uppercase">
                  Kanji Breakdown (click for stroke order)
                </span>
                <div className="flex flex-wrap gap-2">
                  {currentCard.kanjiChars.map((ch) => {
                    const entry = getKanjiEntry(ch, currentCard.level);
                    return (
                      <button
                        key={ch}
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onInspectKanji(ch, currentCard.level);
                        }}
                        className="inline-flex items-center gap-2 rounded-xl border border-line bg-surface-2/70 px-3 py-1.5 text-left transition-colors hover:border-accent hover:bg-accent-soft"
                      >
                        <span className={`${fontClass} text-xl font-bold text-accent`}>{ch}</span>
                        {entry && (
                          <span className="max-w-[140px] truncate text-xs text-fg">
                            {entry.meaning}
                          </span>
                        )}
                      </button>
                    );
                  })}
                </div>
              </div>
            )}

            {/* Example Sentence */}
            {currentCard.sentence ? (
              <div className="rounded-xl border border-line bg-surface-2/60 p-3.5">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="text-[10px] font-semibold tracking-wider text-muted uppercase">
                      Example Sentence
                    </span>
                    <p className="mt-1 text-base leading-relaxed text-fg">
                      {renderHighlightedSentence(currentCard.sentence, currentCard.word)}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onSpeak(currentCard.sentence);
                    }}
                    aria-label="Play example sentence audio"
                    className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-line bg-surface text-muted transition-colors hover:border-accent hover:text-accent"
                  >
                    <Volume2 className="h-4 w-4" />
                  </button>
                </div>
              </div>
            ) : (
              <div className="rounded-xl border border-line/60 bg-surface-2/30 px-3.5 py-2.5 text-xs text-muted">
                No example sentence recorded for this compound.
              </div>
            )}

            <div className="mt-3 flex items-center justify-between border-t border-line/70 pt-2.5 text-xs text-muted">
              <span>Rate (1–4) · Swipe left Again · right Good</span>
              <span className="inline-flex items-center gap-1 font-mono text-[11px] tabular-nums">
                <Award className="h-3.5 w-3.5 text-ok" />
                {cardProgress ? `${cardProgress.reps} reps` : 'First review'}
              </span>
            </div>
          </div>
        </div>
      </motion.div>

      {/* Action / SM-2 Rating Dock */}
      <div className="mt-5">
        {!isFlipped ? (
          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={() => handleStep(-1)}
              aria-label="Previous card"
              className="inline-flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border border-line bg-surface text-fg transition-colors hover:bg-surface-2"
            >
              <ChevronLeft className="h-5 w-5" />
            </button>
            <button
              type="button"
              onClick={handleFlip}
              className="flex h-12 flex-1 items-center justify-center gap-2 rounded-xl border border-accent bg-accent px-6 text-sm font-semibold text-white shadow-sm transition-opacity hover:opacity-95"
            >
              <span>Reveal Answer</span>
              <kbd className="rounded border border-white/30 bg-white/15 px-1.5 py-0.5 font-mono text-[11px]">
                Space
              </kbd>
            </button>
            <button
              type="button"
              onClick={() => handleStep(1)}
              aria-label="Next card"
              className="inline-flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border border-line bg-surface text-fg transition-colors hover:bg-surface-2"
            >
              <ChevronRight className="h-5 w-5" />
            </button>
          </div>
        ) : (
          <div
            role="group"
            aria-label="SRS rating buttons"
            className="grid grid-cols-2 gap-2.5 sm:grid-cols-4"
          >
            {([1, 2, 3, 4] as SrsRating[]).map((rating) => {
              const meta = RATING_LABELS[rating];
              return (
                <button
                  key={rating}
                  type="button"
                  onClick={() => handleRate(rating)}
                  className={`flex flex-col items-center justify-center rounded-xl border px-3 py-2.5 transition-colors ${RATING_STYLES[rating]}`}
                >
                  <div className="flex items-center gap-1.5">
                    <kbd className="rounded border border-current/30 px-1.5 py-0.5 font-mono text-[10px] font-bold">
                      {meta.shortcut}
                    </kbd>
                    <span className="text-sm font-bold">{meta.label}</span>
                  </div>
                  <span className="mt-0.5 font-mono text-xs tabular-nums opacity-85">
                    {intervalPreviews[rating]}
                  </span>
                </button>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}
