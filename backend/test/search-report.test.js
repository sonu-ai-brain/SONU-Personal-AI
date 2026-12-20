import test from 'node:test';
import assert from 'node:assert/strict';
import { buildSearchReport, formatReportText } from '../search-report.js';

const now = Date.parse('2026-12-18T00:00:00Z');
const page = (domain, publishedAt, extra = {}) => ({ domain, title: domain + ' খবর', url: 'https://' + domain + '/a', publishedAt, ...extra });

test('two independent domains are cross-checked', () => {
  const r = buildSearchReport({ queries: ['a', 'b'], providerStats: { Bing: { attempts: 2, successes: 2, results: 10 } }, relevantPages: [page('a.com', '2026-12-17T00:00:00Z'), page('b.org', '2026-12-16T00:00:00Z')], newsIntent: true, now });
  assert.equal(r.level, 'cross_checked');
  assert.equal(r.counts.independentDomains, 2);
  assert.equal(r.warnings.length, 0);
});

test('same publisher twice is a single source, not verified', () => {
  const r = buildSearchReport({ relevantPages: [page('a.com', '2026-12-17T00:00:00Z'), page('a.com', '2026-12-16T00:00:00Z', { url: 'https://a.com/b' })], now });
  assert.equal(r.level, 'single_source');
  assert.match(formatReportText(r), /নিশ্চিত নয়/);
});

test('no evidence is reported honestly as failed, with provider errors', () => {
  const r = buildSearchReport({ providerStats: { Bing: { attempts: 2, successes: 0, results: 0 }, Brave: { attempts: 2, successes: 2, results: 5 } }, searchErrors: ['Bing timeout'], relevantPages: [], now });
  assert.equal(r.level, 'failed');
  assert.deepEqual(r.providers.filter(p => !p.ok).map(p => p.name), ['Bing']);
  assert.ok(r.warnings.some(w => /Bing/.test(w)));
  assert.match(formatReportText(r), /যাচাই করা যায়নি/);
});

test('old news is flagged and missing dates are noted', () => {
  const old = buildSearchReport({ relevantPages: [page('a.com', '2026-09-01T00:00:00Z'), page('b.com', '')], newsIntent: true, now });
  assert.ok(old.sources[0].stale);
  const undated = buildSearchReport({ relevantPages: [page('a.com', ''), page('b.com', '')], newsIntent: true, now });
  assert.ok(undated.warnings.some(w => /তারিখ/.test(w)));
});

test('sources and links are hidden unless the user asked for them', () => {
  const r = buildSearchReport({ providerStats: { Bing: { attempts: 1, successes: 1, results: 5 } }, relevantPages: [page('a.com', '2026-12-17T00:00:00Z'), page('b.org', '2026-12-16T00:00:00Z')], newsIntent: true, now });
  const hidden = formatReportText(r, { showSources: false });
  assert.doesNotMatch(hidden, /https?:\/\//);
  assert.doesNotMatch(hidden, /a\.com/);
  assert.match(hidden, /একাধিক স্বাধীন উৎসে/);
  assert.match(formatReportText(r, { showSources: true }), /https:\/\/a\.com\/a/);
});
