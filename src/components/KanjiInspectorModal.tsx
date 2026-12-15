import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import {
  ChevronLeft,
  ChevronRight,
  Pause,
  Play,
  RotateCcw,
  Volume2,
  X,
} from 'lucide-react';
import {
  getKanjiEntry,
  getSimilarGroupsForKanji,
  getStrokesForKanji,
  getVocabForKanji,
} from '../data';
import type { JlptLevel, KanjiFontStyle } from '../types/kanji';

export interface KanjiInspectorModalProps {
  kanji: string | null;
  preferredLevel?: JlptLevel;
  fontStyle?: KanjiFontStyle;
  onClose: () => void;
  onSelectKanji?: (kanji: string) => void;
  onSpeak?: (text: string) => void;
}

const STROKE_STEP_MS = 620;
const M3_EASE = [0.05, 0.7, 0.1, 1.0] as const;

const FONT_CLASSES: Record<KanjiFontStyle, string> = {
  serif: 'font-serif',
  brush: 'font-brush',
  maru: 'font-maru',
};

export function KanjiInspectorModal({
  kanji,
  preferredLevel,
  fontStyle = 'serif',
  onClose,
  onSelectKanji,
  onSpeak,
}: KanjiInspectorModalProps) {
  const closeButtonRef = useRef<HTMLButtonElement>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);
  const reduceMotion = useReducedMotion();
  const fontClass = FONT_CLASSES[fontStyle];

  const strokes = kanji ? getStrokesForKanji(kanji) : [];
  const totalStrokes = strokes.length;

  const [revealedCount, setRevealedCount] = useState<number>(totalStrokes > 0 ? 1 : 0);
  const [animatingIndex, setAnimatingIndex] = useState<number | null>(totalStrokes > 0 ? 0 : null);
  const [isPlaying, setIsPlaying] = useState<boolean>(totalStrokes > 0);
  const [showNumbers, setShowNumbers] = useState<boolean>(true);
  const [animKey, setAnimKey] = useState<number>(0);

  // Reset stroke playback whenever the inspected kanji changes
  useEffect(() => {
    if (!kanji) return;
    const count = getStrokesForKanji(kanji).length;
    setRevealedCount(count > 0 ? 1 : 0);
    setAnimatingIndex(count > 0 ? 0 : null);
    setIsPlaying(count > 0);
    setAnimKey((k) => k + 1);
  }, [kanji]);

  // Save and restore focus for accessibility
  useEffect(() => {
    if (!kanji) return;
    previousFocusRef.current =
      document.activeElement instanceof HTMLElement ? document.activeElement : null;
    closeButtonRef.current?.focus();

    return () => {
      previousFocusRef.current?.focus?.();
    };
  }, [kanji]);

  // Escape to close
  useEffect(() => {
    if (!kanji) return;
    function handleKeyDown(e: KeyboardEvent) {
      if (e.key === 'Escape') {
        e.preventDefault();
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [kanji, onClose]);

  // Drive automated stroke-by-stroke playback
  useEffect(() => {
    if (!kanji || !isPlaying || totalStrokes === 0) return;

    const timer = window.setTimeout(() => {
      if (revealedCount < totalStrokes) {
        const nextIndex = revealedCount;
        setRevealedCount(nextIndex + 1);
        setAnimatingIndex(nextIndex);
        setAnimKey((k) => k + 1);
      } else {
        setIsPlaying(false);
        setAnimatingIndex(null);
      }
    }, STROKE_STEP_MS);

    return () => window.clearTimeout(timer);
  }, [kanji, isPlaying, revealedCount, totalStrokes]);

  const entry = kanji ? getKanjiEntry(kanji, preferredLevel) : undefined;
  const similarGroups = kanji ? getSimilarGroupsForKanji(kanji) : [];
  const relatedVocab = kanji ? getVocabForKanji(kanji) : [];

  function handlePlayPause() {
    if (totalStrokes === 0) return;
    if (isPlaying) {
      setIsPlaying(false);
      return;
    }
    if (revealedCount >= totalStrokes || revealedCount === 0) {
      setRevealedCount(1);
      setAnimatingIndex(0);
      setAnimKey((k) => k + 1);
      setIsPlaying(true);
    } else {
      setAnimatingIndex(revealedCount - 1);
      setAnimKey((k) => k + 1);
      setIsPlaying(true);
    }
  }

  function handleStepForward() {
    if (totalStrokes === 0) return;
    setIsPlaying(false);
    if (revealedCount < totalStrokes) {
      const nextIndex = revealedCount;
      setRevealedCount(nextIndex + 1);
      setAnimatingIndex(nextIndex);
      setAnimKey((k) => k + 1);
    }
  }

  function handleStepBack() {
    if (totalStrokes === 0) return;
    setIsPlaying(false);
    setAnimatingIndex(null);
    setRevealedCount((prev) => Math.max(0, prev - 1));
  }

  function handleReset() {
    setIsPlaying(false);
    setAnimatingIndex(null);
    setRevealedCount(0);
    setAnimKey((k) => k + 1);
  }

  return (
    <AnimatePresence>
      {kanji && (
        <motion.div
          key="kanji-inspector-backdrop"
          initial={reduceMotion ? false : { opacity: 0 }}
          animate={{ opacity: 1 }}
          transition={{ duration: 0.2, ease: M3_EASE }}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
          onClick={onClose}
        >
          <motion.div
            key={`kanji-inspector-dialog-${kanji}`}
            role="dialog"
            aria-modal="true"
            aria-labelledby="kanji-inspector-title"
            initial={reduceMotion ? false : { opacity: 0, y: 14, scale: 0.97 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            transition={{ duration: 0.24, ease: M3_EASE }}
            onClick={(e) => e.stopPropagation()}
            className="washi-surface relative flex max-h-[90vh] w-full max-w-2xl flex-col overflow-hidden rounded-2xl border border-line bg-surface text-fg"
          >
            {/* Modal Header */}
            <div className="flex items-center justify-between border-b border-line px-5 py-4">
              <div className="flex items-center gap-3">
                <span
                  className={`hanko-stamp-ring inline-flex h-10 w-10 items-center justify-center bg-accent-soft ${fontClass} text-2xl font-bold text-accent`}
                >
                  {kanji}
                </span>
                <div>
                  <h2 id="kanji-inspector-title" className="font-maru text-base font-bold text-fg">
                    {entry ? entry.meaning : `Kanji ${kanji}`}
                  </h2>
                  <p className="text-xs text-muted">
                    {entry
                      ? `${entry.level.toUpperCase()} · Chapter ${entry.chapterNo} (${entry.chapterTitle} · ${entry.chapterTitleEn})`
                      : 'Stroke order & vocabulary reference'}
                  </p>
                </div>
              </div>
              <button
                ref={closeButtonRef}
                type="button"
                onClick={onClose}
                aria-label="Close kanji inspector"
                className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line text-muted transition-colors hover:bg-surface-2 hover:text-fg"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

        {/* Scrollable Content */}
        <div className="flex-1 overflow-y-auto p-5">
          <div className="grid gap-5 md:grid-cols-[240px_1fr]">
            {/* Left: Stroke Order Player */}
            <div className="flex flex-col items-center rounded-xl border border-line bg-surface-2/50 p-4">
              <div className="relative flex h-48 w-48 items-center justify-center rounded-xl border border-line bg-surface shadow-inner">
                {totalStrokes > 0 ? (
                  <svg
                    viewBox="0 0 109 109"
                    className="h-full w-full p-2"
                    role="img"
                    aria-label={`Stroke order diagram for ${kanji} with ${totalStrokes} strokes`}
                  >
                    {/* Genkouyoushi practice crosshairs */}
                    <line
                      x1="54.5"
                      y1="0"
                      x2="54.5"
                      y2="109"
                      stroke="var(--line)"
                      strokeWidth="0.75"
                      strokeDasharray="3 3"
                    />
                    <line
                      x1="0"
                      y1="54.5"
                      x2="109"
                      y2="54.5"
                      stroke="var(--line)"
                      strokeWidth="0.75"
                      strokeDasharray="3 3"
                    />

                    {/* Faint ghost guide for all strokes */}
                    {strokes.map(([d], idx) => (
                      <path
                        key={`ghost-${idx}`}
                        d={d}
                        fill="none"
                        stroke="var(--line)"
                        strokeWidth="4.2"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                        opacity={0.55}
                      />
                    ))}

                    {/* Revealed & active animated strokes */}
                    {strokes.slice(0, revealedCount).map(([d, startX, startY], idx) => {
                      const isActive = idx === animatingIndex;
                      return (
                        <g key={isActive ? `stroke-${idx}-${animKey}` : `stroke-${idx}`}>
                          <path
                            d={d}
                            pathLength={100}
                            fill="none"
                            stroke={isActive ? 'var(--accent)' : 'var(--fg)'}
                            strokeWidth="4.5"
                            strokeLinecap="round"
                            strokeLinejoin="round"
                            className={isActive ? 'animate-stroke-draw' : undefined}
                            style={
                              isActive
                                ? ({
                                    '--stroke-len': '100',
                                    '--stroke-duration': '520ms',
                                  } as React.CSSProperties)
                                : undefined
                            }
                          />
                          {isActive && (
                            <circle
                              cx={startX}
                              cy={startY}
                              r="3.2"
                              fill="var(--accent)"
                              className="animate-pulse-dot"
                              style={{ transformOrigin: `${startX}px ${startY}px` }}
                            />
                          )}
                          {showNumbers && (
                            <text
                              x={Math.min(101, Math.max(6, startX - 2))}
                              y={Math.min(103, Math.max(9, startY - 3))}
                              fontSize="6.5"
                              fontWeight="700"
                              fill={isActive ? 'var(--accent)' : 'var(--indigo)'}
                              className="select-none"
                            >
                              {idx + 1}
                            </text>
                          )}
                        </g>
                      );
                    })}
                  </svg>
                ) : (
                  <div className="flex flex-col items-center justify-center px-4 text-center">
                    <span className={`${fontClass} text-7xl text-fg`}>{kanji}</span>
                    <span className="mt-2 text-[11px] text-muted">
                      Stroke path unavailable
                    </span>
                  </div>
                )}
              </div>

              {/* Stroke Controls */}
              <div className="mt-3 flex w-full items-center justify-between gap-1.5">
                <button
                  type="button"
                  onClick={handlePlayPause}
                  disabled={totalStrokes === 0}
                  aria-label={isPlaying ? 'Pause stroke animation' : 'Play stroke animation'}
                  className="inline-flex flex-1 items-center justify-center gap-1 rounded-lg border border-accent bg-accent-soft px-2.5 py-1.5 text-xs font-semibold text-accent transition-colors hover:bg-accent hover:text-white disabled:opacity-40"
                >
                  {isPlaying ? <Pause className="h-3.5 w-3.5" /> : <Play className="h-3.5 w-3.5" />}
                  {isPlaying ? 'Pause' : 'Play'}
                </button>
                <button
                  type="button"
                  onClick={handleStepBack}
                  disabled={totalStrokes === 0 || revealedCount <= 0}
                  aria-label="Previous stroke"
                  className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-surface text-fg transition-colors hover:bg-surface-2 disabled:opacity-40"
                >
                  <ChevronLeft className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={handleStepForward}
                  disabled={totalStrokes === 0 || revealedCount >= totalStrokes}
                  aria-label="Next stroke"
                  className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-surface text-fg transition-colors hover:bg-surface-2 disabled:opacity-40"
                >
                  <ChevronRight className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={handleReset}
                  disabled={totalStrokes === 0}
                  aria-label="Reset stroke animation"
                  className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-surface text-fg transition-colors hover:bg-surface-2 disabled:opacity-40"
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                </button>
              </div>

              <div className="mt-2 flex w-full items-center justify-between text-[11px] text-muted">
                <span className="font-mono tabular-nums">
                  {totalStrokes > 0
                    ? `Stroke ${revealedCount} / ${totalStrokes}`
                    : 'No stroke data'}
                </span>
                <label className="inline-flex cursor-pointer items-center gap-1">
                  <input
                    type="checkbox"
                    checked={showNumbers}
                    onChange={(e) => setShowNumbers(e.target.checked)}
                    className="h-3.5 w-3.5 accent-accent"
                  />
                  <span>Numbers</span>
                </label>
              </div>
            </div>

            {/* Right: Readings, Look-alikes & Vocabulary */}
            <div className="space-y-4">
              {/* Kun / On Readings */}
              <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                <div className="rounded-xl border border-line bg-surface-2/40 p-3">
                  <span className="text-[11px] font-semibold tracking-wider text-muted uppercase">
                    Kun&apos;yomi (訓読み)
                  </span>
                  <div className="mt-1.5 flex flex-wrap gap-1.5">
                    {entry && entry.kun.length > 0 ? (
                      entry.kun.map((k) => (
                        <span
                          key={k}
                          className="rounded-md border border-line bg-surface px-2 py-0.5 text-xs font-medium text-fg"
                        >
                          {k}
                        </span>
                      ))
                    ) : (
                      <span className="text-xs text-muted">—</span>
                    )}
                  </div>
                </div>

                <div className="rounded-xl border border-line bg-surface-2/40 p-3">
                  <span className="text-[11px] font-semibold tracking-wider text-muted uppercase">
                    On&apos;yomi (音読み)
                  </span>
                  <div className="mt-1.5 flex flex-wrap gap-1.5">
                    {entry && entry.on.length > 0 ? (
                      entry.on.map((o) => (
                        <span
                          key={o}
                          className="rounded-md border border-indigo/30 bg-indigo-soft px-2 py-0.5 text-xs font-medium text-indigo"
                        >
                          {o}
                        </span>
                      ))
                    ) : (
                      <span className="text-xs text-muted">—</span>
                    )}
                  </div>
                </div>
              </div>

              {/* Look-alike Kanji */}
              {similarGroups.length > 0 && (
                <div className="rounded-xl border border-line bg-surface-2/40 p-3">
                  <span className="text-[11px] font-semibold tracking-wider text-muted uppercase">
                    Look-alike Kanji
                  </span>
                  <div className="mt-2 space-y-2">
                    {similarGroups.map((group, idx) => (
                      <div key={idx} className="text-xs">
                        <div className="flex flex-wrap items-center gap-1.5">
                          {group.kanji.map((k) => (
                            <button
                              key={k}
                              type="button"
                              onClick={() => onSelectKanji?.(k)}
                              className={`inline-flex h-7 w-7 items-center justify-center rounded-md border font-serif text-sm font-bold transition-colors ${
                                k === kanji
                                  ? 'border-accent bg-accent text-white'
                                  : 'border-line bg-surface text-fg hover:border-accent hover:text-accent'
                              }`}
                            >
                              {k}
                            </button>
                          ))}
                          <span className="ml-1 text-muted">{group.meanings}</span>
                        </div>
                        {group.diff && <p className="mt-1 text-[11px] text-muted">{group.diff}</p>}
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Vocabulary Words Using This Kanji */}
              <div>
                <div className="mb-2 flex items-center justify-between">
                  <span className="text-[11px] font-semibold tracking-wider text-muted uppercase">
                    Vocabulary with {kanji}
                  </span>
                  <span className="font-mono text-[11px] text-muted tabular-nums">
                    {relatedVocab.length} words
                  </span>
                </div>
                {relatedVocab.length > 0 ? (
                  <ul className="max-h-56 space-y-1.5 overflow-y-auto pr-1">
                    {relatedVocab.map((v) => (
                      <li
                        key={v.id}
                        className="flex items-center justify-between gap-3 rounded-lg border border-line bg-surface-2/40 px-3 py-2"
                      >
                        <div className="min-w-0 flex-1">
                          <div className="flex flex-wrap items-baseline gap-2">
                            <span className={`${fontClass} text-base font-bold text-fg`}>
                              {v.word}
                            </span>
                            <span className="text-xs text-accent">{v.reading}</span>
                            <span className="font-mono text-[11px] text-muted">{v.romaji}</span>
                          </div>
                          <p className="truncate text-xs text-muted">{v.meaning}</p>
                        </div>
                        {onSpeak && (
                          <button
                            type="button"
                            onClick={() => onSpeak(v.word)}
                            aria-label={`Pronounce ${v.word}`}
                            className="inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-md border border-line bg-surface text-muted transition-colors hover:border-accent hover:text-accent"
                          >
                            <Volume2 className="h-3.5 w-3.5" />
                          </button>
                        )}
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="rounded-lg border border-line bg-surface-2/30 px-3 py-2 text-xs text-muted">
                    No vocabulary cards found for this kanji in the dataset.
                  </p>
                )}
              </div>
            </div>
          </div>
        </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
