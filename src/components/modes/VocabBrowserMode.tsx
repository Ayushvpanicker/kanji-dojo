import { useState } from 'react';
import { Search, Star, Volume2, X } from 'lucide-react';
import { getMasteryStatus } from '../../utils/srs';
import type {
  CardProgress,
  JlptLevel,
  KanjiFontStyle,
  MasteryStatus,
  VocabCard,
} from '../../types/kanji';

function getFontClass(style: KanjiFontStyle = 'serif'): string {
  if (style === 'brush') return 'font-brush';
  if (style === 'maru') return 'font-maru';
  return 'font-serif';
}

export interface VocabBrowserModeProps {
  cards: VocabCard[];
  progress: Record<string, CardProgress>;
  starredIds: string[];
  onToggleStar: (cardId: string) => void;
  onSpeak: (text: string) => void;
  onInspectKanji: (kanji: string, preferredLevel?: JlptLevel) => void;
  kanjiFontStyle?: KanjiFontStyle;
}

type BrowserFilter = 'all' | MasteryStatus | 'starred';

const PAGE_SIZE = 60;

const MASTERY_STYLES: Record<
  MasteryStatus,
  { label: string; className: string }
> = {
  new: {
    label: 'New',
    className: 'border-line bg-surface-2/80 text-muted',
  },
  learning: {
    label: 'Learning',
    className: 'border-indigo/30 bg-indigo-soft text-indigo',
  },
  mastered: {
    label: 'Mastered',
    className: 'border-ok/30 bg-ok-soft text-ok',
  },
};

export function VocabBrowserMode({
  cards,
  progress,
  starredIds,
  onToggleStar,
  onSpeak,
  onInspectKanji,
  kanjiFontStyle = 'serif',
}: VocabBrowserModeProps) {
  const jpFontClass = getFontClass(kanjiFontStyle);
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<BrowserFilter>('all');
  const [visibleLimit, setVisibleLimit] = useState(PAGE_SIZE);

  const starredSet = new Set(starredIds);
  const normalizedQuery = query.trim().toLowerCase();

  const filteredCards = cards.filter((card) => {
    if (statusFilter === 'starred' && !starredSet.has(card.id)) {
      return false;
    }
    if (
      statusFilter !== 'all' &&
      statusFilter !== 'starred' &&
      getMasteryStatus(progress[card.id]) !== statusFilter
    ) {
      return false;
    }
    if (!normalizedQuery) return true;
    return (
      card.word.toLowerCase().includes(normalizedQuery) ||
      card.reading.toLowerCase().includes(normalizedQuery) ||
      card.romaji.toLowerCase().includes(normalizedQuery) ||
      card.meaning.toLowerCase().includes(normalizedQuery)
    );
  });

  const visibleCards = filteredCards.slice(0, visibleLimit);
  const remaining = filteredCards.length - visibleCards.length;

  const handleQueryChange = (value: string) => {
    setQuery(value);
    setVisibleLimit(PAGE_SIZE);
  };

  const handleFilterChange = (next: BrowserFilter) => {
    setStatusFilter(next);
    setVisibleLimit(PAGE_SIZE);
  };

  return (
    <section
      aria-label="Vocab Deck Explorer"
      className="mx-auto max-w-5xl space-y-5"
    >
      {/* Search & Filter Toolbar */}
      <div className="rounded-xl border border-line bg-surface p-4">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="font-serif text-lg font-bold text-fg sm:text-xl">
              Vocab Deck Explorer
            </h1>
            <p className="text-xs text-muted tabular-nums">
              Showing {filteredCards.length} of {cards.length} vocabulary cards
            </p>
          </div>

          <div className="relative w-full sm:max-w-sm">
            <Search
              aria-hidden="true"
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted"
            />
            <input
              type="search"
              value={query}
              onChange={(e) => handleQueryChange(e.target.value)}
              placeholder="Search kanji, kana, romaji, or meaning…"
              aria-label="Search vocabulary"
              className="w-full rounded-lg border border-line bg-bg py-2 pl-9 pr-8 text-sm text-fg placeholder:text-muted focus:border-accent focus:outline-none"
            />
            {query && (
              <button
                type="button"
                onClick={() => handleQueryChange('')}
                aria-label="Clear search"
                className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded p-0.5 text-muted hover:text-fg"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            )}
          </div>
        </div>

        {/* Mastery Filter Pills */}
        <div
          role="group"
          aria-label="Filter by mastery status"
          className="mt-3 flex flex-wrap items-center gap-1.5"
        >
          {(
            [
              { id: 'all', label: 'All' },
              { id: 'new', label: 'New' },
              { id: 'learning', label: 'Learning' },
              { id: 'mastered', label: 'Mastered' },
              { id: 'starred', label: 'Starred' },
            ] as const
          ).map((pill) => {
            const active = statusFilter === pill.id;
            return (
              <button
                key={pill.id}
                type="button"
                aria-pressed={active}
                onClick={() => handleFilterChange(pill.id)}
                className={`rounded-full border px-3 py-1 text-xs font-medium transition ${
                  active
                    ? 'border-accent bg-accent-soft text-accent'
                    : 'border-line bg-bg text-muted hover:border-accent/40 hover:text-fg'
                }`}
              >
                {pill.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Empty State */}
      {filteredCards.length === 0 ? (
        <div className="washi-surface rounded-2xl border border-line p-8 text-center">
          <p className="font-serif text-lg font-bold text-fg">
            No matching vocabulary found
          </p>
          <p className="mt-1 text-sm text-muted">
            Try clearing your search query or selecting more chapters in the
            sidebar.
          </p>
        </div>
      ) : (
        <>
          {/* Vocabulary Grid */}
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
            {visibleCards.map((card) => {
              const mastery = getMasteryStatus(progress[card.id]);
              const masteryBadge = MASTERY_STYLES[mastery];
              const isStarred = starredSet.has(card.id);

              return (
                <article
                  key={card.id}
                  className="flex flex-col justify-between rounded-xl border border-line bg-surface p-4 transition hover:border-accent/40"
                >
                  <div>
                    <div className="flex items-start justify-between gap-3">
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-baseline gap-2">
                          <span className={`${jpFontClass} text-2xl font-bold text-fg`}>
                            {card.word}
                          </span>
                          <span className="text-sm font-medium text-indigo">
                            {card.reading}
                          </span>
                          <span className="font-mono text-xs text-muted">
                            {card.romaji}
                          </span>
                        </div>
                        <p className="mt-1 text-sm font-medium text-fg">
                          {card.meaning}
                        </p>
                      </div>

                      {/* Quick Actions */}
                      <div className="flex shrink-0 items-center gap-1">
                        <button
                          type="button"
                          onClick={() => onSpeak(card.word)}
                          aria-label={`Speak ${card.word}`}
                          title="Speak pronunciation"
                          className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-bg text-muted transition hover:border-accent/50 hover:text-accent"
                        >
                          <Volume2 className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => onToggleStar(card.id)}
                          aria-label={
                            isStarred
                              ? `Unstar ${card.word}`
                              : `Star ${card.word}`
                          }
                          aria-pressed={isStarred}
                          title={isStarred ? 'Remove star' : 'Star word'}
                          className={`inline-flex h-8 w-8 items-center justify-center rounded-lg border transition ${
                            isStarred
                              ? 'border-warn/50 bg-accent-soft text-warn'
                              : 'border-line bg-bg text-muted hover:border-warn/50 hover:text-warn'
                          }`}
                        >
                          <Star
                            className={`h-3.5 w-3.5 ${
                              isStarred ? 'fill-current' : ''
                            }`}
                          />
                        </button>
                      </div>
                    </div>

                    {card.sentence && (
                      <p className="mt-2.5 rounded-lg border border-line/70 bg-bg/70 px-2.5 py-1.5 text-xs leading-relaxed text-muted">
                        {card.sentence}
                      </p>
                    )}
                  </div>

                  {/* Footer: Mastery Pill, Chapter, and Kanji Inspector Chips */}
                  <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-line/70 pt-2.5">
                    <div className="flex items-center gap-1.5">
                      <span
                        className={`rounded-full border px-2 py-0.5 text-[11px] font-medium ${masteryBadge.className}`}
                      >
                        {masteryBadge.label}
                      </span>
                      <span className="rounded border border-line bg-bg px-1.5 py-0.5 font-mono text-[10px] uppercase text-muted">
                        {card.level} · Ch.{card.chapterNo}
                      </span>
                    </div>

                    {card.kanjiChars.length > 0 && (
                      <div className="flex flex-wrap items-center gap-1">
                        {card.kanjiChars.map((ch) => (
                          <button
                            key={ch}
                            type="button"
                            onClick={() => onInspectKanji(ch, card.level)}
                            aria-label={`Inspect kanji ${ch}`}
                            title={`Inspect ${ch} strokes & readings`}
                            className={`inline-flex h-6 min-w-6 items-center justify-center rounded border border-line bg-bg px-1.5 ${jpFontClass} text-xs font-bold text-fg transition hover:border-accent hover:text-accent`}
                          >
                            {ch}
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                </article>
              );
            })}
          </div>

          {remaining > 0 && (
            <div className="flex justify-center pt-2">
              <button
                type="button"
                onClick={() => setVisibleLimit((prev) => prev + PAGE_SIZE)}
                className="rounded-xl border border-line bg-surface px-5 py-2.5 text-sm font-medium text-fg transition hover:border-accent/50 hover:bg-surface-2/50 tabular-nums"
              >
                Show {Math.min(PAGE_SIZE, remaining)} more ({remaining} remaining)
              </button>
            </div>
          )}
        </>
      )}
    </section>
  );
}
