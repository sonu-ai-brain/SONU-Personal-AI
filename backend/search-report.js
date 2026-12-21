// Structured, code-computed web-search report. The verification level is decided here from real
// evidence (pages actually read, independent domains, dates), never by the language model.

const DAY = 24 * 60 * 60 * 1000;

export function buildSearchReport({
  queries = [], providerStats = {}, searchErrors = [], rawCount = 0, candidateCount = 0,
  pagesAttempted = 0, readableCount = 0, relevantPages = [], newsIntent = false, studyIntent = false,
  rejectedNews = [], now = Date.now()
} = {}) {
  const sources = relevantPages.map(p => {
    const ts = p.publishedAt ? Date.parse(p.publishedAt) : NaN;
    const ageDays = Number.isNaN(ts) ? null : Math.max(0, Math.floor((now - ts) / DAY));
    return {
      title: String(p.pageTitle || p.title || p.domain || '').slice(0, 140),
      domain: p.domain || '',
      url: p.finalUrl || p.url || '',
      publishedAt: Number.isNaN(ts) ? '' : new Date(ts).toISOString().slice(0, 10),
      ageDays,
      stale: newsIntent && ageDays !== null && ageDays > 30
    };
  }).filter(s => s.url);
  const domains = [...new Set(sources.map(s => s.domain).filter(Boolean))];
  const providers = Object.entries(providerStats).map(([name, s]) => ({
    name, attempts: s.attempts || 0, successes: s.successes || 0, results: s.results || 0,
    ok: (s.successes || 0) > 0
  }));
  const failedProviders = providers.filter(p => p.attempts > 0 && !p.ok).map(p => p.name);

  let level; let label;
  if (!sources.length) { level = 'failed'; label = 'যাচাই করা যায়নি'; }
  else if (domains.length >= 2) { level = 'cross_checked'; label = 'একাধিক স্বাধীন উৎসে মিলিয়ে দেখা হয়েছে'; }
  else { level = 'single_source'; label = 'শুধু একটি উৎসে পাওয়া গেছে, নিশ্চিত নয়'; }

  const warnings = [];
  if (level === 'failed') warnings.push('কোনো নির্ভরযোগ্য মূল পৃষ্ঠা পড়ে প্রমাণ পাওয়া যায়নি। তাই এটি নিশ্চিত তথ্য নয়।');
  if (level === 'single_source') warnings.push('একটি স্বাধীন উৎসের ওপর নির্ভর করছে; গুরুত্বপূর্ণ হলে আরেকটি সূত্রে যাচাই করুন।');
  if (failedProviders.length) warnings.push('এই সার্চ উৎস কাজ করেনি: ' + failedProviders.join(', ') + '।');
  if (sources.some(s => s.stale)) warnings.push('কিছু সূত্র ৩০ দিনের বেশি পুরোনো; সাম্প্রতিক তথ্য হিসেবে ধরা হয়নি।');
  if (newsIntent && sources.length && !sources.some(s => s.publishedAt)) warnings.push('কোনো সূত্রের প্রকাশের তারিখ শনাক্ত করা যায়নি।');
  if (rejectedNews.length) warnings.push(rejectedNews.length + 'টি সংবাদ-পৃষ্ঠা তারিখ বা Article যাচাইয়ে বাদ পড়েছে।');
  if (level === 'failed' && searchErrors.length) warnings.push('ত্রুটি: ' + searchErrors.slice(0, 2).map(e => String(e).slice(0, 140)).join(' | '));

  return {
    generatedAt: new Date(now).toISOString(),
    mode: studyIntent ? 'study' : (newsIntent ? 'news' : 'general'),
    level, label, queries: queries.slice(0, 4),
    providers, counts: { raw: rawCount, relevant: candidateCount, pagesAttempted, readable: readableCount, used: sources.length, independentDomains: domains.length },
    sources: sources.slice(0, 8), warnings
  };
}

const BN = ['০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯'];
const bn = n => String(n).replace(/\d/g, d => BN[d]);

export function formatReportText(r, { showSources = true } = {}) {
  if (!r) return '';
  const icon = r.level === 'cross_checked' ? '✅' : (r.level === 'single_source' ? '⚠️' : '❌');
  const lines = ['🔎 সার্চ রিপোর্ট', icon + ' ' + r.label,
    'সার্চ ইঞ্জিন: ' + (r.providers.map(p => p.name + (p.ok ? ' ✓' : ' ✗')).join(', ') || 'নেই'),
    'পড়া মূল পৃষ্ঠা: ' + bn(r.counts.used) + ' • স্বাধীন ডোমেইন: ' + bn(r.counts.independentDomains)];
  if (showSources && r.sources.length) {
    lines.push('উৎস:');
    r.sources.forEach((s, i) => {
      lines.push(bn(i + 1) + '. ' + s.title + ' — ' + s.domain + (s.publishedAt ? ' (' + s.publishedAt + ')' : ' (তারিখ অজানা)'));
      lines.push('   ' + s.url);
    });
  }
  r.warnings.forEach(w => lines.push('• ' + w));
  return lines.join('\n');
}
