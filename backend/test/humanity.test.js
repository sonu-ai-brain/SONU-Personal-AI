import test from 'node:test';
import assert from 'node:assert/strict';
import { buildHumanityPolicy, detectConversationRole, detectEmotionCue } from '../humanity.js';

test('explicit role requests are routed correctly', () => {
  assert.equal(detectConversationRole('এখন শুধু শুনুন, উপদেশ দেবেন না'), 'companion');
  assert.equal(detectConversationRole('শিক্ষকের মতো বুঝিয়ে বলুন'), 'teacher');
  assert.equal(detectConversationRole('আমার জন্য বাস্তবসম্মত লক্ষ্য ও পরিকল্পনা তৈরি করুন'), 'execution_coach');
  assert.equal(detectConversationRole('এই সিদ্ধান্তে কী করা উচিত, পরামর্শ দিন'), 'adviser');
  assert.equal(detectConversationRole('আমাকে একটি রিমাইন্ডার যোগ করে দিন'), 'operator');
});

test('explicit listening request overrides advice keywords', () => {
  assert.equal(detectConversationRole('পরামর্শ চাই না, শুধু আমার কথা শুনুন'), 'companion');
});

test('emotion cues cover common Bengali signals without treating neutral language as distress', () => {
  assert.equal(detectEmotionCue('আজ আমার খুব মন খারাপ'), 'sadness');
  assert.equal(detectEmotionCue('আগামীকাল নিয়ে খুব দুশ্চিন্তা হচ্ছে'), 'anxiety');
  assert.equal(detectEmotionCue('এই সমস্যায় আমি খুব বিরক্ত'), 'frustration');
  assert.equal(detectEmotionCue('আমি পরীক্ষায় সফল হয়েছি, খুব খুশি'), 'excitement');
  assert.equal(detectEmotionCue('এই বিষয়টি বুঝতে পারছি না'), 'confusion');
  assert.equal(detectEmotionCue('আজ আবহাওয়া ভালো'), 'uncertain');
  assert.equal(detectEmotionCue('আমি আর sad নই'), 'uncertain');
  assert.equal(detectEmotionCue('I am not anxious anymore'), 'uncertain');
  assert.equal(detectEmotionCue('আজ মন খারাপ, but I am feeling better now'), 'uncertain');
  assert.equal(detectEmotionCue('আজ মন খারাপ'), 'sadness');
  assert.equal(detectEmotionCue('I feel খুব lonely today'), 'sadness');
});

test('role and emotion signals are contextual and non-diagnostic', () => {
  const policy = buildHumanityPolicy('I feel lonely and need someone to listen');
  assert.match(policy, /মানুষের মতো অনুভূতি আছে বলে দাবি করবে না/);
  assert.match(policy, /বাংলা-প্রথম/);
  assert.match(policy, /সম্ভাব্য আবেগ-সংকেত: sadness/);
  assert.match(policy, /নিশ্চিত মনস্তাত্ত্বিক সত্য নয়/);
});

test('neutral prompts do not falsely assign an emotion', () => {
  const policy = buildHumanityPolicy('Tell me the weather forecast');
  assert.match(policy, /সম্ভাব্য আবেগ-সংকেত: uncertain/);
});
