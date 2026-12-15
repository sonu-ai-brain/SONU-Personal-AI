import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizeKnowledgeSyncPage } from '../knowledge.js';

test('Local Knowledge sync page returns knowledge only, not original file bytes', () => {
  const result = normalizeKnowledgeSyncPage([{
    id: 'chunk-1',
    source_id: 'source-1',
    chunk_index: 0,
    content: 'বাংলা জ্ঞানের অংশ',
    page_number: 3,
    section_title: 'প্রথম অধ্যায়',
    sonu_knowledge_sources: { title: 'বাংলা বই', file_name: 'book.pdf', status: 'completed', storage_path: 'private/book.pdf' }
  }], 0, 200);
  assert.equal(result.chunks.length, 1);
  assert.equal(result.chunks[0].source_title, 'বাংলা বই');
  assert.equal(result.chunks[0].content, 'বাংলা জ্ঞানের অংশ');
  assert.equal(Object.hasOwn(result.chunks[0], 'storage_path'), false);
  assert.equal(result.nextOffset, 1);
  assert.equal(result.hasMore, false);
});

test('Local Knowledge sync page advances offset and detects another page', () => {
  const rows = Array.from({ length: 2 }, (_, i) => ({
    id: 'chunk-' + i, source_id: 'source-1', chunk_index: i, content: 'তথ্য ' + i,
    sonu_knowledge_sources: { title: 'বই', status: 'completed' }
  }));
  const result = normalizeKnowledgeSyncPage(rows, 20, 2);
  assert.equal(result.nextOffset, 22);
  assert.equal(result.hasMore, true);
  assert.equal(result.chunks.length, 2);
});

test('Local Knowledge sync excludes incomplete or orphaned source rows', () => {
  const result = normalizeKnowledgeSyncPage([
    { id: 'bad-1', content: 'অপূর্ণ', sonu_knowledge_sources: { title: 'বই', status: 'processing' } },
    { id: 'bad-2', content: 'অনাথ' }
  ], 0, 200);
  assert.deepEqual(result.chunks, []);
});
