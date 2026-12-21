import test from 'node:test';
import assert from 'node:assert/strict';
import { isCurrentDateTimeQuestion, isRelevantToUserTopic } from '../request-intent.js';

test('Bengali current date/time detection', () => {
  assert.equal(isCurrentDateTimeQuestion('আজকে কত তারিখ?'), true);
  assert.equal(isCurrentDateTimeQuestion('আজকের ডেট কী?'), true);
  assert.equal(isCurrentDateTimeQuestion('এখন কয়টা বাজে?'), true);
});
test('English current date/time detection', () => {
  assert.equal(isCurrentDateTimeQuestion("What's the current date?"), true);
  assert.equal(isCurrentDateTimeQuestion('What time is it?'), true);
  assert.equal(isCurrentDateTimeQuestion("What is today's date?"), true);
  assert.equal(isCurrentDateTimeQuestion('What is the date of the next eclipse?'), false);
});
test('current news and weather are not mistaken for date/time', () => {
  assert.equal(isCurrentDateTimeQuestion('আজকের সেরা খবর কী?'), false);
  assert.equal(isCurrentDateTimeQuestion('আজকের আবহাওয়া কেমন?'), false);
});
test('broad Bengali headline request retains news candidates', () => {
  assert.equal(isRelevantToUserTopic({title:'আজকের প্রধান সংবাদ ও গুরুত্বপূর্ণ খবর',snippet:'সর্বশেষ খবর'},'আজকে সব থেকে সেরা খবর কি আছে'),true);
});
test('Bengali phonetic AI matches English-language technology evidence', () => {
  assert.equal(isRelevantToUserTopic({title:'Latest AI technology updates',snippet:'Artificial intelligence and machine learning news'},'এ আই নিয়ে এখন কি আপডেট আছে'),true);
});
test('specific AI query still rejects unrelated weather result', () => {
  assert.equal(isRelevantToUserTopic({title:'Weather forecast for Kolkata',snippet:'Rain and temperature today'},'এ আই প্রযুক্তির খবর'),false);
});
test('India-focused AI query requires India-related evidence', () => {
  assert.equal(isRelevantToUserTopic({title:'AI research developments'},'ভারতের AI খবর'),false);
  assert.equal(isRelevantToUserTopic({title:'India AI Mission update',snippet:'Artificial intelligence in India'},'ভারতের AI খবর'),true);
});
