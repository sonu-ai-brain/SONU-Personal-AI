import test from 'node:test';
import assert from 'node:assert/strict';
import { isCurrentDateTimeQuestion, isRelevantToUserTopic } from '../request-intent.js';

test('recognizes Bengali current date and time questions', () => {
  assert.equal(isCurrentDateTimeQuestion('আজকে কত তারিখ?'), true);
  assert.equal(isCurrentDateTimeQuestion('আজকের ডেট কী?'), true);
  assert.equal(isCurrentDateTimeQuestion('এখন কয়টা বাজে?'), true);
});

test('recognizes English current date and time questions', () => {
  assert.equal(isCurrentDateTimeQuestion("What's the current date?"), true);
  assert.equal(isCurrentDateTimeQuestion('What time is it?'), true);
});

test('does not mistake general current-news requests for date questions', () => {
  assert.equal(isCurrentDateTimeQuestion('আজকের সেরা খবর কী?'), false);
  assert.equal(isCurrentDateTimeQuestion('আজকের আবহাওয়া কেমন?'), false);
});

test('does not discard broad Bengali headline searches at lexical prefilter', () => {
  assert.equal(isRelevantToUserTopic({ title: 'আজকের প্রধান সংবাদ ও গুরুত্বপূর্ণ খবর', snippet: 'সর্বশেষ খবর' }, 'আজকে সব থেকে সেরা খবর কি আছে'), true);
});

test('recognizes Bengali phonetic AI and retains relevant technology results', () => {
  assert.equal(isRelevantToUserTopic({ title: 'Latest AI technology updates', snippet: 'Artificial intelligence and machine learning news' }, 'এ আই নিয়ে এখন কি আপডেট আছে'), true);
});

test('still rejects clearly unrelated results for a specific technology request', () => {
  assert.equal(isRelevantToUserTopic({ title: 'Weather forecast for Kolkata', snippet: 'Rain and temperature today' }, 'এ আই প্রযুক্তির খবর'), false);
});

test('preserves India-specific topic constraint', () => {
  assert.equal(isRelevantToUserTopic({ title: 'AI research developments', snippet: 'Global technology update' }, 'ভারতের AI খবর'), false);
  assert.equal(isRelevantToUserTopic({ title: 'India AI Mission update', snippet: 'Artificial intelligence in India' }, 'ভারতের AI খবর'), true);
});
