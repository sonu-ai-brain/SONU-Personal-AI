import test from 'node:test';
import assert from 'node:assert/strict';
import {
  extractPageEvidence, fetchOriginalPage, isPublicAddress,
  newsArticleEligibility, validatePublicWebUrl
} from '../news-page.js';

const NOW = Date.parse('2026-12-14T12:00:00.000Z');
const recent = new Date(NOW - 2 * 60 * 60 * 1000).toISOString();
const validHtml = (date = recent) => '<html><head><title>AI research update</title>' +
  '<script type="application/ld+json">{"@context":"https://schema.org","@type":"NewsArticle","headline":"AI research update","datePublished":"' + date + '"}</script>' +
  '</head><body><article><p>' + 'A substantive publisher article paragraph. '.repeat(8) + '</p></article></body></html>';
const publicLookup = async host => [{ address: host === 'redirect.test' ? '203.0.113.10' : '8.8.8.8', family: 4 }];

test('extracts publisher NewsArticle JSON-LD and explicit publication date', () => {
  const page = extractPageEvidence(validHtml());
  assert.equal(page.isArticle, true);
  assert.equal(page.publishedAt, recent);
  assert.match(page.articleType, /NewsArticle/);
  assert.ok(page.text.length > 100);
});

test('accepts recent direct publisher Article evidence only', () => {
  const page = extractPageEvidence(validHtml());
  assert.equal(newsArticleEligibility({ ...page, read: true, extractionMethod: 'direct' }, 'latest AI news', { now: NOW }).ok, true);
});

test('accepts a dated, substantial report page even when Article metadata is absent', () => {
  const page = {
    isArticle: false,
    publishedAt: recent,
    text: 'A detailed official research report with substantive findings. '.repeat(12),
    finalUrl: 'https://example.org/research/annual-ai-index-report'
  };
  assert.equal(newsArticleEligibility({ ...page, read: true, extractionMethod: 'direct' }, 'latest AI report', { now: NOW }).ok, true);
});

test('does not accept an undated or non-article-like page without Article metadata', () => {
  const page = {
    isArticle: false,
    publishedAt: '',
    text: 'A detailed page. '.repeat(100),
    finalUrl: 'https://example.org/category/technology'
  };
  assert.equal(newsArticleEligibility({ ...page, read: true, extractionMethod: 'direct' }, 'latest technology news', { now: NOW }).ok, false);
});

test('rejects category page, missing date, stale date, future date and unverified reader date', () => {
  const recentPage = extractPageEvidence(validHtml());
  const category = { ...recentPage, isArticle: false };
  assert.equal(newsArticleEligibility({ ...category, read: true, extractionMethod: 'direct' }, 'news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...recentPage, publishedAt: '', read: true, extractionMethod: 'direct' }, 'news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...recentPage, publishedAt: '2026-11-01T00:00:00.000Z', read: true, extractionMethod: 'direct' }, 'news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...recentPage, publishedAt: '2026-12-16T00:00:00.000Z', read: true, extractionMethod: 'direct' }, 'news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...recentPage, extractionMethod: 'reader_proxy', readerPublishedAtExplicit: false }, 'news', { now: NOW }).ok, false);
});

test('rejects unsafe address classes and accepts public addresses', () => {
  for (const ip of ['127.0.0.1','10.0.0.1','172.16.0.1','192.168.1.1','169.254.1.1','100.64.0.1','224.0.0.1','::1','fc00::1','fe80::1','2001:db8::1']) {
    assert.equal(isPublicAddress(ip), false, ip);
  }
  for (const ip of ['8.8.8.8','1.1.1.1','2606:4700:4700::1111']) {
    assert.equal(isPublicAddress(ip), true, ip);
  }
});

test('rejects HTTP, credentials, IP literals and DNS resolving to private addresses', async () => {
  await assert.rejects(validatePublicWebUrl('http://example.com/story', publicLookup));
  await assert.rejects(validatePublicWebUrl('https://user:pass@example.com/story', publicLookup));
  await assert.rejects(validatePublicWebUrl('https://127.0.0.1/story', publicLookup));
  await assert.rejects(validatePublicWebUrl('https://private.test/story', async () => [{ address: '10.0.0.4', family: 4 }]));
  await assert.rejects(validatePublicWebUrl('https://mixed.test/story', async () => [
    { address: '8.8.8.8', family: 4 }, { address: '192.168.1.2', family: 4 }
  ]));
});

test('pins the validated DNS address for the request and revalidates every redirect', async () => {
  const calls = [];
  const lookup = async host => {
    calls.push('dns:' + host);
    return [{ address: host === 'publisher.test' ? '8.8.8.8' : '10.0.0.8', family: 4 }];
  };
  let requestCount = 0;
  const requestPage = async (url, address) => {
    requestCount++;
    assert.equal(address, '8.8.8.8');
    return { status: 302, headers: { location: 'https://private.test/internal' }, body: '' };
  };
  await assert.rejects(fetchOriginalPage('https://publisher.test/story', { lookup, requestPage }), /পাবলিক সার্ভারে/);
  assert.equal(requestCount, 1);
  assert.deepEqual(calls, ['dns:publisher.test','dns:private.test']);
});

test('does not follow more than three redirects', async () => {
  let requestCount = 0;
  const lookup = async () => [{ address: '8.8.8.8', family: 4 }];
  const requestPage = async url => {
    requestCount++;
    return { status: 302, headers: { location: '/next-' + requestCount }, body: '' };
  };
  await assert.rejects(fetchOriginalPage('https://publisher.test/start', { lookup, requestPage }), /redirect সীমা/);
  assert.equal(requestCount, 4);
});

test('rejects oversized responses, timeouts and non-HTML content from the bounded fetch contract', async () => {
  const lookup = async () => [{ address: '8.8.8.8', family: 4 }];
  await assert.rejects(fetchOriginalPage('https://publisher.test/story', {
    lookup, requestPage: async () => { throw new Error('ওয়েবপেজ নির্ধারিত আকারের চেয়ে বড়।'); }
  }), /নির্ধারিত আকার/);
  await assert.rejects(fetchOriginalPage('https://publisher.test/story', {
    lookup, requestPage: async () => { throw new Error('ওয়েবপেজ পড়ার সময়সীমা শেষ।'); }
  }), /সময়.*সীমা|সময়.*সীমা/);
  await assert.rejects(fetchOriginalPage('https://publisher.test/story', {
    lookup, requestPage: async () => ({ status: 200, headers: { 'content-type': 'application/pdf' }, body: '' })
  }), /HTML ওয়েবপেজ নয়/);
});
