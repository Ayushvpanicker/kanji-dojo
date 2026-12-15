import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import {
  Award,
  Check,
  Clock,
  Flame,
  Infinity as InfinityIcon,
  Play,
  RotateCcw,
  Sparkles,
  Trophy,
  Zap,
} from 'lucide-react';
import { VOCAB_CARDS } from '../../data';
import type {
  KanjiFontStyle,
  MascotMessage,
  MascotMood,
  VocabCard,
} from '../../types/kanji';

const M3_EASE = [0.05, 0.7, 0.1, 1.0] as const;

function getFontClass(style: KanjiFontStyle = 'serif'): string {
  if (style === 'brush') return 'font-brush';
  if (style === 'maru') return 'font-maru';
  return 'font-serif';
}

export interface KanjiRushModeProps {
  cards: VocabCard[];
  bestScore: number;
  onRecordScore: (score: number) => void;
  onSpeak?: (text: string) => void;
  kanjiFontStyle?: KanjiFontStyle;
  onMoodChange?: (mood: MascotMood, message?: MascotMessage) => void;
}

type RushVariant = 'blitz' | 'chill';
type RushPhase = 'ready' | 'playing' | 'summary';

const BLITZ_SECONDS = 60;
const ROUND_SIZE = 6;
const CLEAR_BONUS_SECONDS = 2;

function shuffleArray<T>(items: T[]): T[] {
  const arr = [...items];
  for (let i = arr.length - 1; i > 0; i -= 1) {
    const j = Math.floor(Math.random() * (i + 1));
    [arr[i], arr[j]] = [arr[j], arr[i]];
  }
  return arr;
}

function pickRoundCards(deckCards: VocabCard[], excludeIds: Set<string>): VocabCard[] {
  const uniqueFromDeck = (source: VocabCard[]) => {
    const out: VocabCard[] = [];
    const seenWords = new Set<string>();
    for (const card of shuffleArray(source)) {
      if (seenWords.has(card.word)) continue;
      seenWords.add(card.word);
      out.push(card);
      if (out.length >= ROUND_SIZE) break;
    }
    return out;
  };

  const freshDeck = deckCards.filter((c) => !excludeIds.has(c.id));
  let picked = uniqueFromDeck(freshDeck);

  if (picked.length < ROUND_SIZE) {
    picked = uniqueFromDeck(deckCards);
  }
  if (picked.length < ROUND_SIZE) {
    const fallback = uniqueFromDeck(VOCAB_CARDS);
    const seenIds = new Set(picked.map((c) => c.id));
    for (const item of fallback) {
      if (picked.length >= ROUND_SIZE) break;
      if (!seenIds.has(item.id)) {
        seenIds.add(item.id);
        picked.push(item);
      }
    }
  }
  return picked;
}

export function KanjiRushMode({
  cards,
  bestScore,
  onRecordScore,
  onSpeak,
  kanjiFontStyle = 'serif',
  onMoodChange,
}: KanjiRushModeProps) {
  const reducedMotion = useReducedMotion();
  const jpFontClass = getFontClass(kanjiFontStyle);
  const [variant, setVariant] = useState<RushVariant>('blitz');
  const [phase, setPhase] = useState<RushPhase>('ready');
  const [timeLeft, setTimeLeft] = useState(BLITZ_SECONDS);

  const [leftCards, setLeftCards] = useState<VocabCard[]>(() =>
    pickRoundCards(cards, new Set()),
  );
  const [rightCards, setRightCards] = useState<VocabCard[]>(() =>
    shuffleArray(leftCards),
  );

  const [selectedLeftId, setSelectedLeftId] = useState<string | null>(null);
  const [selectedRightId, setSelectedRightId] = useState<string | null>(null);
  const [matchedIds, setMatchedIds] = useState<Set<string>>(() => new Set());
  const [mismatchPair, setMismatchPair] = useState<{
    leftId: string;
    rightId: string;
  } | null>(null);

  const [score, setScore] = useState(0);
  const [combo, setCombo] = useState(0);
  const [maxMultiplier, setMaxMultiplier] = useState(1);
  const [pairsMatched, setPairsMatched] = useState(0);
  const [mistakes, setMistakes] = useState(0);
  const [roundsCleared, setRoundsCleared] = useState(0);
  const [popMessage, setPopMessage] = useState<string | null>(null);
  const [isNewBest, setIsNewBest] = useState(false);

  const recentIdsRef = useRef<Set<string>>(new Set());
  const refillTimerRef = useRef<number | null>(null);
  const mismatchTimerRef = useRef<number | null>(null);
  const popTimerRef = useRef<number | null>(null);
  const scoreRecordedRef = useRef(false);

  const deckSignature =
    cards
      .slice(0, 15)
      .map((c) => c.id)
      .join(',') + `:${cards.length}`;

  const clearTimers = () => {
    if (refillTimerRef.current !== null) {
      window.clearTimeout(refillTimerRef.current);
      refillTimerRef.current = null;
    }
    if (mismatchTimerRef.current !== null) {
      window.clearTimeout(mismatchTimerRef.current);
      mismatchTimerRef.current = null;
    }
    if (popTimerRef.current !== null) {
      window.clearTimeout(popTimerRef.current);
      popTimerRef.current = null;
    }
  };

  const loadNewBoard = (resetRecent = false) => {
    if (resetRecent) {
      recentIdsRef.current.clear();
    }
    const nextRound = pickRoundCards(cards, recentIdsRef.current);
    for (const c of nextRound) {
      recentIdsRef.current.add(c.id);
    }
    if (recentIdsRef.current.size >= cards.length) {
      recentIdsRef.current.clear();
    }
    setLeftCards(nextRound);
    setRightCards(shuffleArray(nextRound));
    setSelectedLeftId(null);
    setSelectedRightId(null);
    setMatchedIds(new Set());
    setMismatchPair(null);
  };

  const resetSession = (nextVariant: RushVariant = variant, startImmediately = false) => {
    clearTimers();
    scoreRecordedRef.current = false;
    setVariant(nextVariant);
    setPhase(startImmediately ? 'playing' : 'ready');
    setTimeLeft(BLITZ_SECONDS);
    setScore(0);
    setCombo(0);
    setMaxMultiplier(1);
    setPairsMatched(0);
    setMistakes(0);
    setRoundsCleared(0);
    setPopMessage(null);
    setIsNewBest(false);
    loadNewBoard(true);
  };

  useEffect(() => {
    resetSession(variant, false);
    return clearTimers;
  }, [deckSignature]);

  useEffect(() => {
    if (variant !== 'blitz' || phase !== 'playing') return;

    const timerId = window.setInterval(() => {
      setTimeLeft((prev) => {
        if (prev <= 1) {
          window.clearInterval(timerId);
          return 0;
        }
        return prev - 1;
      });
    }, 1000);

    return () => window.clearInterval(timerId);
  }, [variant, phase]);

  useEffect(() => {
    if (variant === 'blitz' && phase === 'playing' && timeLeft === 0) {
      clearTimers();
      setPhase('summary');
      if (!scoreRecordedRef.current && score > 0) {
        scoreRecordedRef.current = true;
        if (score > bestScore) {
          setIsNewBest(true);
          onMoodChange?.('celebrate', {
            jp: '新記録だ！コン！',
            en: `New personal best: ${score} pts!`,
          });
        }
        onRecordScore(score);
      }
    }
  }, [variant, phase, timeLeft, score, bestScore, onRecordScore]);

  const showPop = (text: string) => {
    if (popTimerRef.current !== null) {
      window.clearTimeout(popTimerRef.current);
    }
    setPopMessage(text);
    popTimerRef.current = window.setTimeout(() => {
      setPopMessage(null);
    }, 900);
  };

  const evaluatePair = (leftId: string, rightId: string) => {
    if (leftId === rightId) {
      const nextMatched = new Set(matchedIds);
      nextMatched.add(leftId);
      setMatchedIds(nextMatched);
      setSelectedLeftId(null);
      setSelectedRightId(null);

      const nextCombo = combo + 1;
      const multiplier = Math.min(5, nextCombo);
      const gained = 10 * multiplier;

      setCombo(nextCombo);
      setMaxMultiplier((prev) => Math.max(prev, multiplier));
      setScore((prev) => prev + gained);
      setPairsMatched((prev) => prev + 1);

      const matchedCard = leftCards.find((c) => c.id === leftId);
      if (matchedCard && onSpeak) {
        onSpeak(matchedCard.word);
      }

      if (nextMatched.size === leftCards.length) {
        setRoundsCleared((prev) => prev + 1);
        if (variant === 'blitz') {
          setTimeLeft((prev) => prev + CLEAR_BONUS_SECONDS);
          showPop(`Board cleared! +${gained} · +${CLEAR_BONUS_SECONDS}s`);
        } else {
          showPop(`Board cleared! +${gained}`);
        }
        onMoodChange?.('celebrate', {
          jp: '全問クリア！やったね！',
          en: `Round cleared! ×${multiplier} combo`,
        });
        refillTimerRef.current = window.setTimeout(() => {
          loadNewBoard(false);
        }, 320);
      } else {
        showPop(multiplier > 1 ? `+${gained} ×${multiplier}!` : `+${gained}`);
        onMoodChange?.('happy', {
          jp: multiplier >= 3 ? `コンボ ×${multiplier}！速い！` : 'ナイス！',
          en: `+${gained} pts${multiplier > 1 ? ` (×${multiplier} combo)` : ''}`,
        });
      }
    } else {
      setMismatchPair({ leftId, rightId });
      setCombo(0);
      setMistakes((prev) => prev + 1);
      setSelectedLeftId(null);
      setSelectedRightId(null);
      onMoodChange?.('encourage', {
        jp: 'おしい！落ち着いて！',
        en: 'Close! Take a breath and try again.',
      });

      if (mismatchTimerRef.current !== null) {
        window.clearTimeout(mismatchTimerRef.current);
      }
      mismatchTimerRef.current = window.setTimeout(() => {
        setMismatchPair(null);
      }, 420);
    }
  };

  const handleSelectLeft = (cardId: string) => {
    if (phase === 'summary' || matchedIds.has(cardId) || mismatchPair) return;
    if (phase === 'ready') {
      setPhase('playing');
    }
    if (selectedRightId !== null) {
      evaluatePair(cardId, selectedRightId);
    } else {
      setSelectedLeftId((prev) => (prev === cardId ? null : cardId));
    }
  };

  const handleSelectRight = (cardId: string) => {
    if (phase === 'summary' || matchedIds.has(cardId) || mismatchPair) return;
    if (phase === 'ready') {
      setPhase('playing');
    }
    if (selectedLeftId !== null) {
      evaluatePair(selectedLeftId, cardId);
    } else {
      setSelectedRightId((prev) => (prev === cardId ? null : cardId));
    }
  };

  const handleFinishChill = () => {
    clearTimers();
    setPhase('summary');
  };

  const currentMultiplier = Math.min(5, combo + 1);
  const totalAttempts = pairsMatched + mistakes;
  const accuracy =
    totalAttempts > 0 ? Math.round((pairsMatched / totalAttempts) * 100) : 100;

  return (
    <section
      aria-label="Kanji Rush Matching Sprint"
      className="mx-auto max-w-4xl space-y-5"
    >
      {/* Top Control & Score Bar */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line bg-surface px-4 py-3">
        <div className="flex flex-wrap items-center gap-3">
          <div>
            <h1 className="font-serif text-lg font-bold text-fg sm:text-xl">
              Kanji Rush
            </h1>
            <p className="text-xs text-muted">
              Match each kanji word to its reading &amp; English meaning
            </p>
          </div>

          {/* Mode Toggle: 60s Blitz vs Chill */}
          <div
            role="group"
            aria-label="Kanji Rush speed mode"
            className="flex items-center rounded-lg border border-line bg-bg p-0.5 text-xs"
          >
            <button
              type="button"
              onClick={() => resetSession('blitz', false)}
              className={`inline-flex items-center gap-1 rounded-md px-2.5 py-1 font-medium transition ${
                variant === 'blitz'
                  ? 'bg-surface text-accent shadow-xs'
                  : 'text-muted hover:text-fg'
              }`}
            >
              <Clock className="h-3.5 w-3.5" />
              <span>60s Blitz</span>
            </button>
            <button
              type="button"
              onClick={() => resetSession('chill', false)}
              className={`inline-flex items-center gap-1 rounded-md px-2.5 py-1 font-medium transition ${
                variant === 'chill'
                  ? 'bg-surface text-indigo shadow-xs'
                  : 'text-muted hover:text-fg'
              }`}
            >
              <InfinityIcon className="h-3.5 w-3.5" />
              <span>Chill</span>
            </button>
          </div>
        </div>

        {/* Live Telemetry */}
        <div className="flex flex-wrap items-center gap-2 text-xs tabular-nums">
          {variant === 'blitz' && (
            <div
              className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 font-mono font-semibold ${
                timeLeft <= 10 && phase === 'playing'
                  ? 'border-accent bg-accent-soft text-accent'
                  : 'border-line bg-bg text-fg'
              }`}
              aria-label="Time remaining"
            >
              <Clock className="h-3.5 w-3.5" />
              <span>{timeLeft}s</span>
            </div>
          )}

          <div className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-bg px-2.5 py-1.5 font-semibold text-fg">
            <Zap className="h-3.5 w-3.5 text-accent" />
            <span>{score} pts</span>
          </div>

          <div
            className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1.5 font-semibold ${
              combo >= 2
                ? 'border-warn/50 bg-accent-soft text-accent'
                : 'border-line bg-bg text-muted'
            }`}
            title="Combo multiplier (up to x5)"
          >
            <Flame className="h-3.5 w-3.5 text-warn" />
            <span>×{currentMultiplier}</span>
          </div>

          <div
            className="hidden items-center gap-1 rounded-lg border border-line bg-bg px-2.5 py-1.5 text-muted sm:inline-flex"
            title="Personal best Blitz score"
          >
            <Trophy className="h-3.5 w-3.5 text-warn" />
            <span>Best {bestScore}</span>
          </div>

          {variant === 'blitz' && phase === 'ready' && (
            <button
              type="button"
              onClick={() => setPhase('playing')}
              className="inline-flex items-center gap-1 rounded-lg bg-accent px-3 py-1.5 font-semibold text-white transition hover:opacity-90"
            >
              <Play className="h-3.5 w-3.5" />
              <span>Start</span>
            </button>
          )}

          {variant === 'chill' && phase !== 'summary' && pairsMatched > 0 && (
            <button
              type="button"
              onClick={handleFinishChill}
              className="inline-flex items-center gap-1 rounded-lg border border-line bg-surface-2 px-2.5 py-1.5 font-medium text-fg transition hover:border-accent/50"
            >
              <span>Finish</span>
            </button>
          )}

          <button
            type="button"
            onClick={() => resetSession(variant, false)}
            aria-label="Restart Kanji Rush"
            title="Restart"
            className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-surface-2/60 text-muted transition hover:border-accent/50 hover:text-fg"
          >
            <RotateCcw className="h-3.5 w-3.5" />
          </button>
        </div>
      </div>

      {/* Combo Pop Banner */}
      <div className="flex min-h-7 items-center justify-between px-1 text-xs">
        <span className="text-muted tabular-nums">
          Round {roundsCleared + 1} · {matchedIds.size}/{leftCards.length} matched
          {variant === 'blitz' && phase === 'ready'
            ? ' · Click any tile or Start to begin 60s countdown'
            : ''}
        </span>
        <AnimatePresence mode="wait">
          {popMessage && (
            <motion.span
              key={popMessage}
              initial={reducedMotion ? false : { opacity: 0, y: 6, scale: 0.94 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={reducedMotion ? undefined : { opacity: 0, y: -6, scale: 0.96 }}
              transition={
                reducedMotion
                  ? { duration: 0.01 }
                  : { duration: 0.18, ease: M3_EASE }
              }
              className="inline-flex items-center gap-1 rounded-full border border-ok/40 bg-ok-soft px-2.5 py-0.5 font-semibold text-ok tabular-nums"
            >
              <Sparkles className="h-3 w-3" />
              {popMessage}
            </motion.span>
          )}
        </AnimatePresence>
      </div>

      {/* Summary Screen or Active 6x6 Matching Board */}
      {phase === 'summary' ? (
        <div className="washi-surface mx-auto max-w-xl rounded-2xl border border-line p-6 text-center sm:p-8">
          <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-xl border border-accent/30 bg-accent-soft text-accent">
            <Award className="h-6 w-6" />
          </div>
          <h2 className="font-serif text-2xl font-bold text-fg">
            {variant === 'blitz' ? "Time's Up!" : 'Sprint Complete'}
          </h2>
          {isNewBest && (
            <p className="mt-1 inline-flex items-center gap-1 rounded-full border border-warn/40 bg-accent-soft px-3 py-0.5 text-xs font-semibold text-accent">
              <Trophy className="h-3.5 w-3.5" />
              New Personal Best!
            </p>
          )}

          <div className="mt-6 grid grid-cols-2 gap-3 text-left sm:grid-cols-4">
            <div className="rounded-xl border border-line bg-bg p-3 tabular-nums">
              <div className="text-[11px] uppercase tracking-wider text-muted">
                Score
              </div>
              <div className="mt-1 font-mono text-xl font-bold text-accent">
                {score}
              </div>
            </div>
            <div className="rounded-xl border border-line bg-bg p-3 tabular-nums">
              <div className="text-[11px] uppercase tracking-wider text-muted">
                Pairs
              </div>
              <div className="mt-1 font-mono text-xl font-bold text-fg">
                {pairsMatched}
              </div>
            </div>
            <div className="rounded-xl border border-line bg-bg p-3 tabular-nums">
              <div className="text-[11px] uppercase tracking-wider text-muted">
                Accuracy
              </div>
              <div className="mt-1 font-mono text-xl font-bold text-ok">
                {accuracy}%
              </div>
            </div>
            <div className="rounded-xl border border-line bg-bg p-3 tabular-nums">
              <div className="text-[11px] uppercase tracking-wider text-muted">
                Max Combo
              </div>
              <div className="mt-1 font-mono text-xl font-bold text-indigo">
                ×{maxMultiplier}
              </div>
            </div>
          </div>

          <div className="mt-6 flex items-center justify-center gap-3">
            <button
              type="button"
              onClick={() => resetSession(variant, variant === 'blitz')}
              className="inline-flex items-center gap-2 rounded-xl bg-accent px-5 py-2.5 text-sm font-semibold text-white transition hover:opacity-90"
            >
              <RotateCcw className="h-4 w-4" />
              <span>Play Again</span>
            </button>
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {/* Left Column: Kanji Vocab Words */}
          <div className="space-y-2.5" aria-label="Vocab words">
            <div className="px-1 text-[11px] font-semibold uppercase tracking-wider text-muted">
              Vocab Word
            </div>
            {leftCards.map((card) => {
              const isMatched = matchedIds.has(card.id);
              const isSelected = selectedLeftId === card.id;
              const isMismatch = mismatchPair?.leftId === card.id;

              let tileClass =
                'border-line bg-surface hover:border-accent/60 hover:bg-surface-2/40';
              if (isMatched) {
                tileClass =
                  'border-ok/40 bg-ok-soft/70 text-ok opacity-55';
              } else if (isMismatch) {
                tileClass =
                  'border-accent bg-accent-soft text-accent animate-pop-feedback';
              } else if (isSelected) {
                tileClass =
                  'border-accent bg-accent-soft ring-1 ring-accent';
              }

              return (
                <motion.button
                  key={`left-${card.id}`}
                  type="button"
                  disabled={isMatched}
                  onClick={() => handleSelectLeft(card.id)}
                  animate={
                    reducedMotion
                      ? undefined
                      : isMatched
                        ? { scale: 0.98, opacity: 0.55 }
                        : isMismatch
                          ? { x: [-4, 4, -3, 3, 0] }
                          : { scale: 1, opacity: 1, x: 0 }
                  }
                  transition={
                    reducedMotion
                      ? { duration: 0.01 }
                      : { duration: 0.2, ease: M3_EASE }
                  }
                  className={`flex w-full items-center justify-between rounded-xl border px-4 py-3.5 text-left transition ${tileClass}`}
                >
                  <span className={`${jpFontClass} text-xl font-bold tracking-wide text-fg`}>
                    {card.word}
                  </span>
                  <div className="flex items-center gap-2">
                    <span className="rounded border border-line bg-bg px-1.5 py-0.5 font-mono text-[10px] uppercase text-muted">
                      {card.level}
                    </span>
                    {isMatched && <Check className="h-4 w-4 text-ok" />}
                  </div>
                </motion.button>
              );
            })}
          </div>

          {/* Right Column: Shuffled Meaning + Reading */}
          <div className="space-y-2.5" aria-label="Meanings and readings">
            <div className="px-1 text-[11px] font-semibold uppercase tracking-wider text-muted">
              Reading &amp; Meaning
            </div>
            {rightCards.map((card) => {
              const isMatched = matchedIds.has(card.id);
              const isSelected = selectedRightId === card.id;
              const isMismatch = mismatchPair?.rightId === card.id;

              let tileClass =
                'border-line bg-surface hover:border-indigo/60 hover:bg-surface-2/40';
              if (isMatched) {
                tileClass =
                  'border-ok/40 bg-ok-soft/70 text-ok opacity-55';
              } else if (isMismatch) {
                tileClass =
                  'border-accent bg-accent-soft text-accent animate-pop-feedback';
              } else if (isSelected) {
                tileClass =
                  'border-indigo bg-indigo-soft ring-1 ring-indigo';
              }

              return (
                <motion.button
                  key={`right-${card.id}`}
                  type="button"
                  disabled={isMatched}
                  onClick={() => handleSelectRight(card.id)}
                  animate={
                    reducedMotion
                      ? undefined
                      : isMatched
                        ? { scale: 0.98, opacity: 0.55 }
                        : isMismatch
                          ? { x: [-4, 4, -3, 3, 0] }
                          : { scale: 1, opacity: 1, x: 0 }
                  }
                  transition={
                    reducedMotion
                      ? { duration: 0.01 }
                      : { duration: 0.2, ease: M3_EASE }
                  }
                  className={`flex w-full items-center justify-between gap-3 rounded-xl border px-4 py-3 text-left transition ${tileClass}`}
                >
                  <div className="min-w-0">
                    <div className="text-xs font-semibold text-indigo">
                      {card.reading}
                    </div>
                    <div className="truncate text-sm font-medium text-fg">
                      {card.meaning}
                    </div>
                  </div>
                  {isMatched && (
                    <Check className="h-4 w-4 shrink-0 text-ok" />
                  )}
                </motion.button>
              );
            })}
          </div>
        </div>
      )}
    </section>
  );
}
