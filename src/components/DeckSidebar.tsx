import { useEffect } from 'react';
import { BookOpen, CheckSquare, Layers, RotateCcw, Sparkles, Star, X } from 'lucide-react';
import { CHAPTERS, VOCAB_CARDS } from '../data';
import type { CardProgress, LevelFilter, StudyFilter } from '../types/kanji';
import { getMasteryStatus, isCardDue } from '../utils/srs';

export interface DeckSidebarProps {
  isOpen: boolean;
  onClose: () => void;
  levelFilter: LevelFilter;
  selectedChapters: number[];
  studyFilter: StudyFilter;
  progressMap: Record<string, CardProgress>;
  starredIds: string[];
  onSelectLevel: (level: LevelFilter) => void;
  onSelectChapters: (chapters: number[]) => void;
  onToggleChapter: (chapterNo: number) => void;
  onSelectStudyFilter: (filter: StudyFilter) => void;
}

interface ChapterRow {
  no: number;
  title: string;
  subtitle: string;
  kanjiCount: number;
  totalVocab: number;
  masteredVocab: number;
  learningVocab: number;
}

const ALL_CHAPTERS = Array.from({ length: 20 }, (_, i) => i + 1);
const FIRST_HALF = Array.from({ length: 10 }, (_, i) => i + 1);
const SECOND_HALF = Array.from({ length: 10 }, (_, i) => i + 11);

function buildChapterRows(
  levelFilter: LevelFilter,
  progressMap: Record<string, CardProgress>,
): ChapterRow[] {
  const statsByChapter = new Map<
    number,
    { totalVocab: number; masteredVocab: number; learningVocab: number }
  >();

  for (const card of VOCAB_CARDS) {
    if (levelFilter !== 'all' && card.level !== levelFilter) continue;
    let stat = statsByChapter.get(card.chapterNo);
    if (!stat) {
      stat = { totalVocab: 0, masteredVocab: 0, learningVocab: 0 };
      statsByChapter.set(card.chapterNo, stat);
    }
    stat.totalVocab += 1;
    const mastery = getMasteryStatus(progressMap[card.id]);
    if (mastery === 'mastered') stat.masteredVocab += 1;
    else if (mastery === 'learning') stat.learningVocab += 1;
  }

  if (levelFilter === 'all') {
    return ALL_CHAPTERS.map((no) => {
      const n4 = CHAPTERS.n4.find((c) => c.no === no);
      const n3 = CHAPTERS.n3.find((c) => c.no === no);
      const uniqueKanji = new Set([...(n4?.kanjiChars ?? []), ...(n3?.kanjiChars ?? [])]);
      const stat = statsByChapter.get(no) ?? {
        totalVocab: 0,
        masteredVocab: 0,
        learningVocab: 0,
      };
      return {
        no,
        title: [n4?.title, n3?.title].filter(Boolean).join(' · '),
        subtitle: [n4?.titleEn, n3?.titleEn].filter(Boolean).join(' / '),
        kanjiCount: uniqueKanji.size,
        ...stat,
      };
    });
  }

  const list = levelFilter === 'n3' ? CHAPTERS.n3 : CHAPTERS.n4;
  return list.map((ch) => {
    const stat = statsByChapter.get(ch.no) ?? {
      totalVocab: ch.vocabCount,
      masteredVocab: 0,
      learningVocab: 0,
    };
    return {
      no: ch.no,
      title: ch.title,
      subtitle: ch.titleEn,
      kanjiCount: ch.kanjiChars.length,
      ...stat,
    };
  });
}

function computeQueueCounts(
  levelFilter: LevelFilter,
  selectedChapters: number[],
  progressMap: Record<string, CardProgress>,
  starredSet: Set<string>,
): Record<StudyFilter, number> {
  if (selectedChapters.length === 0) {
    return { due: 0, all: 0, starred: 0, unseen: 0 };
  }
  const chapterSet = new Set(selectedChapters);
  const now = Date.now();
  const seenCrossLevel = new Set<string>();

  let due = 0;
  let all = 0;
  let starred = 0;
  let unseen = 0;

  for (const card of VOCAB_CARDS) {
    if (levelFilter !== 'all' && card.level !== levelFilter) continue;
    if (!chapterSet.has(card.chapterNo)) continue;
    if (levelFilter === 'all') {
      const key = `${card.word}|${card.reading}`;
      if (seenCrossLevel.has(key)) continue;
      seenCrossLevel.add(key);
    }

    all += 1;
    const prog = progressMap[card.id];
    if (isCardDue(prog, now)) due += 1;
    if (!prog) unseen += 1;
    if (starredSet.has(card.id)) starred += 1;
  }

  return { due, all, starred, unseen };
}

export function DeckSidebar({
  isOpen,
  onClose,
  levelFilter,
  selectedChapters,
  studyFilter,
  progressMap,
  starredIds,
  onSelectLevel,
  onSelectChapters,
  onToggleChapter,
  onSelectStudyFilter,
}: DeckSidebarProps) {
  useEffect(() => {
    if (!isOpen) return;
    function handleKeyDown(e: KeyboardEvent) {
      if (e.key === 'Escape' && window.innerWidth < 1024) {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  const starredSet = new Set(starredIds);
  const selectedSet = new Set(selectedChapters);
  const chapterRows = buildChapterRows(levelFilter, progressMap);
  const queueCounts = computeQueueCounts(levelFilter, selectedChapters, progressMap, starredSet);

  const levelOptions: { id: LevelFilter; label: string; sub: string }[] = [
    { id: 'all', label: 'All', sub: 'N3 + N4' },
    { id: 'n3', label: 'N3', sub: '376字' },
    { id: 'n4', label: 'N4', sub: '200字' },
  ];

  const queuePills: {
    id: StudyFilter;
    label: string;
    count: number;
    icon: typeof Layers;
  }[] = [
    { id: 'due', label: 'Due', count: queueCounts.due, icon: BookOpen },
    { id: 'all', label: 'All', count: queueCounts.all, icon: Layers },
    { id: 'starred', label: 'Starred', count: queueCounts.starred, icon: Star },
    { id: 'unseen', label: 'Unseen', count: queueCounts.unseen, icon: Sparkles },
  ];

  const sidebarBody = (
    <div className="flex h-full flex-col bg-surface text-fg">
      {/* Header */}
      <div className="flex items-center justify-between border-b border-line px-4 py-3.5">
        <div>
          <h2 className="font-decol text-sm font-bold tracking-wide text-fg">
            章・デッキ · Deck &amp; Chapters
          </h2>
          <p className="font-maru mt-0.5 text-xs text-muted tabular-nums">
            {selectedChapters.length}/20 chapters · {queueCounts.all} words
          </p>
        </div>
        <button
          type="button"
          onClick={onClose}
          aria-label="Close deck sidebar"
          className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-line text-muted transition-colors hover:bg-surface-2 hover:text-fg lg:hidden"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      {/* Level Switcher */}
      <div className="border-b border-line px-4 py-3">
        <span className="mb-2 block text-[11px] font-semibold tracking-wider text-muted uppercase">
          JLPT Level
        </span>
        <div
          role="group"
          aria-label="JLPT level filter"
          className="grid grid-cols-3 gap-1 rounded-lg border border-line bg-surface-2 p-1"
        >
          {levelOptions.map((opt) => {
            const active = levelFilter === opt.id;
            return (
              <button
                key={opt.id}
                type="button"
                aria-pressed={active}
                onClick={() => onSelectLevel(opt.id)}
                className={`rounded-md px-2 py-1.5 text-center transition-colors ${
                  active
                    ? 'bg-surface text-accent shadow-xs font-semibold border border-line'
                    : 'text-muted hover:text-fg border border-transparent'
                }`}
              >
                <span className="block text-xs leading-tight">{opt.label}</span>
                <span className="block text-[10px] opacity-75 tabular-nums">{opt.sub}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Study Queue Filter Pills */}
      <div className="border-b border-line px-4 py-3">
        <span className="mb-2 block text-[11px] font-semibold tracking-wider text-muted uppercase">
          Study Queue
        </span>
        <div role="group" aria-label="Study queue filter" className="grid grid-cols-2 gap-1.5">
          {queuePills.map((pill) => {
            const Icon = pill.icon;
            const active = studyFilter === pill.id;
            return (
              <button
                key={pill.id}
                type="button"
                aria-pressed={active}
                onClick={() => onSelectStudyFilter(pill.id)}
                className={`flex items-center justify-between rounded-lg border px-2.5 py-1.5 text-xs transition-colors ${
                  active
                    ? 'border-accent bg-accent-soft text-accent font-semibold'
                    : 'border-line bg-surface text-fg hover:bg-surface-2'
                }`}
              >
                <span className="flex items-center gap-1.5">
                  <Icon className="h-3.5 w-3.5 shrink-0" />
                  <span>{pill.label}</span>
                </span>
                <span className="font-mono text-[11px] tabular-nums opacity-85">
                  {pill.count}
                </span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Quick Chapter Presets */}
      <div className="border-b border-line px-4 py-2.5">
        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            onClick={() => onSelectChapters(ALL_CHAPTERS)}
            className="inline-flex items-center gap-1 rounded-md border border-line bg-surface-2 px-2 py-1 text-[11px] font-medium text-fg transition-colors hover:border-accent hover:text-accent"
          >
            <CheckSquare className="h-3 w-3" />
            Tick All
          </button>
          <button
            type="button"
            onClick={() => onSelectChapters(FIRST_HALF)}
            className="rounded-md border border-line bg-surface-2 px-2 py-1 text-[11px] font-medium text-fg transition-colors hover:border-accent hover:text-accent"
          >
            Ch 1–10
          </button>
          <button
            type="button"
            onClick={() => onSelectChapters(SECOND_HALF)}
            className="rounded-md border border-line bg-surface-2 px-2 py-1 text-[11px] font-medium text-fg transition-colors hover:border-accent hover:text-accent"
          >
            Ch 11–20
          </button>
          <button
            type="button"
            onClick={() => onSelectChapters([])}
            className="ml-auto inline-flex items-center gap-1 rounded-md border border-line px-2 py-1 text-[11px] font-medium text-muted transition-colors hover:bg-surface-2 hover:text-fg"
          >
            <RotateCcw className="h-3 w-3" />
            Clear
          </button>
        </div>
      </div>

      {/* Chapter List */}
      <div className="flex-1 overflow-y-auto px-3 py-2.5">
        <ul className="space-y-1.5" aria-label="Chapters">
          {chapterRows.map((ch) => {
            const checked = selectedSet.has(ch.no);
            const masteredPct =
              ch.totalVocab > 0 ? Math.round((ch.masteredVocab / ch.totalVocab) * 100) : 0;
            const learningPct =
              ch.totalVocab > 0 ? Math.round((ch.learningVocab / ch.totalVocab) * 100) : 0;

            return (
              <li key={ch.no}>
                <label
                  className={`flex cursor-pointer items-start gap-2.5 rounded-lg border px-2.5 py-2 transition-colors ${
                    checked
                      ? 'border-line bg-surface-2/60'
                      : 'border-transparent bg-transparent opacity-70 hover:bg-surface-2/40 hover:opacity-100'
                  }`}
                >
                  <input
                    type="checkbox"
                    checked={checked}
                    onChange={() => onToggleChapter(ch.no)}
                    className="mt-1 h-4 w-4 shrink-0 rounded border-line accent-accent"
                    aria-label={`Chapter ${ch.no}: ${ch.subtitle}`}
                  />
                  <div className="min-w-0 flex-1">
                    <div className="flex items-baseline justify-between gap-2">
                      <span className="truncate text-sm font-medium text-fg">
                        <span className="mr-1.5 font-mono text-[11px] text-muted tabular-nums">
                          {String(ch.no).padStart(2, '0')}
                        </span>
                        <span className="font-decol font-bold">{ch.title}</span>
                      </span>
                      <span className="shrink-0 font-mono text-[11px] text-muted tabular-nums">
                        {ch.kanjiCount}字
                      </span>
                    </div>

                    <div className="font-maru mt-0.5 flex items-center justify-between gap-2 text-[11px] text-muted">
                      <span className="truncate">{ch.subtitle}</span>
                      <span className="shrink-0 font-mono tabular-nums">
                        {ch.masteredVocab}/{ch.totalVocab}
                      </span>
                    </div>

                    {/* Mastery progress bar */}
                    <div
                      className="mt-1.5 flex h-1.5 w-full overflow-hidden rounded-full bg-line/70"
                      title={`${masteredPct}% mastered, ${learningPct}% learning`}
                    >
                      {masteredPct > 0 && (
                        <div
                          className="h-full bg-ok transition-all duration-300"
                          style={{ width: `${masteredPct}%` }}
                        />
                      )}
                      {learningPct > 0 && (
                        <div
                          className="h-full bg-indigo transition-all duration-300"
                          style={{ width: `${Math.min(100 - masteredPct, learningPct)}%` }}
                        />
                      )}
                    </div>
                  </div>
                </label>
              </li>
            );
          })}
        </ul>
      </div>
    </div>
  );

  if (!isOpen) {
    return null;
  }

  return (
    <>
      {/* Mobile Drawer Backdrop */}
      <div
        className="fixed inset-0 z-40 bg-black/40 backdrop-blur-[1px] lg:hidden"
        onClick={onClose}
        aria-hidden="true"
      />

      {/* Responsive Aside / Drawer */}
      <aside
        aria-label="Deck filter sidebar"
        className="fixed inset-y-0 left-0 z-50 w-80 max-w-[88vw] border-r border-line shadow-xl lg:static lg:z-auto lg:block lg:h-[calc(100vh-3.75rem)] lg:w-76 lg:shrink-0 lg:shadow-none"
      >
        {sidebarBody}
      </aside>
    </>
  );
}
