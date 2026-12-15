import { useEffect, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import {
  ArrowRight,
  CheckCircle2,
  Eye,
  EyeOff,
  Flame,
  RotateCcw,
  Sparkles,
  Volume2,
  XCircle,
} from 'lucide-react';
import { VOCAB_CARDS } from '../../data';
import type {
  JlptLevel,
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

export interface SentenceClozeModeProps {
  cards: VocabCard[];
  onSpeak: (text: string) => void;
  onInspectKanji: (kanji: string, preferredLevel?: JlptLevel) => void;
  onRecordAnswer?: (cardId: string, isCorrect: boolean) => void;
  modalOpen?: boolean;
  kanjiFontStyle?: KanjiFontStyle;
  onMoodChange?: (mood: MascotMood, message?: MascotMessage) => void;
}

interface ClozeQuestion {
  card: VocabCard;
  options: VocabCard[];
  split: {
    before: string;
    matched: string;
    after: string;
    found: boolean;
  };
}

function shuffleArray<T>(items: T[]): T[] {
  const arr = [...items];
  for (let i = arr.length - 1; i > 0; i -= 1) {
    const j = Math.floor(Math.random() * (i + 1));
    [arr[i], arr[j]] = [arr[j], arr[i]];
  }
  return arr;
}

function splitSentenceTarget(sentence: string, word: string, primaryKanji: string) {
  const exactIdx = sentence.indexOf(word);
  if (exactIdx !== -1) {
    return {
      before: sentence.slice(0, exactIdx),
      matched: word,
      after: sentence.slice(exactIdx + word.length),
      found: true,
    };
  }

  // Handle conjugated verbs/adjectives by matching the longest kanji-containing prefix
  for (let len = word.length - 1; len >= 1; len -= 1) {
    const prefix = word.slice(0, len);
    if (!/[\u4e00-\u9faf]/.test(prefix)) continue;
    const idx = sentence.indexOf(prefix);
    if (idx !== -1) {
      return {
        before: sentence.slice(0, idx),
        matched: prefix,
        after: sentence.slice(idx + prefix.length),
        found: true,
      };
    }
  }

  if (primaryKanji) {
    const kIdx = sentence.indexOf(primaryKanji);
    if (kIdx !== -1) {
      return {
        before: sentence.slice(0, kIdx),
        matched: primaryKanji,
        after: sentence.slice(kIdx + primaryKanji.length),
        found: true,
      };
    }
  }

  return {
    before: sentence,
    matched: '',
    after: '',
    found: false,
  };
}

function buildQuestion(
  card: VocabCard,
  deckCards: VocabCard[],
): ClozeQuestion {
  const sameLevelPool = deckCards.filter(
    (c) => c.id !== card.id && c.word !== card.word && c.level === card.level,
  );
  const deckPool = deckCards.filter(
    (c) => c.id !== card.id && c.word !== card.word,
  );
  const globalPool = VOCAB_CARDS.filter(
    (c) => c.id !== card.id && c.word !== card.word && c.level === card.level,
  );

  const distractors: VocabCard[] = [];
  const usedWords = new Set<string>([card.word]);

  for (const source of [
    shuffleArray(sameLevelPool),
    shuffleArray(deckPool),
    shuffleArray(globalPool),
  ]) {
    for (const candidate of source) {
      if (distractors.length >= 3) break;
      if (!usedWords.has(candidate.word)) {
        usedWords.add(candidate.word);
        distractors.push(candidate);
      }
    }
    if (distractors.length >= 3) break;
  }

  return {
    card,
    options: shuffleArray([card, ...distractors]),
    split: splitSentenceTarget(card.sentence, card.word, card.primaryKanji),
  };
}

export function SentenceClozeMode({
  cards,
  onSpeak,
  onInspectKanji,
  onRecordAnswer,
  modalOpen = false,
  kanjiFontStyle = 'serif',
  onMoodChange,
}: SentenceClozeModeProps) {
  const reducedMotion = useReducedMotion();
  const jpFontClass = getFontClass(kanjiFontStyle);
  const sentenceCards = cards.filter((c) => c.sentence.trim().length > 0);
  const deckSignature = sentenceCards
    .slice(0, 20)
    .map((c) => c.id)
    .join(',') + `:${sentenceCards.length}`;

  const [queue, setQueue] = useState<VocabCard[]>(() =>
    shuffleArray(sentenceCards),
  );
  const [index, setIndex] = useState(0);
  const [question, setQuestion] = useState<ClozeQuestion | null>(() =>
    queue[0] ? buildQuestion(queue[0], cards) : null,
  );
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [showHint, setShowHint] = useState(false);
  const [stats, setStats] = useState({
    answered: 0,
    correct: 0,
    streak: 0,
    bestStreak: 0,
  });

  // Reset queue whenever the active deck selection changes
  useEffect(() => {
    const nextQueue = shuffleArray(
      cards.filter((c) => c.sentence.trim().length > 0),
    );
    setQueue(nextQueue);
    setIndex(0);
    setSelectedId(null);
    setShowHint(false);
    setQuestion(nextQueue[0] ? buildQuestion(nextQueue[0], cards) : null);
  }, [deckSignature]);

  const handleSelectOption = (option: VocabCard) => {
    if (!question || selectedId !== null) return;
    setSelectedId(option.id);

    const isCorrect = option.id === question.card.id;
    setStats((prev) => {
      const nextStreak = isCorrect ? prev.streak + 1 : 0;
      return {
        answered: prev.answered + 1,
        correct: prev.correct + (isCorrect ? 1 : 0),
        streak: nextStreak,
        bestStreak: Math.max(prev.bestStreak, nextStreak),
      };
    });

    onRecordAnswer?.(question.card.id, isCorrect);
    onSpeak(question.card.sentence);
    if (isCorrect) {
      onMoodChange?.('happy', {
        jp: 'すごい！その通り！',
        en: `Spot on — ${question.card.word}!`,
      });
    } else {
      onMoodChange?.('encourage', {
        jp: 'ドンマイ！次いこう！',
        en: `Answer: ${question.card.word} (${question.card.reading})`,
      });
    }
  };

  const handleNext = () => {
    if (queue.length === 0) return;
    let nextQueue = queue;
    let nextIdx = index + 1;
    if (nextIdx >= queue.length) {
      nextQueue = shuffleArray(sentenceCards);
      setQueue(nextQueue);
      nextIdx = 0;
    }
    setIndex(nextIdx);
    setSelectedId(null);
    setShowHint(false);
    setQuestion(
      nextQueue[nextIdx] ? buildQuestion(nextQueue[nextIdx], cards) : null,
    );
  };

  const handleResetStats = () => {
    const nextQueue = shuffleArray(sentenceCards);
    setQueue(nextQueue);
    setIndex(0);
    setSelectedId(null);
    setShowHint(false);
    setQuestion(nextQueue[0] ? buildQuestion(nextQueue[0], cards) : null);
    setStats({ answered: 0, correct: 0, streak: 0, bestStreak: 0 });
  };

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (modalOpen || !question) return;
      const target = event.target as HTMLElement | null;
      if (
        target &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.isContentEditable)
      ) {
        return;
      }

      if (selectedId === null && ['1', '2', '3', '4'].includes(event.key)) {
        const idx = Number(event.key) - 1;
        const opt = question.options[idx];
        if (opt) {
          event.preventDefault();
          handleSelectOption(opt);
        }
      } else if (
        selectedId !== null &&
        (event.key === 'Enter' || event.key === ' ')
      ) {
        event.preventDefault();
        handleNext();
      } else if (event.key.toLowerCase() === 'a') {
        event.preventDefault();
        onSpeak(
          selectedId !== null ? question.card.sentence : question.card.word,
        );
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  });

  if (sentenceCards.length === 0 || !question) {
    return (
      <section className="mx-auto max-w-3xl">
        <div className="washi-surface rounded-2xl border border-line p-8 text-center">
          <p className="font-serif text-xl font-bold text-fg">
            No Example Sentences in Current Selection
          </p>
          <p className="mt-2 text-sm text-muted">
            Select at least one chapter with example sentences from the sidebar
            to practice Sentence Forge.
          </p>
        </div>
      </section>
    );
  }

  const isRevealed = selectedId !== null;
  const isCorrect = selectedId === question.card.id;
  const accuracy =
    stats.answered > 0
      ? Math.round((stats.correct / stats.answered) * 100)
      : 100;

  return (
    <section
      aria-label="Sentence Forge Cloze Mode"
      className="mx-auto max-w-3xl space-y-5"
    >
      {/* Top Session Metrics Bar */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line bg-surface px-4 py-3">
        <div>
          <h1 className="font-serif text-lg font-bold text-fg sm:text-xl">
            Sentence Forge
          </h1>
          <p className="text-xs text-muted">
            Complete the Japanese sentence by choosing the missing vocabulary
          </p>
        </div>

        <div className="flex items-center gap-3 text-xs tabular-nums">
          <div className="rounded-lg border border-line bg-bg px-2.5 py-1.5">
            <span className="text-muted">Score </span>
            <span className="font-semibold text-fg">
              {stats.correct}/{stats.answered}
            </span>
          </div>
          <div className="rounded-lg border border-line bg-bg px-2.5 py-1.5">
            <span className="text-muted">Acc </span>
            <span className="font-semibold text-ok">{accuracy}%</span>
          </div>
          <div className="inline-flex items-center gap-1 rounded-lg border border-line bg-bg px-2.5 py-1.5">
            <Flame className="h-3.5 w-3.5 text-warn" />
            <span className="font-semibold text-fg">{stats.streak}</span>
          </div>
          <button
            type="button"
            onClick={handleResetStats}
            aria-label="Reset Sentence Forge session"
            title="Restart & reshuffle"
            className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-surface-2/60 text-muted transition hover:border-accent/50 hover:text-fg"
          >
            <RotateCcw className="h-3.5 w-3.5" />
          </button>
        </div>
      </div>

      {/* Main Cloze Card */}
      <AnimatePresence mode="wait">
        <motion.div
          key={`${question.card.id}-${index}`}
          initial={reducedMotion ? false : { opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          exit={reducedMotion ? undefined : { opacity: 0, y: -8 }}
          transition={
            reducedMotion
              ? { duration: 0.01 }
              : { duration: 0.22, ease: M3_EASE }
          }
          className="washi-surface rounded-2xl border border-line p-5 sm:p-7"
        >
        {/* Card Header Metadata */}
        <div className="mb-5 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <span className="rounded border border-line bg-surface-2 px-2 py-0.5 font-mono text-[11px] font-medium uppercase text-fg">
              {question.card.level} · Ch.{question.card.chapterNo}
            </span>
            <span className="text-xs text-muted">
              {question.card.chapterTitle} ({question.card.chapterTitleEn})
            </span>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setShowHint((prev) => !prev)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-bg px-2.5 py-1 text-xs font-medium text-fg transition hover:border-accent/50"
            >
              {showHint ? (
                <>
                  <EyeOff className="h-3.5 w-3.5 text-muted" />
                  <span>Hide reading</span>
                </>
              ) : (
                <>
                  <Eye className="h-3.5 w-3.5 text-indigo" />
                  <span>Reading hint</span>
                </>
              )}
            </button>

            <button
              type="button"
              onClick={() => onSpeak(question.card.sentence)}
              aria-label="Speak sentence audio"
              title="Listen to sentence (A)"
              className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-bg px-2.5 py-1 text-xs font-medium text-fg transition hover:border-accent/50"
            >
              <Volume2 className="h-3.5 w-3.5 text-accent" />
              <span>Audio</span>
            </button>
          </div>
        </div>

        {/* Sentence Prompt with Blank */}
        <div className="rounded-xl border border-line bg-bg/75 p-5 sm:p-6">
          <p className={`${jpFontClass} text-2xl leading-relaxed tracking-wide text-fg sm:text-3xl`}>
            {question.split.found ? (
              <>
                <span>{question.split.before}</span>
                {isRevealed ? (
                  <span
                    className={`mx-1 inline-block rounded-md border px-2 py-0.5 font-bold ${
                      isCorrect
                        ? 'border-ok/40 bg-ok-soft text-ok'
                        : 'border-accent/40 bg-accent-soft text-accent'
                    }`}
                  >
                    {question.split.matched}
                  </span>
                ) : (
                  <span
                    aria-label="blank word"
                    className="mx-1.5 inline-block min-w-[4.5rem] rounded-md border-b-2 border-dashed border-accent bg-accent-soft/70 px-3 py-0.5 text-center font-mono text-xl font-bold text-accent sm:text-2xl"
                  >
                    ＿＿＿
                  </span>
                )}
                <span>{question.split.after}</span>
              </>
            ) : (
              <>
                <span>{question.card.sentence}</span>
                <span className="ml-2 inline-block rounded-md border border-dashed border-accent bg-accent-soft px-2 py-0.5 font-mono text-lg text-accent">
                  ＿＿＿
                </span>
              </>
            )}
          </p>

          {/* Meaning Clue & Optional Reading Hint */}
          <div className="mt-4 flex flex-wrap items-center gap-x-4 gap-y-2 border-t border-line/80 pt-3 text-sm">
            <div>
              <span className="text-xs font-semibold uppercase tracking-wider text-muted">
                Target meaning:{' '}
              </span>
              <span className="font-medium text-fg">
                {question.card.meaning}
              </span>
            </div>

            {(showHint || isRevealed) && (
              <div className="inline-flex items-center gap-2 rounded-md border border-indigo/30 bg-indigo-soft px-2.5 py-0.5 text-xs">
                <span className="font-medium text-indigo">
                  {question.card.reading}
                </span>
                <span className="font-mono text-muted">
                  ({question.card.romaji})
                </span>
              </div>
            )}
          </div>
        </div>

        {/* 4 Multiple Choice Tiles */}
        <div
          role="group"
          aria-label="Answer choices"
          className="mt-5 grid grid-cols-1 gap-3 sm:grid-cols-2"
        >
          {question.options.map((option, idx) => {
            const isSelected = selectedId === option.id;
            const isAnswer = option.id === question.card.id;

            let cardStyle =
              'border-line bg-surface hover:border-accent/60 hover:bg-surface-2/40';
            if (isRevealed) {
              if (isAnswer) {
                cardStyle =
                  'border-ok bg-ok-soft text-fg animate-pop-feedback';
              } else if (isSelected && !isAnswer) {
                cardStyle =
                  'border-accent bg-accent-soft text-fg animate-pop-feedback';
              } else {
                cardStyle = 'border-line bg-bg/40 opacity-55';
              }
            }

            return (
              <button
                key={option.id}
                type="button"
                disabled={isRevealed}
                onClick={() => handleSelectOption(option)}
                className={`group flex items-center justify-between gap-3 rounded-xl border p-4 text-left transition ${cardStyle}`}
              >
                <div className="flex items-center gap-3">
                  <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-md border border-line bg-surface-2 font-mono text-xs font-semibold text-muted">
                    {idx + 1}
                  </span>
                  <div>
                    <div className={`${jpFontClass} text-xl font-bold text-fg`}>
                      {option.word}
                    </div>
                    {isRevealed && (
                      <div className="mt-0.5 text-xs text-muted">
                        {option.reading} · {option.meaning}
                      </div>
                    )}
                  </div>
                </div>

                {isRevealed && isAnswer && (
                  <CheckCircle2 className="h-5 w-5 shrink-0 text-ok" />
                )}
                {isRevealed && isSelected && !isAnswer && (
                  <XCircle className="h-5 w-5 shrink-0 text-accent" />
                )}
              </button>
            );
          })}
        </div>

        {/* Revealed Feedback & Kanji Inspector Chips */}
        {isRevealed && (
          <div className="mt-5 flex flex-col gap-4 rounded-xl border border-line bg-surface-2/40 p-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="space-y-2">
              <div className="flex items-center gap-2 text-sm font-semibold">
                {isCorrect ? (
                  <>
                    <Sparkles className="h-4 w-4 text-ok" />
                    <span className="text-ok">
                      Correct! {question.card.word} ({question.card.reading})
                    </span>
                  </>
                ) : (
                  <>
                    <XCircle className="h-4 w-4 text-accent" />
                    <span className="text-accent">
                      Answer: {question.card.word} ({question.card.reading})
                    </span>
                  </>
                )}
              </div>

              {question.card.kanjiChars.length > 0 && (
                <div className="flex flex-wrap items-center gap-1.5">
                  <span className="text-xs text-muted">Inspect kanji:</span>
                  {question.card.kanjiChars.map((ch) => (
                    <button
                      key={ch}
                      type="button"
                      onClick={() => onInspectKanji(ch, question.card.level)}
                      className={`inline-flex h-7 min-w-7 items-center justify-center rounded-md border border-line bg-surface px-2 ${jpFontClass} text-sm font-bold text-fg transition hover:border-accent hover:text-accent`}
                      title={`Inspect stroke order for ${ch}`}
                    >
                      {ch}
                    </button>
                  ))}
                </div>
              )}
            </div>

            <button
              type="button"
              onClick={handleNext}
              className="inline-flex shrink-0 items-center justify-center gap-2 rounded-xl bg-accent px-4 py-2.5 text-sm font-semibold text-white transition hover:opacity-90"
            >
              <span>Next Sentence</span>
              <ArrowRight className="h-4 w-4" />
            </button>
          </div>
        )}
        </motion.div>
      </AnimatePresence>
    </section>
  );
}
