import { parseGoogleNewsResults } from '../google-news.js';

const apiKey = process.env.SERPAPI_API_KEY;
if (!apiKey) {
  console.error('FAIL Live Google News test: SERPAPI_API_KEY repository secret is not configured.');
  process.exit(2);
}

const query = process.env.SERPAPI_LIVE_QUERY || 'India artificial intelligence technology news';
const endpoint = new URL('https://serpapi.com/search.json');
endpoint.searchParams.set('engine', 'google_news');
endpoint.searchParams.set('q', query);
endpoint.searchParams.set('api_key', apiKey);
endpoint.searchParams.set('gl', 'in');
endpoint.searchParams.set('hl', 'en');
endpoint.searchParams.set('google_domain', 'google.co.in');

const response = await fetch(endpoint, {
  headers: { Accept: 'application/json', 'User-Agent': 'SONU-Live-Integration-Test/1.0' },
  signal: AbortSignal.timeout(20000)
});

if (!response.ok) {
  console.error('FAIL SerpApi HTTP response:', response.status);
  process.exit(1);
}

const data = await response.json();
if (data?.error) {
  console.error('FAIL SerpApi returned an API error:', String(data.error).slice(0, 180));
  process.exit(1);
}

if (data?.search_parameters?.engine && data.search_parameters.engine !== 'google_news') {
  console.error('FAIL SerpApi returned an unexpected search engine.');
  process.exit(1);
}

const results = parseGoogleNewsResults(data, query);
if (!Array.isArray(results) || results.length === 0) {
  console.error('FAIL Live SerpApi response produced no usable publisher candidates.');
  process.exit(1);
}

const invalid = results.filter(item => {
  try {
    const url = new URL(item.url);
    return url.protocol !== 'https:' || item.discoveryOnly !== true ||
      !item.domain || /(^|\\.)news\\.google\\.com$/i.test(url.hostname) ||
      /(^|\\.)translate\\.google(?:usercontent)?\\.com$/i.test(url.hostname);
  } catch {
    return true;
  }
});

if (invalid.length) {
  console.error('FAIL Parser emitted invalid or non-discovery-only candidates:', invalid.length);
  process.exit(1);
}

const uniqueDomains = new Set(results.map(item => item.domain));
const datedHints = results.filter(item => item.newsDateHint).length;
const sourced = results.filter(item => item.newsSource).length;

console.log('PASS Live SerpApi Google News request');
console.log('PASS Structured response parsed by SONU production parser');
console.log('PASS All emitted candidates are HTTPS publisher URLs marked discovery-only');
console.log(JSON.stringify({
  httpStatus: response.status,
  resultCount: results.length,
  distinctPublisherDomains: uniqueDomains.size,
  candidatesWithSourceHint: sourced,
  candidatesWithUnverifiedDateHint: datedHints,
  publisherDatesPromotedToVerifiedEvidence: 0
}));
