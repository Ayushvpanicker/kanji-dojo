import rawVocab from './vocab.json';
import rawStrokes from './strokes.json';
import type {
  ChapterInfo,
  JlptLevel,
  KanjiEntry,
  LevelFilter,
  ReadingPassage,
  SimilarGroup,
  StrokeSegment,
  StrokesMap,
  VocabCard,
  VocabDataset,
  VocabDatasetCounts,
} from '../types/kanji';

export const dataset = rawVocab as unknown as VocabDataset;
export const STROKES = rawStrokes as unknown as StrokesMap;

export const CHAPTERS: { n3: ChapterInfo[]; n4: ChapterInfo[] } = dataset.chapters;
export const KANJI_LIST: KanjiEntry[] = dataset.kanji;
export const VOCAB_CARDS: VocabCard[] = dataset.vocab;
export const SIMILAR_GROUPS: SimilarGroup[] = dataset.similar;
export const READING_PASSAGES: ReadingPassage[] = dataset.passages;
export const DATA_COUNTS: VocabDatasetCounts = dataset.counts;

export const VOCAB_BY_ID: Record<string, VocabCard> = Object.fromEntries(
  VOCAB_CARDS.map((card) => [card.id, card]),
);

const KANJI_ENTRIES_BY_CHAR = new Map<string, KanjiEntry[]>();
for (const entry of KANJI_LIST) {
  const existing = KANJI_ENTRIES_BY_CHAR.get(entry.kanji);
  if (existing) {
    existing.push(entry);
  } else {
    KANJI_ENTRIES_BY_CHAR.set(entry.kanji, [entry]);
  }
}

/**
 * Looks up metadata for a kanji character, preferring the requested JLPT level when a kanji exists in both N3 and N4.
 */
export function getKanjiEntry(
  char: string,
  preferredLevel?: JlptLevel,
): KanjiEntry | undefined {
  const matches = KANJI_ENTRIES_BY_CHAR.get(char);
  if (!matches || matches.length === 0) return undefined;
  if (preferredLevel) {
    const exact = matches.find((m) => m.level === preferredLevel);
    if (exact) return exact;
  }
  return matches[0];
}

/**
 * Returns all vocabulary cards containing the specified kanji character (deduplicated by word+reading when levelFilter is 'all').
 */
export function getVocabForKanji(
  char: string,
  levelFilter: LevelFilter = 'all',
): VocabCard[] {
  const filtered = VOCAB_CARDS.filter((card) => {
    if (levelFilter !== 'all' && card.level !== levelFilter) return false;
    return card.primaryKanji === char || card.kanjiChars.includes(char);
  });
  if (levelFilter !== 'all') return filtered;

  const seen = new Set<string>();
  return filtered.filter((card) => {
    const key = `${card.word}|${card.reading}`;
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

/**
 * Returns any look-alike kanji groups containing the specified kanji character.
 */
export function getSimilarGroupsForKanji(char: string): SimilarGroup[] {
  return SIMILAR_GROUPS.filter((g) => g.kanji.includes(char));
}

/**
 * Returns KanjiVG stroke segments for the given kanji character, or an empty array if unavailable.
 */
export function getStrokesForKanji(char: string): StrokeSegment[] {
  return STROKES[char] ?? [];
}

/**
 * Returns chapter descriptors for the selected level filter.
 */
export function getChaptersForLevel(level: LevelFilter): ChapterInfo[] {
  if (level === 'n3') return CHAPTERS.n3;
  if (level === 'n4') return CHAPTERS.n4;
  return [...CHAPTERS.n4, ...CHAPTERS.n3];
}

/**
 * Filters vocabulary cards by JLPT level and selected chapter numbers.
 * Returns an empty list if selectedChapters is empty.
 * When level === 'all' and deduplicateCrossLevel is true (default), overlapping words across N3/N4 are returned once.
 */
export function getVocabForSelection(
  level: LevelFilter,
  selectedChapters: number[],
  deduplicateCrossLevel: boolean = true,
): VocabCard[] {
  if (selectedChapters.length === 0) return [];
  const chapterSet = new Set(selectedChapters);
  const filtered = VOCAB_CARDS.filter((card) => {
    if (level !== 'all' && card.level !== level) return false;
    return chapterSet.has(card.chapterNo);
  });

  if (level !== 'all' || !deduplicateCrossLevel) {
    return filtered;
  }

  const seen = new Set<string>();
  return filtered.filter((card) => {
    const key = `${card.word}|${card.reading}`;
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}
