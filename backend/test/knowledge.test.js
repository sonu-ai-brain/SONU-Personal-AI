import test from 'node:test';
import assert from 'node:assert/strict';
import { cleanKnowledgeHtml, splitKnowledgeText, safeKnowledgeFileName, isKnowledgeInventoryIntent, isKnowledgeFileReadIntent, getKnowledgeFileNameFromPrompt, getKnowledgeRequestMode, isExternalSearchIntent } from '../knowledge.js';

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
  assert.equal(filterRelevantKnowledgeEvidence('পাইথন সম্পর্কিত বই', rows).length, 1);
  assert.equal(filterRelevantKnowledgeEvidence('Python rfind method', rows).length, 1);
});


test('Knowledge Base inventory intent is independent of study intent', () => {
  assert.equal(isKnowledgeInventoryIntent('Knowledge Base-এ কী কী ফাইল আছে?'), true);
  assert.equal(isKnowledgeInventoryIntent('আমার Knowledge Base-এর ফাইলগুলো দেখাও'), true);
  assert.equal(isKnowledgeInventoryIntent('How many files are in my Knowledge Base?'), true);
  assert.equal(isKnowledgeInventoryIntent('Knowledge Base-এর তালিকা দেখাও'), true);
  assert.equal(isKnowledgeInventoryIntent('আজকের আবহাওয়া কেমন?'), false);
  assert.equal(isKnowledgeInventoryIntent('পাইথন কীভাবে শিখব?'), false);
  assert.equal(isKnowledgeInventoryIntent('ফাইলের তালিকা দেখাও'), false);
});

test('named Knowledge Base file read intent works without saying Knowledge Base', () => {
  const prompt = '00-READ-ME-FIRST.txt ফাইলের প্রথম ১০টি লাইন হুবহু দেখাও';
  assert.equal(getKnowledgeFileNameFromPrompt(prompt), '00-READ-ME-FIRST.txt');
  assert.equal(isKnowledgeFileReadIntent(prompt), true);
  assert.equal(isKnowledgeFileReadIntent('00-READ-ME-FIRST.txt ফাইলের পরীক্ষার প্রশ্নগুলো কী কী? প্রতিটি প্রশ্নের সঠিক উত্তরসহ বলো।'), true);
  assert.equal(isKnowledgeFileReadIntent('notes.pdf ফাইল থেকে প্রশ্নগুলোর উত্তর দাও'), true);
  assert.equal(isKnowledgeFileReadIntent('00-READ-ME-FIRST.txt ফাইলটি তালিকায় আছে কি?'), false);
  assert.equal(isKnowledgeFileReadIntent('Knowledge Base-এ কী কী ফাইল আছে?'), false);
  assert.equal(getKnowledgeFileNameFromPrompt('Show contents of notes.docx'), 'notes.docx');
  assert.equal(getKnowledgeFileNameFromPrompt('এই ফাইলটি পড়ো'), '');
});


test('named file content request takes precedence over Knowledge Base inventory wording', async () => {
  const { getKnowledgeRequestMode } = await import('../knowledge.js');
  const prompt = 'আমার নথিপত্র বা Knowledge Base-এ "00-READ-ME-FIRST.txt" নামের ফাইলের অস্তিত্বের তালিকা দেওয়া থাকলেও, এই ফাইলের ভেতরের নির্দিষ্ট প্রশ্নগুলোর উত্তর দাও। শুধু ওই ফাইলের সংরক্ষিত তথ্য ব্যবহার করবে; Google বা Bing-এ লাইভ সার্চ করবে না।';
  assert.equal(isKnowledgeInventoryIntent(prompt), true);
  assert.equal(isKnowledgeFileReadIntent(prompt), true);
  assert.equal(getKnowledgeRequestMode(prompt), 'named_file_read');
  assert.equal(getKnowledgeRequestMode('Knowledge Base-এ কী কী ফাইল আছে?'), 'inventory');
});


test('external search intent distinguishes current information from explicit no-search instructions', () => {
  assert.equal(isExternalSearchIntent('আজকের সর্বশেষ প্রযুক্তি খবর কী?'), true);
  assert.equal(isExternalSearchIntent('What are the latest AI updates this week?'), true);
  assert.equal(isExternalSearchIntent('ইন্টারনেটে সার্চ করে বর্তমান তথ্য জানাও'), true);
  assert.equal(isExternalSearchIntent('Google বা Bing-এ কোনো লাইভ সার্চ করবে না; শুধু ফাইল থেকে উত্তর দাও'), false);
  assert.equal(isExternalSearchIntent('Explain what a database is'), false);
});

test('Knowledge Base is consulted before current web research', () => {
  assert.equal(getKnowledgeRequestMode('আমার Knowledge Base-এ থাকা notes.pdf ফাইলের তথ্যের সঙ্গে আজকের খবর তুলনা করো'), 'named_file_read');
  assert.equal(isExternalSearchIntent('আমার Knowledge Base-এর তথ্যের সঙ্গে আজকের খবর তুলনা করো'), true);
});
