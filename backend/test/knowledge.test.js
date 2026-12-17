import test from 'node:test';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import assert from 'node:assert/strict';
import { cleanKnowledgeHtml, splitKnowledgeText, safeKnowledgeFileName, isKnowledgeInventoryIntent, isKnowledgeFileReadIntent, getKnowledgeFileNameFromPrompt, getKnowledgeRequestMode, isExternalSearchIntent, isKnowledgeContextIntent, isExplicitKnowledgeOnlyIntent, normalizeKnowledgeSyncPage, shouldBlockExternalSearchForKnowledge } from '../knowledge.js';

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


test('English and Bengali Knowledge Base prompts stay on the Knowledge Base route', () => {
  assert.equal(isKnowledgeContextIntent('Read my Knowledge Base and answer from it.'), true);
  assert.equal(isKnowledgeContextIntent('আমার সংরক্ষিত ফাইল থেকে উত্তর দাও'), true);
  assert.equal(isKnowledgeContextIntent('What is a knowledge graph?'), false);
  assert.equal(isExplicitKnowledgeOnlyIntent('শুধু Knowledge Base থেকে উত্তর দাও'), true);
  assert.equal(isExplicitKnowledgeOnlyIntent('Only use my Knowledge Base; do not search online.'), true);
});

test('production chat uses centralized Knowledge Base-only routing', () => {
  const server = readFileSync(new URL('../server.js', import.meta.url), 'utf8');
  assert.match(server, /isKnowledgeContextIntent\(lastUserPrompt\)/);
  assert.match(server, /isExplicitKnowledgeOnlyIntent\(lastUserPrompt\)/);
  assert.match(server, /const shouldRunWebSearch = shouldSearchExternal;/);
  assert.match(server, /const knowledgeOnly = explicitKnowledgeOnly \|\| \(asksKnowledge && !mixedResearch && !shouldSearchExternal\)/);
  assert.match(server, /shouldBlockExternalSearchForKnowledge\(userPrompt\)/);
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
  assert.equal(isKnowledgeFileReadIntent('notes.pdf-এ কী কী আছে?'), true);
  assert.equal(isKnowledgeFileReadIntent('00-READ-ME-FIRST.txt ফাইলে কী আছে?'), true);
  assert.equal(isKnowledgeFileReadIntent('00-READ-ME-FIRST.txt সম্পর্কে বলো'), true);
  assert.equal(isKnowledgeFileReadIntent('What is in 00-READ-ME-FIRST.txt?'), true);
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


test('KB-only requests block model-requested external search but explicit web requests remain allowed', () => {
  assert.equal(shouldBlockExternalSearchForKnowledge('Knowledge Base-এ কী কী ফাইল আছে?'), true);
  assert.equal(shouldBlockExternalSearchForKnowledge('00-READ-ME-FIRST.txt ফাইলের সর্বশেষ অংশ কী?'), true);
  assert.equal(shouldBlockExternalSearchForKnowledge('আমার Knowledge Base থেকে উত্তর দাও'), true);
  assert.equal(shouldBlockExternalSearchForKnowledge('আমার Knowledge Base-এর তথ্য ওয়েবে সার্চ করে যাচাই করো'), false);
  assert.equal(shouldBlockExternalSearchForKnowledge('আজকের আবহাওয়া কেমন?'), false);
});

test('named Knowledge Base file reads do not trigger implicit freshness search', () => {
  assert.equal(isKnowledgeFileReadIntent('00-READ-ME-FIRST.txt ফাইলের সর্বশেষ অংশ কী?'), true);
  assert.equal(isExternalSearchIntent('00-READ-ME-FIRST.txt ফাইলের সর্বশেষ অংশ কী?'), false);
  assert.equal(isExternalSearchIntent('notes.pdf-এর বর্তমান তথ্যগুলো বুঝিয়ে বলো'), false);
  assert.equal(isExternalSearchIntent('00-READ-ME-FIRST.txt ফাইলের তথ্য ওয়েবে সার্চ করে যাচাই করো'), true);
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


test('Cloud sync page rejects incomplete knowledge chunks instead of silently dropping them', () => {
  const valid = { id: 'chunk-1', source_id: 'source-1', chunk_index: 0, content: 'বাংলা জ্ঞান', page_number: 2, section_title: 'অধ্যায় ১',
    sonu_knowledge_sources: { title: 'বাংলা বই', file_name: 'book.pdf', status: 'completed' } };
  const page = normalizeKnowledgeSyncPage([valid], 200, 250);
  assert.equal(page.chunks.length, 1);
  assert.equal(page.chunks[0].id, 'chunk-1');
  assert.equal(page.chunks[0].source_title, 'বাংলা বই');
  assert.equal(page.chunks[0].file_name, 'book.pdf');
  assert.equal(page.chunks[0].page_number, 2);
  assert.equal(page.nextOffset, 201);
  assert.equal(page.hasMore, false);
  const processing = { id: 'chunk-2', source_id: 'source-2', chunk_index: 1, content: 'processing content',
    sonu_knowledge_sources: { title: 'অসম্পূর্ণ বই', file_name: 'draft.pdf', status: 'processing' } };
  const missingSource = { id: 'chunk-3', source_id: 'source-3', chunk_index: 2, content: 'missing relation' };
  assert.throws(() => normalizeKnowledgeSyncPage([valid, processing], 0, 250), /incomplete chunk/);
  assert.throws(() => normalizeKnowledgeSyncPage([valid, missingSource], 0, 250), /incomplete chunk/);
  assert.throws(() => normalizeKnowledgeSyncPage([{ ...valid, content: '   ' }], 0, 250), /incomplete chunk/);
});

test('Cloud sync page reports pagination only when page is full', () => {
  const rows = Array.from({ length: 250 }, (_, i) => ({
    id: 'id-' + i, source_id: 'source-1', chunk_index: i, content: 'content ' + i,
    sonu_knowledge_sources: { title: 'Book', file_name: 'book.txt', status: 'completed' }
  }));
  const page = normalizeKnowledgeSyncPage(rows, 0, 250);
  assert.equal(page.chunks.length, 250);
  assert.equal(page.nextOffset, 250);
  assert.equal(page.hasMore, true);
});


test('SQL whitespace tokenization migration uses a single regex escape', () => {
  const migrationPath = new URL('../migrations/20261216_fix_knowledge_search_whitespace_tokenization.sql', import.meta.url);
  const migration = readFileSync(fileURLToPath(migrationPath), 'utf8');
  assert.ok(migration.includes(String.raw`regexp_split_to_table(coalesce(query_text, ''), '\s+') as token`));
  assert.ok(!migration.includes(String.raw`regexp_split_to_table(coalesce(query_text, ''), '\\\\s+') as token`));
});


test('named-file chunk selection reports when only a partial file was supplied', async () => {
  const { selectKnowledgeFileChunks } = await import('../knowledge.js');
  const all = Array.from({ length: 95 }, (_, i) => ({ chunk_index: i, content: 'chunk ' + i }));
  const partial = selectKnowledgeFileChunks(all, [], true, 80);
  assert.equal(partial.totalChunks, 95);
  assert.equal(partial.candidateChunks, 95);
  assert.equal(partial.selectedChunks, 80);
  assert.equal(partial.truncated, true);
  assert.equal(partial.selectionMode, 'whole_file');
  const complete = selectKnowledgeFileChunks(all.slice(0, 12), [], true, 80);
  assert.equal(complete.truncated, false);
  assert.equal(complete.selectedChunks, 12);
});

test('named-file relevant chunk selection reports truncation after ranking', async () => {
  const { selectKnowledgeFileChunks } = await import('../knowledge.js');
  const all = Array.from({ length: 120 }, (_, i) => ({ chunk_index: i }));
  const matches = all.slice(20, 110);
  const selection = selectKnowledgeFileChunks(all, matches, false, 80);
  assert.equal(selection.selectionMode, 'relevant_matches');
  assert.equal(selection.candidateChunks, 90);
  assert.equal(selection.selectedChunks, 80);
  assert.equal(selection.chunks[0].chunk_index, 20);
  assert.equal(selection.truncated, true);
});
