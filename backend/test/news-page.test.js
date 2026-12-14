import test from 'node:test';
import assert from 'node:assert/strict';
import {
  extractPageEvidence, extractPdfEvidence, fetchOriginalPage, isPublicAddress,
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

test('rejects category page, missing date, stale date, future date and unverified reader date', () => {
  const recentPage = extractPageEvidence(validHtml());
  const category = { ...recentPage, isArticle: false };
  assert.equal(newsArticleEligibility({ ...category, read: true, extractionMethod: 'direct' }, 'news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...recentPage, publishedAt: '', read: true, extractionMethod: 'direct' }, 'news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...recentPage, publishedAt: '2026-11-01T00:00:00.000Z', read: true, extractionMethod: 'direct' }, 'news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...recentPage, publishedAt: '2026-12-16T00:00:00.000Z', read: true, extractionMethod: 'direct' }, 'news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...recentPage, extractionMethod: 'reader_proxy', readerPublishedAtExplicit: false }, 'news', { now: NOW }).ok, false);
});


test('honors an explicit seven-day window in Bengali and English', () => {
  const pageAtSixDays = extractPageEvidence(validHtml(new Date(NOW - 6 * 24 * 60 * 60 * 1000).toISOString()));
  const pageAtEightDays = extractPageEvidence(validHtml(new Date(NOW - 8 * 24 * 60 * 60 * 1000).toISOString()));
  assert.equal(newsArticleEligibility({ ...pageAtSixDays, read: true, extractionMethod: 'direct' }, 'গত ৭ দিনের সর্বশেষ AI খবর', { now: NOW }).ok, true);
  assert.equal(newsArticleEligibility({ ...pageAtEightDays, read: true, extractionMethod: 'direct' }, 'গত ৭ দিনের সর্বশেষ AI খবর', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...pageAtEightDays, read: true, extractionMethod: 'direct' }, 'latest AI news from the last 7 days', { now: NOW }).ok, false);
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
  }), /PDF ফাইল খালি|নির্ধারিত আকার/);
});


test('extracts PDF text and only accepts an explicitly labelled publication date', async () => {
  const fakeLoader = () => ({
    promise: Promise.resolve({
      numPages: 1,
      getPage: async () => ({ getTextContent: async () => ({ items: [
        { str: 'India AI Technology Bulletin' }, { str: 'Published on: December 10, 2026' },
        { str: 'Substantive publisher PDF article text. '.repeat(8) }
      ] }), cleanup() {} }),
      getMetadata: async () => ({ info: { Title: 'India AI Technology Bulletin', CreationDate: 'D:20261214090000' } })
    }),
    destroy: async () => {}
  });
  const page = await extractPdfEvidence(Buffer.from('%PDF-test'), { getDocument: fakeLoader });
  assert.equal(page.isArticle, true);
  assert.equal(page.publishedAt, '2026-12-10T00:00:00.000Z');
  assert.equal(page.pdfPublisherDateExplicit, true);
});

test('does not mistake PDF creation metadata for publisher publication date', async () => {
  const fakeLoader = () => ({
    promise: Promise.resolve({
      numPages: 1,
      getPage: async () => ({ getTextContent: async () => ({ items: [{ str: 'Report title. ' + 'PDF text content. '.repeat(12) }] }) }),
      getMetadata: async () => ({ info: { Title: 'Report title', CreationDate: 'D:20261214090000' } })
    }),
    destroy: async () => {}
  });
  const page = await extractPdfEvidence(Buffer.from('%PDF-test'), { getDocument: fakeLoader });
  assert.equal(page.publishedAt, '');
  assert.equal(page.isArticle, false);
});

test('preserves publisher HTTP 403 status for compliant alternate-page handling', async () => {
  await assert.rejects(fetchOriginalPage('https://publisher.test/story', {
    lookup: publicLookup,
    requestPage: async () => ({ status: 403, headers: { 'content-type': 'text/html' }, body: '' })
  }), error => error.status === 403 && /HTTP 403/.test(error.message));
});

test('accepts only verified publisher AMP and explicitly dated PDF extraction methods', () => {
  const page = extractPageEvidence(validHtml());
  assert.equal(newsArticleEligibility({ ...page, read: true, extractionMethod: 'publisher_amp', publisherAlternateVerified: true }, 'latest AI news', { now: NOW }).ok, true);
  assert.equal(newsArticleEligibility({ ...page, read: true, extractionMethod: 'publisher_amp', publisherAlternateVerified: false }, 'latest AI news', { now: NOW }).ok, false);
  assert.equal(newsArticleEligibility({ ...page, read: true, extractionMethod: 'pdf_text', pdfPublisherDateExplicit: true }, 'latest AI news', { now: NOW }).ok, true);
  assert.equal(newsArticleEligibility({ ...page, read: true, extractionMethod: 'pdf_text', pdfPublisherDateExplicit: false }, 'latest AI news', { now: NOW }).ok, false);
});
