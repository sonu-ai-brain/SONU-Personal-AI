import { normalizePublisherDomain } from './news-verification.js';

const KNOWLEDGE_CONTEXT = /knowledge\\s*base|জ্ঞানভান্ডার|জ্ঞানভাণ্ডার|আমার\\s+(?:সংরক্ষিত\\s+)?(?:ফাইল|নথি|বই)|নিজস্ব\\s+(?:ফাইল|নথি|বই)/i;
const NO_SEARCH = /(?:সার্চ|search).{0,35}(?:করবে না|করো না|করবেন না|করতে হবে না|নয়|নয়)|(?:don't|do not|no)\\s+(?:live\\s+|web\\s+|online\\s+)?search/i;

export function isGeneralWebSearchIntent(prompt) {
  const text = String(prompt || '').trim();
  if (!text || KNOWLEDGE_CONTEXT.test(text) || NO_SEARCH.test(text)) return false;
  const BengaliFactLookup = /(?:গান|গানটি|গানটিতে|সঙ্গীত|সিনেমা|ছবি|চলচ্চিত্র).{0,90}(?:কে.{0,35}(?:কণ্ঠ|কন্ঠ|গেয়েছেন|গেয়েছেন|গেয়েছে|গেয়েছে|গেয়েছিলেন|গেয়েছিলেন|গায়ক|গায়ক|কণ্ঠশিল্পী|অভিনয়|অভিনয়|পরিচালনা|লিখেছেন)|(?:গায়ক|গায়ক|কণ্ঠশিল্পী|কণ্ঠ দিয়েছেন|কন্ঠ দিয়েছেন|কন্ঠ দিয়েছেন))|(?:কে|কার).{0,45}(?:গেয়েছেন|গেয়েছেন|গেয়েছে|গেয়েছে|কণ্ঠ দিয়েছেন|কন্ঠ দিয়েছেন|কণ্ঠ দিয়েছেন|কন্ঠ দিয়েছেন|লিখেছেন|পরিচালনা করেছেন|অভিনয় করেছেন|অভিনয় করেছেন|অভিনেতা|অভিনেত্রী|গায়ক|গায়ক|কণ্ঠশিল্পী)/i.test(text);
  const EnglishFactLookup = /\\bwho\\s+(?:sang|sings|is the singer|performed|wrote|directed|starred|invented|founded|discovered)|\\bwho is the (?:author|writer|director|singer|actor|actress)|\\bwhen (?:was|did)|\\bwhere (?:was|is|did)|\\bwhich (?:film|movie|song|book|country|person)/i.test(text);
  return BengaliFactLookup || EnglishFactLookup;
}

export function shouldExposeSearchSources(prompt) {
  return /উৎস|সূত্র|সোর্স|রেফারেন্স|তথ্যসূত্র|লিংক|লিঙ্ক|ওয়েবসাইট|ওয়েবসাইট|কোথা থেকে|সার্চের বিবরণ|কীভাবে সার্চ|source|citation|reference|\\burls?\\b|\\blinks?\\b|where did you find/i.test(String(prompt || ''));
}

function bodyTokens(value) {
  return new Set((String(value || '').toLowerCase().match(/[a-z0-9]{3,}|[\\u0980-\\u09ff]{3,}/g) || []));
}

function bodySimilarity(left, right) {
  if (left.size < 30 || right.size < 30) return 0;
  let overlap = 0;
  for (const token of left) if (right.has(token)) overlap++;
  return overlap / (left.size + right.size - overlap);
}

export function selectIndependentSearchPages(pages) {
  const selected = [];
  const domains = new Set();
  for (const page of Array.isArray(pages) ? pages : []) {
    if (!page?.read || String(page.text || '').trim().length <= 100) continue;
    const domain = normalizePublisherDomain(page.domain || page.finalUrl || page.url);
    if (!domain || domains.has(domain)) continue;
    const tokens = bodyTokens(page.text);
    const syndicated = selected.some(existing => bodySimilarity(tokens, bodyTokens(existing.text)) >= 0.92);
    if (syndicated) continue;
    selected.push({ ...page, publisherDomain: domain, sourceIndependence: 'independent_publisher' });
    domains.add(domain);
  }
  return selected;
}

export function buildGeneralSearchAudit(pages, prompt = '') {
  const readable = (Array.isArray(pages) ? pages : []).filter(page =>
    page?.read && String(page.text || '').trim().length > 100
  );
  const independent = selectIndependentSearchPages(readable);
  const independentUrls = new Set(independent.map(page => page.finalUrl || page.url));
  return {
    sourceDisclosureRequested: shouldExposeSearchSources(prompt),
    readablePageCount: readable.length,
    independentPublisherCount: independent.length,
    independentPublisherDomains: independent.map(page => page.publisherDomain),
    sources: readable.map(page => ({
      title: String(page.pageTitle || page.title || '').slice(0, 180),
      domain: normalizePublisherDomain(page.domain || page.finalUrl || page.url),
      url: String(page.finalUrl || page.url || '').slice(0, 500),
      providers: Array.isArray(page.providers) ? page.providers : [],
      publishedAt: page.publishedAt || null,
      independentPublisher: independentUrls.has(page.finalUrl || page.url)
    }))
  };
}
