const MULTI_LEVEL_PUBLIC_SUFFIXES = new Set([
  'co.in','firm.in','net.in','org.in','gen.in','ind.in',
  'co.uk','org.uk','ac.uk','gov.uk',
  'com.au','net.au','org.au','edu.au','gov.au',
  'co.nz','org.nz','govt.nz',
  'com.br','com.mx','com.sg','com.my','com.ph','com.hk','com.tw',
  'co.jp','co.kr','co.za','com.tr','com.ar','com.cn'
]);

const PRIMARY_SOURCE_ROOTS = [
  'apple.com','openai.com','google.com','deepmind.google','microsoft.com',
  'nvidia.com','meta.com','anthropic.com','amazon.com','aws.amazon.com',
  'ibm.com','intel.com','qualcomm.com','samsung.com','tesla.com',
  'x.ai','huggingface.co','blog.google','ai.meta.com'
];

const STOP_WORDS = new Set([
  'the','and','for','with','from','that','this','was','were','are','has','have',
  'will','into','about','after','before','their','they','them','said','says',
  'more','than','also','when','what','where','which','while','your','you',
  'একটি','এবং','জন্য','থেকে','করে','করা','হয়েছে','হয়েছে','নিয়ে','নিয়ে',
  'তার','এই','সেই','যে','যা','কিন্তু','আরও','একই','আজকের','সর্বশেষ','খবর'
]);

export function normalizePublisherDomain(value) {
  try {
    const raw = String(value || '').trim();
    const url = raw.includes('://') ? new URL(raw) : new URL('https://' + raw);
    if (url.protocol !== 'https:' && url.protocol !== 'http:') return '';
    let host = url.hostname.toLowerCase().replace(/^www\./, '').replace(/\.$/, '');
    host = host.replace(/^(?:m|amp|mobile)\./, '');
    if (!host || host === 'localhost') return '';
    const labels = host.split('.').filter(Boolean);
    if (labels.length <= 2) return host;
    const suffix2 = labels.slice(-2).join('.');
    return MULTI_LEVEL_PUBLIC_SUFFIXES.has(suffix2)
      ? labels.slice(-3).join('.')
      : suffix2;
  } catch (_) {
    return '';
  }
}

export function isPrimarySourceDomain(value) {
  const domain = normalizePublisherDomain(value);
  if (!domain) return false;
  return PRIMARY_SOURCE_ROOTS.some(root => domain === root || domain.endsWith('.' + root));
}

function tokens(value) {
  return new Set((String(value || '').toLowerCase().match(/[a-z0-9]{3,}|[\u0980-\u09ff]{3,}/g) || [])
    .filter(token => !STOP_WORDS.has(token)));
}

function similarity(left, right) {
  if (!left.size || !right.size) return 0;
  let overlap = 0;
  for (const token of left) if (right.has(token)) overlap++;
  return overlap / (left.size + right.size - overlap);
}

export function areSyndicatedCopies(left, right) {
  const titleSimilarity = similarity(tokens(left?.pageTitle || left?.title), tokens(right?.pageTitle || right?.title));
  if (titleSimilarity >= 0.88) return true;
  const leftText = tokens(String(left?.text || '').slice(0, 7000));
  const rightText = tokens(String(right?.text || '').slice(0, 7000));
  return leftText.size >= 35 && rightText.size >= 35 && similarity(leftText, rightText) >= 0.92;
}

export function parseVerifiedPublicationDate(value) {
  if (typeof value !== 'string' || !value.trim()) return null;
  const raw = value.trim();
  const iso = raw.match(/^(\\d{4})-(\\d{2})-(\\d{2})(?:$|[Tt ])/);
  if (iso) {
    const year = Number(iso[1]), month = Number(iso[2]), day = Number(iso[3]);
    const calendar = new Date(Date.UTC(year, month - 1, day));
    if (calendar.getUTCFullYear() !== year || calendar.getUTCMonth() !== month - 1 || calendar.getUTCDate() !== day) return null;
    const timestamp = Date.parse(raw);
    return Number.isFinite(timestamp) ? timestamp : null;
  }
  const named = raw.match(/^(?:\\w{3},?\\s+)?(\\d{1,2})\\s+([A-Za-z]{3,9})\\s+(\\d{4})/);
  const us = raw.match(/^([A-Za-z]{3,9})\\s+(\\d{1,2}),?\\s+(\\d{4})/);
  const months = ['jan','feb','mar','apr','may','jun','jul','aug','sep','oct','nov','dec'];
  let year, month, day;
  if (named) {
    day = Number(named[1]); month = months.indexOf(named[2].slice(0,3).toLowerCase()) + 1; year = Number(named[3]);
  } else if (us) {
    month = months.indexOf(us[1].slice(0,3).toLowerCase()) + 1; day = Number(us[2]); year = Number(us[3]);
  } else return null;
  if (!month) return null;
  const calendar = new Date(Date.UTC(year, month - 1, day));
  if (calendar.getUTCFullYear() !== year || calendar.getUTCMonth() !== month - 1 || calendar.getUTCDate() !== day) return null;
  const timestamp = Date.parse(raw);
  return Number.isFinite(timestamp) ? timestamp : null;
}

export function isValidPublicationDate(value, now = new Date()) {
  if (value === null || value === undefined || value === '') return false;
  const parsed = value instanceof Date ? value : new Date(value);
  if (!Number.isFinite(parsed.getTime())) return false;

  // JavaScript may normalize impossible date-only values such as 2026-02-30.
  const raw = String(value).trim();
  const dateOnly = raw.match(/^(\\d{4})-(\\d{2})-(\\d{2})$/);
  if (dateOnly) {
    const year = Number(dateOnly[1]);
    const month = Number(dateOnly[2]);
    const day = Number(dateOnly[3]);
    const check = new Date(Date.UTC(year, month - 1, day));
    if (check.getUTCFullYear() !== year || check.getUTCMonth() !== month - 1 || check.getUTCDate() !== day) return false;
  }

  const referenceTime = now instanceof Date ? now.getTime() : new Date(now).getTime();
  if (!Number.isFinite(referenceTime)) return false;
  // Allow a small clock/time-zone skew, but never count implausibly future-dated pages.
  return parsed.getTime() <= referenceTime + 24 * 60 * 60 * 1000;
}

export function selectIndependentNewsPages(pages, now = new Date()) {
  const selected = [];
  const domains = new Set();
  for (const page of Array.isArray(pages) ? pages : []) {
    const domain = normalizePublisherDomain(page?.domain || page?.finalUrl || page?.url);
    // Count only pages with a real calendar date; reject malformed and implausibly future dates.
    const publishedAt = parseVerifiedPublicationDate(page?.publishedAt);
    if (publishedAt === null || publishedAt > Date.now() + 24 * 60 * 60 * 1000 ||
        !domain || isPrimarySourceDomain(domain) || domains.has(domain)) continue;
    if (selected.some(existing => areSyndicatedCopies(existing, page))) continue;
    selected.push({ ...page, publisherDomain: domain, sourceIndependence: 'independent_publisher' });
    domains.add(domain);
  }
  return selected;
}

export function selectPublisherDiverseCandidates(candidates, max = 14, perDomain = 2) {
  const input = Array.isArray(candidates) ? candidates : [];
  const selected = [];
  const counts = new Map();
  // First pass: one candidate from as many distinct publishers as possible.
  for (const page of input) {
    const domain = normalizePublisherDomain(page?.domain || page?.url);
    if (!domain || counts.has(domain)) continue;
    selected.push(page);
    counts.set(domain, 1);
    if (selected.length >= max) return selected;
  }
  // Second pass: allow another article from an already represented publisher.
  for (const page of input) {
    if (selected.includes(page)) continue;
    const domain = normalizePublisherDomain(page?.domain || page?.url);
    if (!domain) continue;
    const count = counts.get(domain) || 0;
    if (count >= perDomain) continue;
    selected.push(page);
    counts.set(domain, count + 1);
    if (selected.length >= max) break;
  }
  return selected;
}
