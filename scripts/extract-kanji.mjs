import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..');
const DEFAULT_SOURCE = 'c:/Users/ayush/Downloads/Kanji_Master_N3_N4.html';
const SOURCE_PATH = process.argv[2] ? path.resolve(process.argv[2]) : DEFAULT_SOURCE;
const OUT_DIR = path.join(ROOT, 'src', 'data');

const DIGRAPHS = {
  きゃ: 'kya', きゅ: 'kyu', きょ: 'kyo',
  しゃ: 'sha', しゅ: 'shu', しょ: 'sho',
  ちゃ: 'cha', ちゅ: 'chu', ちょ: 'cho',
  にゃ: 'nya', にゅ: 'nyu', にょ: 'nyo',
  ひゃ: 'hya', ひゅ: 'hyu', ひょ: 'hyo',
  みゃ: 'mya', みゅ: 'myu', みょ: 'myo',
  りゃ: 'rya', りゅ: 'ryu', りょ: 'ryo',
  ぎゃ: 'gya', ぎゅ: 'gyu', ぎょ: 'gyo',
  じゃ: 'ja',  じゅ: 'ju',  じょ: 'jo',
  ぢゃ: 'ja',  ぢゅ: 'ju',  ぢょ: 'jo',
  びゃ: 'bya', びゅ: 'byu', びょ: 'byo',
  ぴゃ: 'pya', ぴゅ: 'pyu', ぴょ: 'pyo',
  ふぁ: 'fa',  ふぃ: 'fi',  ふぇ: 'fe',  ふぉ: 'fo',
  てぃ: 'ti',  でぃ: 'di',  うぃ: 'wi',  うぇ: 'we',  うぉ: 'wo',
  ゔぁ: 'va',  ゔぃ: 'vi',  ゔぇ: 've',  ゔぉ: 'vo',
  しぇ: 'she', ちぇ: 'che', じぇ: 'je',
};

const MONOGRAPHS = {
  あ: 'a',  い: 'i',  う: 'u',  え: 'e',  お: 'o',
  か: 'ka', き: 'ki', く: 'ku', け: 'ke', こ: 'ko',
  さ: 'sa', し: 'shi',す: 'su', せ: 'se', そ: 'so',
  た: 'ta', ち: 'chi',つ: 'tsu',て: 'te', と: 'to',
  な: 'na', に: 'ni', ぬ: 'nu', ね: 'ne', の: 'no',
  は: 'ha', ひ: 'hi', ふ: 'fu', へ: 'he', ほ: 'ho',
  ま: 'ma', み: 'mi', む: 'mu', め: 'me', も: 'mo',
  や: 'ya', ゆ: 'yu', よ: 'yo',
  ら: 'ra', り: 'ri', る: 'ru', れ: 're', ろ: 'ro',
  わ: 'wa', ゐ: 'wi', ゑ: 'we', を: 'o',  ん: 'n',
  が: 'ga', ぎ: 'gi', ぐ: 'gu', げ: 'ge', ご: 'go',
  ざ: 'za', じ: 'ji', ず: 'zu', ぜ: 'ze', ぞ: 'zo',
  だ: 'da', ぢ: 'ji', づ: 'zu', で: 'de', ど: 'do',
  ば: 'ba', び: 'bi', ぶ: 'bu', べ: 'be', ぼ: 'bo',
  ぱ: 'pa', ぴ: 'pi', ぷ: 'pu', ぺ: 'pe', ぽ: 'po',
  ぁ: 'a',  ぃ: 'i',  ぅ: 'u',  ぇ: 'e',  ぉ: 'o',
  ゃ: 'ya', ゅ: 'yu', ょ: 'yo', ゎ: 'wa', ゔ: 'vu',
};

function katakanaToHiragana(input) {
  let out = '';
  for (let i = 0; i < input.length; i++) {
    const code = input.charCodeAt(i);
    if (code >= 0x30a1 && code <= 0x30f6) {
      out += String.fromCharCode(code - 0x60);
    } else {
      out += input[i];
    }
  }
  return out;
}

function kanaToRomaji(kana) {
  if (!kana) return '';
  const hira = katakanaToHiragana(kana.trim());
  let result = '';
  let i = 0;

  while (i < hira.length) {
    const ch = hira[i];
    if (ch === 'っ') {
      const nextTwo = hira.slice(i + 1, i + 3);
      const nextOne = hira[i + 1] ?? '';
      const nextRomaji = DIGRAPHS[nextTwo] ?? MONOGRAPHS[nextOne] ?? '';
      if (nextRomaji) {
        if (nextRomaji.startsWith('ch')) {
          result += 't';
        } else if (/[bcdfghjklmnpqrstvwxyz]/.test(nextRomaji[0])) {
          result += nextRomaji[0];
        }
      }
      i += 1;
      continue;
    }
    if (ch === 'ー') {
      const lastChar = result[result.length - 1];
      if (lastChar && /[aeiou]/.test(lastChar)) {
        result += lastChar;
      }
      i += 1;
      continue;
    }
    const pair = hira.slice(i, i + 2);
    if (DIGRAPHS[pair]) {
      result += DIGRAPHS[pair];
      i += 2;
      continue;
    }
    if (ch === 'ん') {
      const next = hira[i + 1] ?? '';
      const nextRomaji = MONOGRAPHS[next] ?? '';
      result += nextRomaji && /^[aiueoy]/.test(nextRomaji) ? "n'" : 'n';
      i += 1;
      continue;
    }
    result += MONOGRAPHS[ch] ?? ch;
    i += 1;
  }
  return result;
}

function extractKanjiChars(word) {
  const matches = word.match(/[\u4E00-\u9FAF\u3400-\u4DBF]/g) ?? [];
  return [...new Set(matches)];
}

function main() {
  if (!fs.existsSync(SOURCE_PATH)) {
    throw new Error(`Source HTML file not found: ${SOURCE_PATH}`);
  }

  const html = fs.readFileSync(SOURCE_PATH, 'utf8');
  const scripts = [...html.matchAll(/<script[^>]*>([\s\S]*?)<\/script>/gi)].map((m) => m[1]);
  if (scripts.length < 3) {
    throw new Error(`Expected at least 3 <script> blocks in ${SOURCE_PATH}, found ${scripts.length}`);
  }

  const sandbox = { window: {}, module: { exports: {} } };
  vm.runInNewContext(scripts[0], sandbox); // window.N3BOOK
  vm.runInNewContext(scripts[1], sandbox); // window.KSTROKES

  const s2 = scripts[2];
  const levelsStart = s2.indexOf('const LEVELS =');
  const bookIdx = s2.indexOf('const BOOK =', levelsStart);
  const rd3Start = s2.indexOf('const RD3 =');
  const rd3End = s2.indexOf('/* ---------- reading practice', rd3Start);

  if (levelsStart < 0 || bookIdx < 0 || rd3Start < 0 || rd3End < 0) {
    throw new Error('Could not locate LEVELS or RD3 blocks in source script.');
  }

  const code = `${s2.slice(levelsStart, bookIdx)}\n${s2.slice(rd3Start, rd3End)}\nmodule.exports = { LEVELS, RD3 };`;
  vm.runInNewContext(code, sandbox);

  const { LEVELS, RD3 } = sandbox.module.exports;
  const BOOK = sandbox.window.N3BOOK || { words: {}, similar: [] };
  const KSTROKES = sandbox.window.KSTROKES || {};

  // Build sentence lookup from N3BOOK.words so overlapping N4 words can also receive sentences
  const sentenceByWordReading = new Map();
  for (const list of Object.values(BOOK.words || {})) {
    for (const [w, r, , s] of list) {
      if (w && r && s && !sentenceByWordReading.has(`${w}|${r}`)) {
        sentenceByWordReading.set(`${w}|${r}`, s);
      }
    }
  }

  // Merge N3BOOK.words into N3 chapters 1-20
  const n3Lessons = (LEVELS.n3?.lessons || []).filter((l) => l.no <= 20);
  const n4Lessons = (LEVELS.n4?.lessons || []).filter((l) => l.no <= 20);

  for (const lesson of n3Lessons) {
    for (const kEntry of lesson.kanji) {
      const existing = new Map(kEntry.words.map((w) => [`${w.w}|${w.r}`, w]));
      for (const [w, r, m, s] of BOOK.words[kEntry.k] || []) {
        const key = `${w}|${r}`;
        const hit = existing.get(key);
        if (hit) {
          if (!hit.s && s) hit.s = s;
        } else {
          const added = { w, r, en: m, s: s || '' };
          kEntry.words.push(added);
          existing.set(key, added);
        }
      }
    }
  }

  const chapters = { n3: [], n4: [] };
  const kanji = [];
  const vocab = [];
  const vocabByLevelKey = new Map();
  let vocabSeq = 0;

  const processLevel = (levelKey, lessons) => {
    for (const lesson of lessons) {
      const chapterKanjiChars = [];
      let chapterVocabCount = 0;

      for (const kEntry of lesson.kanji) {
        chapterKanjiChars.push(kEntry.k);
        const kanjiVocabIds = [];

        // Repair rare malformed entries (e.g. N4 Ch20 引 has { w: " drawer" } from split comma)
        const cleanedWords = [];
        for (const rawWord of kEntry.words || []) {
          if (!rawWord.r || !rawWord.en) {
            if (rawWord.w && cleanedWords.length > 0 && rawWord.w.startsWith(' ')) {
              cleanedWords[cleanedWords.length - 1].en += `, ${rawWord.w.trim()}`;
            }
            continue;
          }
          cleanedWords.push({ ...rawWord });
        }

        for (const w of cleanedWords) {
          const word = String(w.w).trim();
          const reading = String(w.r).trim();
          const meaning = String(w.en).trim();
          if (!word || !reading || !meaning) continue;

          const dedupeKey = `${levelKey}|${word}|${reading}`;
          let card = vocabByLevelKey.get(dedupeKey);

          const sentence = (w.s && String(w.s).trim()) || sentenceByWordReading.get(`${word}|${reading}`) || '';

          if (!card) {
            vocabSeq += 1;
            const id = `${levelKey}-${String(vocabSeq).padStart(4, '0')}`;
            const kanjiChars = extractKanjiChars(word);
            card = {
              id,
              word,
              reading,
              romaji: kanaToRomaji(reading),
              meaning,
              sentence,
              level: levelKey,
              chapterNo: lesson.no,
              chapterTitle: lesson.title,
              chapterTitleEn: lesson.titleEn,
              kanjiChars: kanjiChars.length > 0 ? kanjiChars : [kEntry.k],
              primaryKanji: kEntry.k,
            };
            vocabByLevelKey.set(dedupeKey, card);
            vocab.push(card);
            chapterVocabCount += 1;
          } else if (!card.sentence && sentence) {
            card.sentence = sentence;
          }

          if (!kanjiVocabIds.includes(card.id)) {
            kanjiVocabIds.push(card.id);
          }
        }

        kanji.push({
          kanji: kEntry.k,
          level: levelKey,
          chapterNo: lesson.no,
          chapterTitle: lesson.title,
          chapterTitleEn: lesson.titleEn,
          ...(kEntry.sec ? { sec: kEntry.sec } : {}),
          kun: kEntry.kun || [],
          on: kEntry.on || [],
          meaning: kEntry.en,
          vocabIds: kanjiVocabIds,
        });
      }

      chapters[levelKey].push({
        level: levelKey,
        no: lesson.no,
        title: lesson.title,
        titleReading: lesson.titleReading,
        titleEn: lesson.titleEn,
        kanjiChars: chapterKanjiChars,
        vocabCount: chapterVocabCount,
      });
    }
  };

  processLevel('n3', n3Lessons);
  processLevel('n4', n4Lessons);

  const similar = (BOOK.similar || []).map((item) => ({
    kanji: item.ks || [],
    meanings: item.meanings || '',
    diff: item.diff || '',
  }));

  const passages = Object.entries(RD3 || {})
    .map(([chKey, val]) => ({
      chapterNo: Number(chKey),
      kanji: val.k || [],
      japanese: val.c?.[0] || '',
      english: val.c?.[1] || '',
    }))
    .sort((a, b) => a.chapterNo - b.chapterNo);

  const n3KanjiCount = kanji.filter((k) => k.level === 'n3').length;
  const n4KanjiCount = kanji.filter((k) => k.level === 'n4').length;
  const withSentences = vocab.filter((v) => v.sentence.length > 0).length;

  const vocabDataset = {
    chapters,
    kanji,
    vocab,
    similar,
    passages,
    counts: {
      n3Kanji: n3KanjiCount,
      n4Kanji: n4KanjiCount,
      n3Chapters: chapters.n3.length,
      n4Chapters: chapters.n4.length,
      totalVocab: vocab.length,
      withSentences,
    },
  };

  fs.mkdirSync(OUT_DIR, { recursive: true });
  fs.writeFileSync(path.join(OUT_DIR, 'vocab.json'), JSON.stringify(vocabDataset, null, 2), 'utf8');
  fs.writeFileSync(path.join(OUT_DIR, 'strokes.json'), JSON.stringify(KSTROKES), 'utf8');

  console.log('Extraction complete:');
  console.log(`  N3: ${n3KanjiCount} kanji across ${chapters.n3.length} chapters`);
  console.log(`  N4: ${n4KanjiCount} kanji across ${chapters.n4.length} chapters`);
  console.log(`  Vocab cards: ${vocab.length} (${withSentences} with example sentences)`);
  console.log(`  Similar groups: ${similar.length}`);
  console.log(`  Reading passages: ${passages.length}`);
  console.log(`  Stroke entries: ${Object.keys(KSTROKES).length}`);
}

main();
