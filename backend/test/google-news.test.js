import test from 'node:test';
import assert from 'node:assert/strict';
import { parseGoogleNewsResults } from '../google-news.js';

const clean = value => String(value || '').replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ').trim();

test('parses a valid HTTPS publisher story and marks it discovery-only', () => {
  const [item] = parseGoogleNewsResults({
    news_results: [{
      title: 'India AI research breakthrough',
      link: 'https://example.org/news/india-ai',
      snippet: 'Researchers announce a new project.',
      source: { name: 'Example News' },
      date: '2 hours ago'
    }]
  }, 'India AI news', clean);

  assert.ok(item);
  assert.equal(item.url, 'https://example.org/news/india-ai');
  assert.equal(item.domain, 'example.org');
  assert.equal(item.newsSource, 'Example News');
  assert.equal(item.discoveryOnly, true);
  assert.match(item.snippet, /unverified publisher metadata/);
  assert.equal(Object.hasOwn(item, 'publishedAt'), false);
});

test('returns an empty list for empty or missing result arrays', () => {
  assert.deepEqual(parseGoogleNewsResults({}, 'query', clean), []);
  assert.deepEqual(parseGoogleNewsResults({ news_results: [] }, 'query', clean), []);
  assert.deepEqual(parseGoogleNewsResults(null, 'query', clean), []);
});

test('rejects malformed URLs, non-HTTPS URLs, and Google News wrapper URLs', () => {
  const rows = [
    { title: 'Bad URL', link: 'not a url' },
    { title: 'HTTP only', link: 'http://example.org/story' },
    { title: 'Google wrapper', link: 'https://news.google.com/articles/example' },
    { title: 'Translate wrapper', link: 'https://translate.google.com/translate?u=https%3A%2F%2Fexample.org' }
  ];
  assert.deepEqual(parseGoogleNewsResults({ news_results: rows }, 'query', clean), []);
});

test('does not promote missing or unverified dates into publisher evidence', () => {
  const [item] = parseGoogleNewsResults({
    news_results: [{
      title: 'Story without a date',
      link: 'https://publisher.example/story',
      source: { name: 'Unknown Blog' }
    }]
  }, 'query', clean);

  assert.ok(item);
  assert.equal(item.newsDateHint, '');
  assert.equal(item.discoveryOnly, true);
  assert.equal(Object.hasOwn(item, 'publishedAt'), false);
});

test('unfamiliar publishers remain discovery candidates, never trusted evidence', () => {
  const [item] = parseGoogleNewsResults({
    news_results: [{
      title: 'Unverified claim about AI',
      link: 'https://unknown-blog.example/post',
      source: { name: 'Unknown Blog' },
      date: '1 day ago'
    }]
  }, 'query', clean);

  assert.ok(item);
  assert.equal(item.newsSource, 'Unknown Blog');
  assert.equal(item.discoveryOnly, true);
  assert.equal(Object.hasOwn(item, 'verified'), false);
  assert.equal(Object.hasOwn(item, 'publishedAt'), false);
});

test('deduplicates identical publisher URLs', () => {
  const row = { title: 'Same story', link: 'https://example.org/story' };
  const results = parseGoogleNewsResults({ news_results: [row, row] }, 'query', clean);
  assert.equal(results.length, 1);
});
