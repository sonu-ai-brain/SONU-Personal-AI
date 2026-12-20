// Bengali (and general) text cleaning for Knowledge Base ingestion. Pure functions, unit-tested.

const C = '[\\u0995-\\u09B9\\u09DC-\\u09DF\\u09F0\\u09F1]';
const CLUSTER = C + '\\u09BC?(?:\\u09CD' + C + '\\u09BC?)*';
const SEP = '(^|[\\s\\u2000-\\u200A.,;:!?\\u0964()\\[\\]"\'\\u201C\\u201D\\u2018\\u2019\\u2013\\u2014-])';
const AFTER_NON_BASE = '([\\u0981-\\u0983\\u0985-\\u0994\\u09BE-\\u09CC\\u09D7])';

// Remove invisible noise but keep ZWJ/ZWNJ (U+200D/U+200C) which are meaningful in Bengali conjuncts.
export function normalizeKnowledgeText(text) {
  return String(text || '')
    .replace(/\u0000/g, '')
    .replace(/[\u200B\uFEFF\u00AD\u2060]/g, '')
    .replace(/\r\n?/g, '\n')
    .normalize('NFC')
    .replace(/[ \t]{2,}/g, ' ')
    .replace(/[ \t]+\n/g, '\n');
}

// Some PDFs expose Bengali pre-base vowel signs (ি ে ৈ) in visual order, i.e. BEFORE the consonant
// they belong to. A dependent vowel sign can never start a word in valid Unicode, so that pattern is
// unambiguous evidence and is safe to repair. Also rebuilds ো/ৌ from ে + ... + া/ৗ.
export function repairBengaliVisualOrder(text) {
  let t = String(text || '');
  if (!/[\u09BF\u09C7\u09C8]/.test(t)) return t;
  const re = (src, flags) => new RegExp(src, flags);
  // ে + consonant cluster + া / ৗ  ->  cluster + ো / ৌ
  t = t.replace(re(SEP + '\\u09C7(' + CLUSTER + ')\\u09BE', 'gu'), '$1$2\u09CB');
  t = t.replace(re(SEP + '\\u09C7(' + CLUSTER + ')\\u09D7', 'gu'), '$1$2\u09CC');
  // word-initial pre-base vowel sign  ->  move after the cluster
  t = t.replace(re(SEP + '([\\u09BF\\u09C7\\u09C8])(' + CLUSTER + ')', 'gu'), '$1$3$2');
  // pre-base vowel sign right after a non-base character (anusvara, vowel sign, independent vowel)
  t = t.replace(re(AFTER_NON_BASE + '([\\u09BF\\u09C7\\u09C8])(' + CLUSTER + ')', 'gu'), '$1$3$2');
  return t;
}

const EN_STOP = new Set(['the', 'and', 'of', 'to', 'in', 'is', 'for', 'that', 'with', 'as', 'on', 'by', 'are', 'was', 'this', 'it']);

export function assessTextQuality(text) {
  const t = String(text || '');
  const letters = (t.match(/\p{L}/gu) || []).length;
  const bengali = (t.match(/[\u0980-\u09FF]/g) || []).length;
  const privateUse = (t.match(/\p{Co}/gu) || []).length;
  const replacement = (t.match(/\uFFFD/g) || []).length;
  const orphanVowelSigns = (t.match(/(^|[\s.,;:!?\u0964])[\u09BE-\u09CC]/gu) || []).length;
  const tokens = (t.toLowerCase().match(/[a-z]+/g) || []);
  const stopRate = tokens.length ? tokens.filter(w => EN_STOP.has(w)).length / tokens.length : 0;
  const bengaliRatio = letters ? bengali / letters : 0;
  // Old Bijoy/SutonnyMJ-style PDFs are stored as ASCII junk (e.g. "Avwg evsjvq Mvb MvB"): lots of Latin
  // letters, almost no Bengali, and almost none of the common English words.
  const legacyEncodingSuspect = letters >= 300 && bengaliRatio < 0.02 && tokens.length >= 100 && stopRate < 0.015;
  const brokenRatio = t.length ? (privateUse + replacement) / t.length : 0;
  return {
    letters, bengaliRatio: Number(bengaliRatio.toFixed(3)), privateUse, replacement, orphanVowelSigns,
    legacyEncodingSuspect, bad: brokenRatio > 0.02 || legacyEncodingSuspect || orphanVowelSigns > 40
  };
}

// TXT/MD files: honour UTF-16 byte-order marks, otherwise UTF-8 (BOM stripped).
export function decodeTextBuffer(buffer) {
  if (buffer.length >= 2 && buffer[0] === 0xFF && buffer[1] === 0xFE) return buffer.subarray(2).toString('utf16le');
  if (buffer.length >= 2 && buffer[0] === 0xFE && buffer[1] === 0xFF) {
    const swapped = Buffer.from(buffer.subarray(2));
    swapped.swap16();
    return swapped.toString('utf16le');
  }
  return buffer.toString('utf8').replace(/^\uFEFF/, '');
}
