import { parseGoogleNewsResults } from '../google-news.js';
import { fetchOriginalPage, newsArticleEligibility } from '../news-page.js';

const apiKey = process.env.SERPAPI_API_KEY;
if (!apiKey) {
  console.error('FAIL Live publisher test: SERPAPI_API_KEY repository secret is not configured.');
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

const candidates = parseGoogleNewsResults(data, query);
if (!candidates.length) {
  console.error('FAIL Live SerpApi response produced no usable publisher candidates.');
  process.exit(1);
}
const invalid = candidates.filter(item => {
  try {
    const url = new URL(item.url);
    return url.protocol !== 'https:' || item.discoveryOnly !== true || !item.domain ||
      /(^|\.)news\.google\.com$/i.test(url.hostname) ||
      /(^|\.)translate\.google(?:usercontent)?\.com$/i.test(url.hostname);
  } catch { return true; }
});
if (invalid.length) {
  console.error('FAIL Parser emitted invalid or non-discovery-only candidates:', invalid.length);
  process.exit(1);
}

console.log('PASS Live SerpApi Google News request');
console.log('PASS Structured response parsed by SONU production parser');
console.log('PASS Candidate URLs are HTTPS publisher discovery URLs');

const selected = candidates.slice(0, 8);
const outcomes = await Promise.all(selected.map(async candidate => {
  try {
    const page = await fetchOriginalPage(candidate.url);
    const eligibility = newsArticleEligibility({
      ...page,
      read: true,
      extractionMethod: 'direct'
    }, query);
    return {
      domain: new URL(candidate.url).hostname.toLowerCase().replace(/^www\./, ''),
      read: true,
      article: !!page.isArticle,
      publisherDateFound: !!page.publishedAt,
      eligible: eligibility.ok,
      reason: eligibility.ok ? 'verified' : eligibility.reason
    };
  } catch (error) {
    return {
      domain: candidate.domain,
      read: false,
      article: false,
      publisherDateFound: false,
      eligible: false,
      reason: String(error?.message || error).slice(0, 150)
    };
  }
}));

const verified = outcomes.filter(item => item.eligible);
const readable = outcomes.filter(item => item.read);
const articlePages = outcomes.filter(item => item.article);
const datedPages = outcomes.filter(item => item.publisherDateFound);

for (const item of outcomes) {
  console.log((item.eligible ? 'PASS ' : 'INFO ') + JSON.stringify(item));
}
console.log(JSON.stringify({
  serpApiHttpStatus: response.status,
  candidateCount: candidates.length,
  publisherPagesAttempted: selected.length,
  readablePublisherPages: readable.length,
  articleMetadataPages: articlePages.length,
  explicitPublisherDatePages: datedPages.length,
  verifiedRecentArticles: verified.length,
  googleNewsDateHintsPromotedToEvidence: 0
}));

if (!verified.length) {
  console.error('FAIL No live publisher page passed the production Article and publication-date eligibility checks.');
  process.exit(1);
}
console.log('PASS At least one live publisher page passed production Article/date eligibility');
