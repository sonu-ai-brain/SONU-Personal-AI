import test from 'node:test';
import assert from 'node:assert/strict';
import { hasTaskCreationConsent } from '../goal-planning.js';

test('goal planning alone does not authorize persistent tasks', () => {
  assert.equal(hasTaskCreationConsent('আমার আগামী মাসের লক্ষ্য ও পরিকল্পনা তৈরি করুন'), false);
  assert.equal(hasTaskCreationConsent('প্রতিদিন পড়ার জন্য একটি বাস্তবসম্মত রুটিন বানান'), false);
  assert.equal(hasTaskCreationConsent('এই লক্ষ্যকে ছোট ছোট ধাপে ভাগ করুন'), false);
});

test('explicit Bengali task and reminder requests authorize creation', () => {
  assert.equal(hasTaskCreationConsent('এই কাজটি আমার কাজের তালিকায় যোগ করুন'), true);
  assert.equal(hasTaskCreationConsent('আগামীকাল সকাল ৮টায় একটি রিমাইন্ডার সেট করুন'), true);
  assert.equal(hasTaskCreationConsent('এটা টাস্ক লিস্টে রাখুন'), true);
  assert.equal(hasTaskCreationConsent('আমাকে মনে করিয়ে দাও'), true);
});

test('explicit English task and reminder requests authorize creation', () => {
  assert.equal(hasTaskCreationConsent('Add a task to my list'), true);
  assert.equal(hasTaskCreationConsent('Set a reminder for tomorrow'), true);
  assert.equal(hasTaskCreationConsent('Save this as a task'), true);
});

test('empty and ambiguous acknowledgements do not authorize creation', () => {
  assert.equal(hasTaskCreationConsent(''), false);
  assert.equal(hasTaskCreationConsent('ঠিক আছে'), false);
  assert.equal(hasTaskCreationConsent('হ্যাঁ'), false);
});
