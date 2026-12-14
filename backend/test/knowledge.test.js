import test from 'node:test';
import assert from 'node:assert/strict';
import { cleanKnowledgeHtml, splitKnowledgeText, safeKnowledgeFileName } from '../knowledge.js';

test('HTML cleaner removes scripts and markup while retaining Bengali text', () => {
  const result = cleanKnowledgeHtml('<h1>বাংলা বই</h1><script>alert(1)</script><p>প্রথম অধ্যায়</p>');
  assert.match(result, /বাংলা বই/);
  assert.match(result, /প্রথম অধ্যায়/);
  assert.doesNotMatch(result, /alert|script|<h1>/);
});

test('chunk splitter retains content, overlap and page metadata', () => {
  const input = ('বাংলা শিক্ষার গুরুত্বপূর্ণ বাক্য। ').repeat(180);
  const chunks = splitKnowledgeText(input, 7);
  assert.ok(chunks.length > 1);
  assert.equal(chunks[0].page_number, 7);
  assert.ok(chunks.every(chunk => chunk.content.length > 0));
  assert.ok(chunks.every(chunk => Number.isInteger(chunk.token_estimate)));
  assert.ok(chunks.map(chunk => chunk.content).join('').length >= input.length * 0.8);
});

test('empty text creates no chunks', () => {
  assert.deepEqual(splitKnowledgeText('   '), []);
});

test('filename is reduced to a safe basename', () => {
  assert.equal(safeKnowledgeFileName('../../lesson 1.pdf'), 'lesson 1.pdf');
  assert.throws(() => safeKnowledgeFileName('..'));
});


test('knowledge evidence filter rejects generic false positives and keeps topic matches', async () => {
  const { filterRelevantKnowledgeEvidence } = await import('../knowledge.js');
  const rows = [
    { source_title: 'General Study Notes', content: 'বই পড়া ভালো এবং সম্পর্কিত তথ্য সংরক্ষণ করা হয়েছে।' },
    { source_title: 'Python Basics', content: 'Python string methods include rfind() and find().' }
  ];
  assert.equal(filterRelevantKnowledgeEvidence('পাইথন সম্পর্কিত বই', rows).length, 0);
  assert.equal(filterRelevantKnowledgeEvidence('Python rfind method', rows).length, 1);
});
