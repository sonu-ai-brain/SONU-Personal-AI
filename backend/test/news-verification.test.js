import test from 'node:test';
import assert from 'node:assert/strict';
import { buildCurrentNewsQueries } from '../news-query.js';
import {
  normalizePublisherDomain, isPrimarySourceDomain, areSyndicatedCopies, parseVerifiedPublicationDate,
  parseVerifiedPublicationDate,
  selectIndependentNewsPages, selectPublisherDiverseCandidates
} from '../news-verification.js';

test('current news query planner uses India current year and filters stale planner years', () => {
  const now = new Date('2026-12-15T10:00:00.000Z');
  const queries = buildCurrentNewsQueries(
    'আজকের AI খবর',
    ['AI news 2024', 'AI news 2026 official source'],
    ['AI developments 2025'],
    now
  );
  assert.ok(queries.some(q => q.includes('2026')));
  assert.ok(!queries.some(q => /\b2024\b|\b2025\b/.test(q)));
});

test('explicit historical year is preserved when user asks for it', () => {
  const queries = buildCurrentNewsQueries('AI news 2024', ['AI news 2024'], [], new Date('2026-12-15T00:00:00Z'));
  assert.ok(queries.every(q => !/\b2026\b/.test(q) || q.includes('2024')));
});

test('normalizes mobile and common multi-level publisher domains', () => {
  assert.equal(normalizePublisherDomain('https://www.timesofindia.indiatimes.com/tech/story'), 'indiatimes.com');
  assert.equal(normalizePublisherDomain('https://m.bbc.co.uk/news/ai'), 'bbc.co.uk');
  assert.equal(normalizePublisherDomain('https://news.example.com/article'), 'example.com');
});

test('official vendor pages are primary sources, not independent news publishers', () => {
  assert.equal(isPrimarySourceDomain('https://www.apple.com/newsroom/story'), true);
  assert.equal(isPrimarySourceDomain('https://openai.com/index/example'), true);
  assert.equal(isPrimarySourceDomain('https://www.reuters.com/technology/example'), false);
});

test('near-identical headlines and copied article text are syndicated duplicates', () => {
  assert.equal(areSyndicatedCopies(
    { title: 'Apple launches new Siri AI features today' },
    { title: 'Apple launches new Siri AI features today' }
  ), true);
  const common = 'The company announced a new artificial intelligence feature for its devices and users can now manage tasks more easily. '.repeat(8);
  assert.equal(areSyndicatedCopies({ title:'Outlet A story', text:common }, { title:'Outlet B story', text:common }), true);
});

test('publication date parser rejects invalid calendar dates and accepts publisher date formats', () => {
  assert.equal(parseVerifiedPublicationDate('2026-12-15T10:00:00.000Z'), Date.parse('2026-12-15T10:00:00.000Z'));
  assert.equal(parseVerifiedPublicationDate('2026-02-30'), null);
  assert.equal(parseVerifiedPublicationDate('2026-13-01'), null);
  assert.equal(parseVerifiedPublicationDate('not-a-date'), null);
  assert.equal(parseVerifiedPublicationDate('Tue, 15 Dec 2026 10:00:00 GMT'), Date.parse('Tue, 15 Dec 2026 10:00:00 GMT'));
  assert.equal(parseVerifiedPublicationDate('December 15, 2026'), Date.parse('December 15, 2026'));
});

test('independent publisher selection rejects malformed and implausibly future dates', () => {
  const pages = [
    { domain: 'invalid.example', publishedAt: '2026-02-30', text: 'A'.repeat(150) },
    { domain: 'future.example', publishedAt: '2099-12-15T00:00:00Z', text: 'B'.repeat(150) },
    { domain: 'valid.example', publishedAt: '2026-12-15T00:00:00Z', text: 'C'.repeat(150) }
  ];
  assert.deepEqual(
    selectIndependentNewsPages(pages).map(page => page.publisherDomain),
    ['valid.example']
  );
});

test('counts unique independent publishers, excluding official primary source and syndicated copies', () => {
  const pages = [
    { domain:'apple.com', title:'Official announcement', publishedAt:'2026-12-15', text:'Official vendor announcement text.' },
    { domain:'timesofindia.indiatimes.com', title:'Apple launches Siri AI features', publishedAt:'2026-12-15', text:'The company launched Siri AI features. '.repeat(12) },
    { domain:'www.indiatimes.com', title:'Same publisher mirror', publishedAt:'2026-12-15', text:'Different story text.' },
    { domain:'tech.example.com', title:'Apple launches Siri AI features', publishedAt:'2026-12-15', text:'The company launched Siri AI features. '.repeat(12) },
    { domain:'reuters.com', title:'Independent report on Siri update', publishedAt:'2026-12-15', text:'Reuters separately reports on the software update. '.repeat(12) }
  ];
  const selected = selectIndependentNewsPages(pages);
  assert.deepEqual(selected.map(p=>p.publisherDomain), ['indiatimes.com','reuters.com']);
  assert.deepEqual(selectIndependentNewsPages([{domain:'example.com',title:'Undated article'}]), []);
});

test('publication date parser rejects impossible dates and accepts supported formats', () => {
  assert.equal(parseVerifiedPublicationDate('2026-02-30'), null);
  assert.equal(parseVerifiedPublicationDate('2026-13-01'), null);
  assert.equal(parseVerifiedPublicationDate('not-a-date'), null);
  assert.ok(Number.isFinite(parseVerifiedPublicationDate('2026-12-15T09:30:00Z')));
  assert.ok(Number.isFinite(parseVerifiedPublicationDate('15 December 2026')));
  assert.ok(Number.isFinite(parseVerifiedPublicationDate('December 15, 2026')));
});

test('independent publisher count rejects invalid and future publication dates', () => {
  const now = new Date('2026-12-15T12:00:00Z');
  const pages = [
    { domain:'invalid.example', title:'Invalid calendar date', publishedAt:'2026-02-30', text:'An article body with enough content. '.repeat(8) },
    { domain:'future.example', title:'Future article', publishedAt:'2027-01-20', text:'An article body with enough content. '.repeat(8) },
    { domain:'valid.example', title:'Valid article', publishedAt:'2026-12-15T10:00:00Z', text:'A separately written article body with enough detail. '.repeat(8) }
  ];
  assert.deepEqual(selectIndependentNewsPages(pages, now).map(p=>p.publisherDomain), ['valid.example']);
});

test('candidate selection prioritizes publisher diversity before second stories', () => {
  const input = [
    { domain:'a.com', id:'a1' }, { domain:'a.com', id:'a2' },
    { domain:'b.net', id:'b1' }, { domain:'c.org', id:'c1' }
  ];
  const selected = selectPublisherDiverseCandidates(input, 4, 2);
  assert.deepEqual(selected.map(x=>x.id), ['a1','b1','c1','a2']);
});
