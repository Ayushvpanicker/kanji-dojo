const DIGRAPHS: Record<string, string> = {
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

const MONOGRAPHS: Record<string, string> = {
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

/**
 * Normalizes Katakana characters in a string to Hiragana so a single lookup table handles both.
 */
export function katakanaToHiragana(input: string): string {
  let out = '';
  for (let i = 0; i < input.length; i++) {
    const code = input.charCodeAt(i);
    // Katakana ァ (0x30A1) .. ヶ (0x30F6) -> Hiragana ぁ (0x3041) .. ゖ (0x3096)
    if (code >= 0x30a1 && code <= 0x30f6) {
      out += String.fromCharCode(code - 0x60);
    } else {
      out += input[i];
    }
  }
  return out;
}

/**
 * Converts Japanese Hiragana/Katakana readings into Modified Hepburn Romaji.
 * Handles sokuon (っ/ッ), digraphs (きゃ/しゃ/じゃ...), syllabic ん before vowels/y, and choonpu (ー).
 */
export function kanaToRomaji(kana: string): string {
  if (!kana) return '';
  const hira = katakanaToHiragana(kana.trim());
  let result = '';
  let i = 0;

  while (i < hira.length) {
    const ch = hira[i];

    // Sokuon (geminate consonant): doubles the first consonant of the following syllable
    if (ch === 'っ') {
      const nextTwo = hira.slice(i + 1, i + 3);
      const nextOne = hira[i + 1] ?? '';
      const nextRomaji = DIGRAPHS[nextTwo] ?? MONOGRAPHS[nextOne] ?? '';
      if (nextRomaji) {
        const firstConsonant = nextRomaji[0];
        if (nextRomaji.startsWith('ch')) {
          result += 't';
        } else if (/[bcdfghjklmnpqrstvwxyz]/.test(firstConsonant)) {
          result += firstConsonant;
        }
      }
      i += 1;
      continue;
    }

    // Long vowel mark (choonpu ー)
    if (ch === 'ー') {
      const lastChar = result[result.length - 1];
      if (lastChar && /[aeiou]/.test(lastChar)) {
        result += lastChar;
      }
      i += 1;
      continue;
    }

    // Check 2-char digraphs first
    const pair = hira.slice(i, i + 2);
    if (DIGRAPHS[pair]) {
      result += DIGRAPHS[pair];
      i += 2;
      continue;
    }

    // Syllabic 'ん' before vowel or y-row gets an apostrophe for clarity (e.g. かんい -> kan'i)
    if (ch === 'ん') {
      const next = hira[i + 1] ?? '';
      const nextRomaji = MONOGRAPHS[next] ?? '';
      if (nextRomaji && /^[aiueoy]/.test(nextRomaji)) {
        result += "n'";
      } else {
        result += 'n';
      }
      i += 1;
      continue;
    }

    if (MONOGRAPHS[ch]) {
      result += MONOGRAPHS[ch];
    } else {
      result += ch;
    }
    i += 1;
  }

  return result;
}
