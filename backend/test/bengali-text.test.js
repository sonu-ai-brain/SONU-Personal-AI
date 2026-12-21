import test from 'node:test';
import assert from 'node:assert/strict';
import { storageObjectName, normalizeChecksumList } from '../knowledge.js';
import { normalizeKnowledgeText, repairBengaliVisualOrder, assessTextQuality, decodeTextBuffer } from '../bengali-text.js';

test('invisible noise removed, ZWJ kept, decomposed forms composed', () => {
  assert.equal(normalizeKnowledgeText('আ\u200Bমি\uFEFF'), 'আমি');
  assert.ok(normalizeKnowledgeText('র\u200D্য').includes('\u200D'));
  // ড় is a Unicode composition exclusion: NFC keeps it decomposed (ড + ়), so documents and queries share one form.
  assert.equal(normalizeKnowledgeText('\u09DC'), '\u09A1\u09BC');
  assert.equal(normalizeKnowledgeText('\u09A1\u09BC'), '\u09A1\u09BC');
});

test('visual-order vowel signs are repaired, correct text is untouched', () => {
  assert.equal(repairBengaliVisualOrder('ি\u0995ছু'), 'কিছু');                // ি before ক
  assert.equal(repairBengaliVisualOrder('ে\u09AC\u09B2া'), 'বেলা');            // ে moved after ব
  assert.equal(repairBengaliVisualOrder('ে\u0995া'), 'কো');                      // ে + ক + া -> কো
  assert.equal(repairBengaliVisualOrder('ে\u0995\u09D7'), 'কৌ');                 // ে + ক + ৗ -> কৌ
  assert.equal(repairBengaliVisualOrder('সং\u09BFবধান'.replace('\u09BF', 'ি')), 'সংবিধান'); // after anusvara
  const good = 'আমি বাংলায় গান গাই। কিছু কথা, বিদ্যালয়ে যাই।';
  assert.equal(repairBengaliVisualOrder(good), good);
});

test('quality assessment flags legacy Bijoy-style junk and healthy Bengali/English pass', () => {
  const bijoy = 'Avwg evsjvq Mvb MvB, Avgvi evsjv fvlv gvwUi gZ gvqvi gZ Avgvi cÖvY| '.repeat(8);
  assert.equal(assessTextQuality(bijoy).legacyEncodingSuspect, true);
  assert.equal(assessTextQuality(bijoy).bad, true);
  const bn = 'আমি বাংলায় গান গাই। আমার ভাষা বাংলা। '.repeat(30);
  assert.equal(assessTextQuality(bn).bad, false);
  const en = 'The quick brown fox jumps over the lazy dog and the cat is in the house for the day. '.repeat(10);
  assert.equal(assessTextQuality(en).bad, false);
  assert.equal(assessTextQuality('\uE000\uE001\uE002 abc ' .repeat(30)).bad, true);
});

test('UTF-16 and BOM text files decode correctly', () => {
  const s = 'বাংলা লেখা';
  assert.equal(decodeTextBuffer(Buffer.concat([Buffer.from([0xFF, 0xFE]), Buffer.from(s, 'utf16le')])), s);
  assert.equal(decodeTextBuffer(Buffer.concat([Buffer.from([0xEF, 0xBB, 0xBF]), Buffer.from(s, 'utf8')])), s);
  const be = Buffer.from(s, 'utf16le'); be.swap16();
  assert.equal(decodeTextBuffer(Buffer.concat([Buffer.from([0xFE, 0xFF]), be])), s);
});

test('storage object names are ASCII-safe even for Bengali file names', () => {
  const sum = 'a'.repeat(64);
  for (const name of ['লোকরহস্য_261221100941.pdf', 'বই (২).PDF', 'my book.docx', '.hidden', 'a/b/c.txt']) {
    const key = storageObjectName(name, sum);
    assert.match(key, /^[A-Za-z0-9._-]+$/, name + ' -> ' + key);
  }
  assert.equal(storageObjectName('লোকরহস্য.pdf', sum), 'document-aaaaaaaa.pdf');
  assert.equal(storageObjectName('my book.docx', sum), 'my-book-aaaaaaaa.docx');
});

test('checksum list is validated and de-duplicated', () => {
  const ok = 'b'.repeat(64);
  assert.deepEqual(normalizeChecksumList([ok, ok.toUpperCase(), 'zzz', '', null, 'a'.repeat(63)]), [ok]);
  assert.deepEqual(normalizeChecksumList('nope'), []);
});
