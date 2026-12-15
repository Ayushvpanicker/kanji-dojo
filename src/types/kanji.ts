export type JlptLevel = 'n3' | 'n4';
export type LevelFilter = 'all' | JlptLevel;
export type StudyFilter = 'due' | 'all' | 'starred' | 'unseen';
export type CardDirection = 'jp-to-en' | 'en-to-jp';
export type StudyMode = 'flashcards' | 'cloze' | 'rush' | 'browser';
export type ThemeMode = 'light' | 'dark';
export type KanjiFontStyle = 'serif' | 'brush' | 'maru';
export type MascotMood = 'idle' | 'thinking' | 'happy' | 'encourage' | 'celebrate';

export interface MascotMessage {
  jp: string;
  en: string;
}

/** 1 = Again, 2 = Hard, 3 = Good, 4 = Easy */
export type SrsRating = 1 | 2 | 3 | 4;

export type MasteryStatus = 'new' | 'learning' | 'mastered';

export interface VocabCard {
  id: string;
  word: string;
  reading: string;
  romaji: string;
  meaning: string;
  sentence: string;
  level: JlptLevel;
  chapterNo: number;
  chapterTitle: string;
  chapterTitleEn: string;
  kanjiChars: string[];
  primaryKanji: string;
}

export interface KanjiEntry {
  kanji: string;
  level: JlptLevel;
  chapterNo: number;
  chapterTitle: string;
  chapterTitleEn: string;
  sec?: string;
  kun: string[];
  on: string[];
  meaning: string;
  vocabIds: string[];
}

export interface ChapterInfo {
  level: JlptLevel;
  no: number;
  title: string;
  titleReading: string;
  titleEn: string;
  kanjiChars: string[];
  vocabCount: number;
}

export interface SimilarGroup {
  kanji: string[];
  meanings: string;
  diff: string;
}

export interface ReadingPassage {
  chapterNo: number;
  kanji: string[];
  japanese: string;
  english: string;
}

/**
 * KanjiVG stroke segment in a 109x109 coordinate space:
 * [svgPath, startX, startY, midX, midY, endX, endY]
 */
export type StrokeSegment = [string, number, number, number, number, number, number];

export type StrokesMap = Record<string, StrokeSegment[]>;

export interface VocabDatasetCounts {
  n3Kanji: number;
  n4Kanji: number;
  n3Chapters: number;
  n4Chapters: number;
  totalVocab: number;
  withSentences: number;
}

export interface VocabDataset {
  chapters: {
    n3: ChapterInfo[];
    n4: ChapterInfo[];
  };
  kanji: KanjiEntry[];
  vocab: VocabCard[];
  similar: SimilarGroup[];
  passages: ReadingPassage[];
  counts: VocabDatasetCounts;
}

export interface CardProgress {
  cardId: string;
  reps: number;
  /** Interval in days (0 represents immediate/10-minute relearning step). */
  interval: number;
  ease: number;
  lapses: number;
  dueAt: number;
  lastReviewedAt: number;
  lastRating: SrsRating;
}
