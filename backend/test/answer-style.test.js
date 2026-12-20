import test from 'node:test';
import assert from 'node:assert/strict';
import { detectAnswerKinds, buildAnswerStyleGuide } from '../answer-style.js';

const has = (q, k) => assert.ok(detectAnswerKinds(q).includes(k), q + ' -> ' + detectAnswerKinds(q).join(','));
const not = (q, k) => assert.ok(!detectAnswerKinds(q).includes(k), q + ' -> ' + detectAnswerKinds(q).join(','));

test('detects the kind of writing requested', () => {
  has('বাংলাদেশের নদী নিয়ে একটি রচনা লিখে দাও', 'essay');
  has('একটি ছোট গল্প লিখো যেখানে একটি কাক আছে', 'story');
  has('বর্ষা নিয়ে একটি কবিতা লিখে দাও', 'poem');
  has('এই কবিতার সারমর্ম ও মূলভাব ব্যাখ্যা করো', 'poem_analysis');
  has('অষ্টম শ্রেণির কর্মশিক্ষা থেকে ১০টি এমসিকিউ বানাও', 'mcq');
  has('কর্মশিক্ষা বইয়ের সবজি চাষের ধাপগুলো বলো', 'study');
  has('ছুটির জন্য প্রধান শিক্ষকের কাছে একটি আবেদন লিখো', 'letter');
  has('সন্ধি বিচ্ছেদ করো: বিদ্যালয়', 'grammar');
  has('নলেজ বেসে notes.pdf-এ কী লেখা আছে?', 'kb');
});

test('questions about a work are analysis, not creative writing', () => {
  not('পোস্টমাস্টার গল্পের মূল বিষয় ব্যাখ্যা করো', 'story');
  has('পোস্টমাস্টার গল্পের মূল বিষয় ব্যাখ্যা করো', 'lit_analysis');
  not('এই কবিতার ভাবার্থ ব্যাখ্যা করো', 'poem');
});

test('guide always forbids markdown symbols and adds the right technique', () => {
  const g = buildAnswerStyleGuide('একটি এমসিকিউ প্রশ্নপত্র বানাও কর্মশিক্ষা থেকে');
  assert.match(g, /Markdown চিহ্ন/);
  assert.match(g, /উত্তরমালা/);
  assert.match(g, /\(ক\) \(খ\) \(গ\) \(ঘ\)/);
  const essay = buildAnswerStyleGuide('পরিবেশ দূষণ রচনা লিখো');
  assert.match(essay, /ভূমিকা/);
  assert.match(essay, /উপসংহার/);
  assert.doesNotMatch(essay, /উত্তরমালা/);
  const long = buildAnswerStyleGuide('বিদ্যুৎ সাশ্রয়ের উপায়গুলো বিস্তারিত বর্ণনা করো');
  assert.match(long, /• /);
  const short = buildAnswerStyleGuide('আজ কত তারিখ?');
  assert.doesNotMatch(short, /উত্তরমালা|ভূমিকা/);
});
