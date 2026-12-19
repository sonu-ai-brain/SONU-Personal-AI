import test from 'node:test';
import assert from 'node:assert/strict';
import { chunkText, scoreChunks, extractText, stripHtml, decideKbRoute, wantsWebSearch, buildKbPrompt, isKbInventoryQuestion } from '../kb-routing.js';

const files = [{ id: 'f1', name: 'রান্নার-খাতা.txt' }, { id: 'f2', name: 'Policy.pdf' }];

test('chunking keeps all content and respects size', () => {
  const text = Array.from({ length: 400 }, (_, i) => 'বাক্য নম্বর ' + i + ' এখানে আছে।').join(' ');
  const chunks = chunkText(text, 500, 50);
  assert.ok(chunks.length > 5);
  assert.ok(chunks.every(c => c.length <= 520));
  for (const n of [0, 199, 399]) assert.ok(chunks.some(c => c.includes('নম্বর ' + n + ' ')));
});

test('retrieval finds Bengali and English passages across a large file', () => {
  const chunks = Array.from({ length: 300 }, (_, i) => ({ chunk_index: i, content: 'সাধারণ লেখা অংশ ' + i }));
  chunks[217].content = 'ছুটির নীতি অনুযায়ী বছরে ২০ দিন বেতনসহ ছুটি পাওয়া যায়।';
  chunks[42].content = 'The refund window is thirty days from purchase.';
  assert.equal(scoreChunks(chunks, 'ছুটির নীতি কী?')[0].chunk_index, 217);
  assert.equal(scoreChunks(chunks, 'what is the refund window')[0].chunk_index, 42);
  assert.deepEqual(scoreChunks(chunks, 'zzzxqv'), []);
});

test('html and text extraction', async () => {
  assert.equal(stripHtml('<p>হ্যালো <b>বিশ্ব</b></p><script>x()</script>'), 'হ্যালো বিশ্ব');
  assert.equal(await extractText('a.md', Buffer.from('# শিরোনাম\nলেখা')), '# শিরোনাম\nলেখা');
  assert.match(await extractText('a.html', Buffer.from('<h1>Hi</h1><p>there</p>')), /Hi/);
  await assert.rejects(() => extractText('a.exe', Buffer.from('x')), /সমর্থিত নয়/);
  await assert.rejects(() => extractText('a.txt', Buffer.from('   ')), /পাঠযোগ্য|খালি/);
});

test('KB questions never route to web search unless explicitly requested', () => {
  assert.equal(decideKbRoute('আমার নলেজ বেসে ছুটির নীতি কী?', files).useKb, true);
  assert.equal(decideKbRoute('Policy.pdf এ refund কত দিন?', files).useKb, true);
  assert.equal(decideKbRoute('রান্নার খাতা এ ভাত কত মিনিট?', files).useKb, false); // name has hyphen: no accidental match
  assert.equal(decideKbRoute('রান্নার-খাতা এ ভাত কত মিনিট?', files).useKb, true);
  assert.equal(decideKbRoute('আজকের আবহাওয়া কেমন?', files).useKb, false);
  const web = decideKbRoute('নলেজ বেসের তথ্যটা গুগলে যাচাই করো', files);
  assert.equal(web.useKb, false);
  assert.equal(web.web, true);
  assert.equal(wantsWebSearch('knowledge base refund policy'), false);
});

test('inventory question and strict prompt', () => {
  assert.equal(isKbInventoryQuestion('নলেজ বেসে কী কী ফাইল আছে?'), true);
  const p = buildKbPrompt('প্রশ্ন', [{ file_name: 'a.txt', chunk_index: 0, content: 'তথ্য' }]);
  assert.match(p, /পাওয়া যায়নি/);
  assert.match(p, /ওয়েব থেকে কিছু যোগ করবে না/);
});
