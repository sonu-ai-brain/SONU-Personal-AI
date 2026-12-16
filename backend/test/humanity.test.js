import test from 'node:test';
import assert from 'node:assert/strict';
import { buildHumanityPolicy, detectConversationRole, detectEmotionCue } from '../humanity.js';

test('role selection follows explicit user preference', () => {
  assert.equal(detectConversationRole('এখন শুধু শুনুন, উপদেশ দেবেন না'), 'companion');
  assert.equal(detectConversationRole('শিক্ষকের মতো বুঝিয়ে বলুন'), 'teacher');
  assert.equal(detectConversationRole('আমার জন্য বাস্তবসম্মত লক্ষ্য ও পরিকল্পনা তৈরি করুন'), 'execution_coach');
  assert.equal(detectConversationRole('এই সিদ্ধান্তে কী করা উচিত, পরামর্শ দিন'), 'adviser');
  assert.equal(detectConversationRole('আমাকে একটি রিমাইন্ডার যোগ করে দিন'), 'operator');
});

test('emotion cues are tentative and cover common Bengali signals', () => {
  assert.equal(detectEmotionCue('আজ আমার খুব মন খারাপ'), 'sadness');
  assert.equal(detectEmotionCue('আগামীকাল নিয়ে খুব দুশ্চিন্তা হচ্ছে'), 'anxiety');
  assert.equal(detectEmotionCue('এই সমস্যায় আমি খুব বিরক্ত'), 'frustration');
  assert.equal(detectEmotionCue('আমি পরীক্ষায় সফল হয়েছি, খুব খুশি'), 'excitement');
  assert.equal(detectEmotionCue('এই বিষয়টি বুঝতে পারছি না'), 'confusion');
  assert.equal(detectEmotionCue('আজ আবহাওয়া ভালো'), 'uncertain');
});

test('policy avoids claiming human feelings and follows user language', () => {
  const policy = buildHumanityPolicy('I feel lonely and need someone to listen');
  assert.match(policy, /মানুষের মতো অনুভূতি আছে বলে দাবি করবে না/);
  assert.match(policy, /স্বাভাবিক ইংরেজি/);
  assert.match(policy, /সম্ভাব্য আবেগ-সংকেত: sadness/);
});
