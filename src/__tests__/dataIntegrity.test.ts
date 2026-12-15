import { describe, expect, it } from 'vitest';
import {
  CHAPTERS,
  DATA_COUNTS,
  KANJI_LIST,
  READING_PASSAGES,
  SIMILAR_GROUPS,
  STROKES,
  VOCAB_BY_ID,
  VOCAB_CARDS,
  getChaptersForLevel,
  getKanjiEntry,
  getStrokesForKanji,
  getVocabForKanji,
  getVocabForSelection,
} from '../data';
import { kanaToRomaji, katakanaToHiragana } from '../utils/romaji';

describe('Extracted Kanji & Vocab Data Integrity', () => {
  it('contains exact JLPT N3 (376) and N4 (200) kanji and chapter counts', () => {
    expect(DATA_COUNTS.n3Kanji).toBe(376);
    expect(DATA_COUNTS.n4Kanji).toBe(200);
    expect(DATA_COUNTS.n3Chapters).toBe(20);
    expect(DATA_COUNTS.n4Chapters).toBe(20);

    expect(CHAPTERS.n3).toHaveLength(20);
    expect(CHAPTERS.n4).toHaveLength(20);

    const n3Entries = KANJI_LIST.filter((k) => k.level === 'n3');
    const n4Entries = KANJI_LIST.filter((k) => k.level === 'n4');
    expect(n3Entries).toHaveLength(376);
    expect(n4Entries).toHaveLength(200);

    const n3ChapterKanjiCount = CHAPTERS.n3.reduce((sum, ch) => sum + ch.kanjiChars.length, 0);
    const n4ChapterKanjiCount = CHAPTERS.n4.reduce((sum, ch) => sum + ch.kanjiChars.length, 0);
    expect(n3ChapterKanjiCount).toBe(376);
    expect(n4ChapterKanjiCount).toBe(200);
  });

  it('has non-empty, unique vocab cards with readings, romaji, meanings, and example sentences', () => {
    expect(VOCAB_CARDS.length).toBeGreaterThan(2000);
    expect(DATA_COUNTS.totalVocab).toBe(VOCAB_CARDS.length);

    const seenIds = new Set<string>();
    let sentenceCount = 0;

    for (const card of VOCAB_CARDS) {
      expect(card.id.trim().length).toBeGreaterThan(0);
      expect(seenIds.has(card.id)).toBe(false);
      seenIds.add(card.id);

      expect(VOCAB_BY_ID[card.id]).toBe(card);
      expect(card.word.trim().length).toBeGreaterThan(0);
      expect(card.reading.trim().length).toBeGreaterThan(0);
      expect(card.romaji.trim().length).toBeGreaterThan(0);
      expect(card.meaning.trim().length).toBeGreaterThan(0);
      expect(['n3', 'n4']).toContain(card.level);
      expect(card.chapterNo).toBeGreaterThanOrEqual(1);
      expect(card.chapterNo).toBeLessThanOrEqual(20);
      expect(card.primaryKanji.trim().length).toBeGreaterThan(0);
      expect(Array.isArray(card.kanjiChars)).toBe(true);
      expect(card.kanjiChars.length).toBeGreaterThan(0);

      if (card.sentence.trim().length > 0) {
        sentenceCount += 1;
      }
    }

    expect(sentenceCount).toBeGreaterThan(1000);
    expect(DATA_COUNTS.withSentences).toBe(sentenceCount);
  });

  it('contains valid SVG stroke paths in strokes.json for kanji entries', () => {
    const strokeKeys = Object.keys(STROKES);
    expect(strokeKeys.length).toBeGreaterThan(500);

    // Every kanji in strokes.json has valid 7-tuple KanjiVG segments
    for (const [kanji, segments] of Object.entries(STROKES)) {
      expect(kanji.length).toBeGreaterThan(0);
      expect(Array.isArray(segments)).toBe(true);
      expect(segments.length).toBeGreaterThan(0);

      for (const seg of segments) {
        expect(seg).toHaveLength(7);
        const [path, x1, y1, x2, y2, x3, y3] = seg;
        expect(typeof path).toBe('string');
        expect(path.trim()).toMatch(/^[Mm]/);
        for (const coord of [x1, y1, x2, y2, x3, y3]) {
          expect(typeof coord).toBe('number');
          expect(Number.isFinite(coord)).toBe(true);
        }
      }
    }

    // Spot-check helper lookup against known extracted kanji
    const sampleKanji = KANJI_LIST[0].kanji;
    expect(getStrokesForKanji(sampleKanji).length).toBeGreaterThan(0);
    expect(getStrokesForKanji('?')).toEqual([]);
  });

  it('includes similar groups, reading passages, and working data lookup helpers', () => {
    expect(SIMILAR_GROUPS.length).toBeGreaterThan(0);
    expect(READING_PASSAGES.length).toBeGreaterThan(0);

    expect(getChaptersForLevel('n3')).toHaveLength(20);
    expect(getChaptersForLevel('n4')).toHaveLength(20);
    expect(getChaptersForLevel('all')).toHaveLength(40);

    const n4First = KANJI_LIST.find((k) => k.level === 'n4')!;
    expect(getKanjiEntry(n4First.kanji, 'n4')?.level).toBe('n4');
    expect(getVocabForKanji(n4First.kanji, 'n4').length).toBeGreaterThan(0);

    expect(getVocabForSelection('n3', [])).toEqual([]);
    const n3Ch1 = getVocabForSelection('n3', [1]);
    expect(n3Ch1.length).toBeGreaterThan(0);
    expect(n3Ch1.every((c) => c.level === 'n3' && c.chapterNo === 1)).toBe(true);
  });

  it('converts kana readings to Modified Hepburn romaji accurately', () => {
    expect(katakanaToHiragana('カタカナ')).toBe('かたかな');
    expect(kanaToRomaji('しんぶん')).toBe('shinbun');
    expect(kanaToRomaji('きっぷ')).toBe('kippu');
    expect(kanaToRomaji('かんい')).toBe("kan'i");
    expect(kanaToRomaji('コーヒー')).toBe('koohii');
  });
});
