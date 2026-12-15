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

export function selectIndependentNewsPages(pages) {
  const selected = [];
  const domains = new Set();
  for (const page of Array.isArray(pages) ? pages : []) {
    const domain = normalizePublisherDomain(page?.domain || page?.finalUrl || page?.url);
    // A publisher is counted only when its original page exposes a publication date.
    if (!page?.publishedAt || !domain || isPrimarySourceDomain(domain) || domains.has(domain)) continue;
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
