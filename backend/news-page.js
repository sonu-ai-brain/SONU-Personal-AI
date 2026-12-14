import dns from 'node:dns/promises';
import https from 'node:https';
import net from 'node:net';
import { getDocument } from 'pdfjs-dist/legacy/build/pdf.mjs';

function cleanSearchText(value) {
  return String(value || '').replace(/<!--[\s\S]*?-->/g, ' ')
    .replace(/<script\b[\s\S]*?<\/script>/gi, ' ').replace(/<style\b[\s\S]*?<\/style>/gi, ' ')
    .replace(/<[^>]*>/g, ' ').replace(/&nbsp;|&#160;/gi, ' ')
    .replace(/&amp;/gi, '&').replace(/&quot;|&#34;/gi, '"')
    .replace(/&#39;|&apos;/gi, "'").replace(/&lt;/gi, '<').replace(/&gt;/gi, '>')
    .replace(/&#(\d+);/g, (_, n) => String.fromCodePoint(Number(n)))
    .replace(/&#x([0-9a-f]+);/gi, (_, n) => String.fromCodePoint(parseInt(n, 16)))
    .replace(/\s+/g, ' ').trim();
}

function isPublicIPv4(address) {
  const p = address.split('.').map(Number);
  if (p.length !== 4 || p.some(n => !Number.isInteger(n) || n < 0 || n > 255)) return false;
  const [a,b,c] = p;
  if (a === 0 || a === 10 || a === 127 || a >= 224) return false;
  if (a === 100 && b >= 64 && b <= 127) return false;
  if (a === 169 && b === 254) return false;
  if (a === 172 && b >= 16 && b <= 31) return false;
  if (a === 192 && b === 168) return false;
  if (a === 192 && b === 0) return false;
  if (a === 192 && b === 88 && c === 99) return false;
  if (a === 198 && (b === 18 || b === 19 || b === 51)) return false;
  if (a === 203 && b === 0) return false;
  return true;
}

export function isPublicAddress(address) {
  const family = net.isIP(address);
  if (family === 4) return isPublicIPv4(address);
  if (family === 6) {
    const normalized = address.toLowerCase();
    const first = parseInt(normalized.split(':')[0] || '0', 16);
    if (!(first >= 0x2000 && first <= 0x3fff)) return false;
    if (normalized.startsWith('2001:db8:') || normalized.startsWith('2001:10:') ||
        normalized.startsWith('2001:0:') || normalized.startsWith('2002:')) return false;
    return true;
  }
  return false;
}

export async function validatePublicWebUrl(rawUrl, lookup = dns.lookup) {
  let url;
  try { url = new URL(rawUrl); } catch (_) { throw new Error('অবৈধ URL'); }
  if (url.protocol !== 'https:' || url.username || url.password || (url.port && url.port !== '443')) {
    throw new Error('শুধু নিরাপদ HTTPS ওয়েব ঠিকানা গ্রহণযোগ্য।');
  }
  const host = url.hostname.toLowerCase().replace(/\.$/, '');
  if (!host || host === 'localhost' || host.endsWith('.localhost') ||
      host.endsWith('.local') || host.endsWith('.internal') || net.isIP(host)) {
    throw new Error('স্থানীয় বা IP-ভিত্তিক ঠিকানা গ্রহণযোগ্য নয়।');
  }
  const addresses = await lookup(host, { all: true, verbatim: true });
  if (!addresses.length || addresses.some(item => !isPublicAddress(item.address))) {
    throw new Error('ওয়েব ঠিকানাটি পাবলিক সার্ভারে নির্দেশ করছে না।');
  }
  return { url, address: addresses[0].address };
}

export function isLikelyNewsArticleUrl(rawUrl) {
  try {
    const url = new URL(rawUrl);
    if (url.protocol !== 'https:') return false;
    const path = decodeURIComponent(url.pathname || '/').toLowerCase();
    const segments = path.split('/').filter(Boolean);
    if (!segments.length || /\/(section|sections|category|categories|tag|tags|topic|topics|author|authors|search|latest|page)\//i.test(path)) return false;
    if (/[?&](page|paged|category|tag)=/i.test(url.search)) return false;
    const last = segments[segments.length - 1];
    if (/^(technology|technology-news|tech|tech-news|news|latest|trending|gadgets|business|world|india|index|home|category|section|page)$/i.test(last)) return false;
    return segments.length >= 2 && (last.length >= 8 || /\d{4}/.test(path) || /\.html?$/.test(last));
  } catch (_) { return false; }
}

export function extractPageEvidence(html) {
  const metaValues = [];
  const metaPattern = /<meta\b[^>]*(?:property|name)\s*=\s*["']([^"']+)["'][^>]*content\s*=\s*["']([^"']+)["'][^>]*>/gi;
  for (const m of html.matchAll(metaPattern)) metaValues.push([m[1].toLowerCase(), m[2]]);
  const reverseMeta = /<meta\b[^>]*content\s*=\s*["']([^"']+)["'][^>]*(?:property|name)\s*=\s*["']([^"']+)["'][^>]*>/gi;
  for (const m of html.matchAll(reverseMeta)) metaValues.push([m[2].toLowerCase(), m[1]]);

  const jsonLdNodes = [];
  for (const script of html.matchAll(/<script\b[^>]*type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi)) {
    try {
      const parsed = JSON.parse(script[1].replace(/^\s*<!--|-->\s*$/g, '').trim());
      const visit = value => {
        if (Array.isArray(value)) return value.forEach(visit);
        if (!value || typeof value !== 'object') return;
        jsonLdNodes.push(value);
        if (value['@graph']) visit(value['@graph']);
        if (value.mainEntity) visit(value.mainEntity);
      };
      visit(parsed);
    } catch (_) {}
  }
  const articleNode = jsonLdNodes.find(node => {
    const types = Array.isArray(node['@type']) ? node['@type'] : [node['@type'] || ''];
    return types.some(type => /NewsArticle|Article|Report|BlogPosting/i.test(String(type)));
  });
  const articleTypes = articleNode
    ? (Array.isArray(articleNode['@type']) ? articleNode['@type'] : [articleNode['@type']]).join(',')
    : '';
  const ogType = metaValues.find(([name]) => name === 'og:type')?.[1] || '';
  const articlePublishedMeta = metaValues.some(([name]) => name === 'article:published_time');
  let publishedAt = '';
  const dateKeys = ['article:published_time','datepublished','date','pubdate','publishdate','parsely-pub-date','dc.date','dc.date.issued'];
  const dateCandidates = [
    ...dateKeys.map(key => metaValues.find(([name]) => name === key)?.[1] || ''),
    articleNode?.datePublished || '',
    articleNode?.dateCreated || ''
  ];
  const timeDate = html.match(/<time\b[^>]*datetime=["']([^"']+)["']/i)?.[1] || '';
  dateCandidates.push(timeDate);
  for (const candidate of dateCandidates) {
    if (candidate && !Number.isNaN(Date.parse(candidate))) {
      publishedAt = new Date(candidate).toISOString();
      break;
    }
  }
  const titleMatch = html.match(/<title\b[^>]*>([\s\S]*?)<\/title>/i);
  const title = titleMatch ? cleanSearchText(titleMatch[1]) : '';
  const description = metaValues.find(([name]) => ['description','og:description','twitter:description'].includes(name))?.[1] || '';
  const canonicalMatch = html.match(/<link\b[^>]*rel=["'][^"']*canonical[^"']*["'][^>]*href=["']([^"']+)["'][^>]*>/i);
  const canonicalReverse = html.match(/<link\b[^>]*href=["']([^"']+)["'][^>]*rel=["'][^"']*canonical[^"']*["'][^>]*>/i);
  const canonicalUrl = canonicalMatch?.[1] || canonicalReverse?.[1] || '';
  const hasArticleElement = /<article\b/i.test(html);
  const isArticle = /article|newsarticle|blogposting|report/i.test(String(ogType) + ' ' + articleTypes) ||
    articlePublishedMeta || !!articleNode || (hasArticleElement && !!publishedAt);
  const mainMatch = html.match(/<(?:article|main)\b[^>]*>([\s\S]*?)<\/(?:article|main)>/i);
  let content = mainMatch ? mainMatch[1] : html;
  content = content.replace(/<(script|style|noscript|svg|nav|footer|header|aside|form|button|iframe)\b[\s\S]*?<\/\1>/gi, ' ')
    .replace(/<(script|style|noscript|svg|nav|footer|header|aside|form|button|iframe)\b[^>]*\/?>/gi, ' ');
  return {
    pageTitle: title, publishedAt, isArticle,
    articleType: String(ogType || articleTypes || '').slice(0, 120),
    canonicalUrl: cleanSearchText(canonicalUrl).slice(0, 1000),
    description: cleanSearchText(description).slice(0, 500),
    text: cleanSearchText(content).slice(0, 9000)
  };
}


function parseExplicitPdfPublicationDate(text) {
  const month = '(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)';
  const datePattern = '(?:\\d{4}-\\d{1,2}-\\d{1,2}|\\d{1,2}[./ -]\\d{1,2}[./ -]\\d{2,4}|\\d{1,2}\\s+' + month + '\\s+\\d{4}|' + month + '\\s+\\d{1,2},?\\s+\\d{4})';
  const match = String(text || '').slice(0, 5000).match(new RegExp(
    '(?:published(?:\\s+on|\\s+date)?|publication\\s+date|date\\s+of\\s+publication|dated|প্রকাশের\\s+তারিখ|প্রকাশিত)\\s*[:：–-]?\\s*(' + datePattern + ')',
    'i'
  ));
  if (!match) return '';
  const timestamp = Date.parse(match[1]);
  return Number.isNaN(timestamp) ? '' : new Date(timestamp).toISOString();
}

export async function extractPdfEvidence(input, options = {}) {
  const bytes = Buffer.isBuffer(input) ? input : Buffer.from(input || '');
  if (!bytes.length || bytes.length > (options.maxBytes || 1500000)) {
    throw new Error('PDF ফাইল খালি অথবা নির্ধারিত আকারের চেয়ে বড়।');
  }
  const loadPdf = options.getDocument || getDocument;
  const loadingTask = loadPdf({
    data: new Uint8Array(bytes), useSystemFonts: true,
    isEvalSupported: false, disableFontFace: true, verbosity: 0
  });
  try {
    const pdf = await loadingTask.promise;
    const pageLimit = Math.min(Number(pdf.numPages) || 0, options.maxPages || 8);
    if (!pageLimit) throw new Error('PDF-এ পাঠযোগ্য পৃষ্ঠা নেই।');
    const pageTexts = [];
    for (let pageNumber = 1; pageNumber <= pageLimit; pageNumber++) {
      const page = await pdf.getPage(pageNumber);
      const content = await page.getTextContent({ includeMarkedContent: false });
      pageTexts.push((content.items || []).map(item => item.str || '').join(' '));
      page.cleanup?.();
    }
    const text = cleanSearchText(pageTexts.join(' ')).slice(0, 9000);
    const metadata = await pdf.getMetadata().catch(() => null);
    const metadataTitle = cleanSearchText(metadata?.info?.Title || '');
    const firstLine = text.split(/(?<=[.!?])\s+/).find(line => line.trim().length >= 8) || '';
    const pageTitle = (metadataTitle || firstLine).slice(0, 300);
    // PDF creation/modification metadata is deliberately NOT publication date evidence.
    const publishedAt = parseExplicitPdfPublicationDate(text);
    return {
      pageTitle, publishedAt, pdfPublisherDateExplicit: !!publishedAt,
      isArticle: !!(pageTitle && publishedAt && text.length > 100),
      articleType: publishedAt ? 'PDF publisher document with explicit publication date' : 'PDF document',
      canonicalUrl: '', description: 'প্রকাশকের PDF থেকে সীমিত সংখ্যক পৃষ্ঠার লেখা উদ্ধার করা হয়েছে।',
      text, sourceFormat: 'pdf', pdfPagesRead: pageLimit, pdfPageCount: Number(pdf.numPages) || pageLimit
    };
  } finally {
    try { await loadingTask.destroy?.(); } catch (_) {}
  }
}

function requestPinnedHttps(url, address, timeoutMs, maxBytes) {
  return new Promise((resolve, reject) => {
    const lookup = (_hostname, options, callback) => {
      const family = net.isIP(address);
      if (options?.all) callback(null, [{ address, family }]);
      else callback(null, address, family);
    };
    const request = https.request({
      protocol: 'https:', hostname: url.hostname, port: 443,
      path: url.pathname + url.search, method: 'GET', servername: url.hostname,
      lookup,
      headers: {
        Host: url.host,
        'User-Agent': 'Mozilla/5.0 (compatible; SONUAssistant/1.0)',
        Accept: 'text/html,application/xhtml+xml'
      }
    }, response => {
      const chunks = [];
      let total = 0;
      const declared = Number(response.headers['content-length'] || 0);
      if (declared > maxBytes) {
        response.destroy();
        request.destroy(new Error('ওয়েবপেজ নির্ধারিত আকারের চেয়ে বড়।'));
        return;
      }
      response.on('data', chunk => {
        total += chunk.length;
        if (total > maxBytes) {
          response.destroy();
          request.destroy(new Error('ওয়েবপেজ নির্ধারিত আকারের চেয়ে বড়।'));
          return;
        }
        chunks.push(chunk);
      });
      response.on('end', () => resolve({
        status: response.statusCode || 0,
        headers: response.headers,
        body: Buffer.concat(chunks)
      }));
      response.on('error', reject);
    });
    request.setTimeout(timeoutMs, () => request.destroy(new Error('ওয়েবপেজ পড়ার সময়সীমা শেষ।')));
    request.on('error', reject);
    request.end();
  });
}

export async function fetchOriginalPage(rawUrl, options = {}) {
  const lookup = options.lookup || dns.lookup;
  const requestPage = options.requestPage || requestPinnedHttps;
  const timeoutMs = options.timeoutMs || 12000;
  const maxBytes = options.maxBytes || 1500000;
  let current = rawUrl;
  for (let hop = 0; hop <= 3; hop++) {
    const { url: safeUrl, address } = await validatePublicWebUrl(current, lookup);
    const response = await requestPage(safeUrl, address, timeoutMs, maxBytes);
    if ([301,302,303,307,308].includes(response.status)) {
      const location = response.headers?.location;
      if (!location || hop === 3) throw new Error('ওয়েবপেজের redirect সীমা অতিক্রম করেছে।');
      current = new URL(location, safeUrl).href;
      continue;
    }
    if (response.status < 200 || response.status >= 300) {
      const error = new Error('মূল পৃষ্ঠা HTTP ' + response.status);
      error.status = response.status;
      error.responseHeaders = response.headers || {};
      error.url = safeUrl.href;
      throw error;
    }
    const contentType = String(response.headers?.['content-type'] || '').toLowerCase();
    const body = Buffer.isBuffer(response.body) ? response.body : Buffer.from(String(response.body || ''), 'utf8');
    if (/application\\/pdf/i.test(contentType) || (/application\\/octet-stream/i.test(contentType) && /\\.pdf$/i.test(safeUrl.pathname))) {
      return { finalUrl: safeUrl.href, ...(await extractPdfEvidence(body, { maxBytes })) };
    }
    if (!/text\\/html|application\\/xhtml\\+xml/i.test(contentType)) {
      throw new Error('লিংকটি সমর্থিত HTML বা PDF প্রকাশনা নয়।');
    }
    return { finalUrl: safeUrl.href, ...extractPageEvidence(body.toString('utf8')) };
  }
  throw new Error('মূল পৃষ্ঠা খোলা যায়নি।');
}

export function newsArticleEligibility(page, prompt = '', options = {}) {
  const now = options.now ?? Date.now();
  if (!page.read && page.read !== undefined) return { ok: false, reason: 'মূল পৃষ্ঠা পড়া যায়নি।' };
  if (page.extractionMethod && page.extractionMethod !== 'direct' &&
      !(page.extractionMethod === 'reader_proxy' && page.readerPublishedAtExplicit === true) &&
      !(page.extractionMethod === 'publisher_amp' && page.publisherAlternateVerified === true) &&
      !(page.extractionMethod === 'pdf_text' && page.pdfPublisherDateExplicit === true)) {
    return { ok: false, reason: 'প্রকাশকের মূল পৃষ্ঠা, যাচাইকৃত AMP বিকল্প, অথবা PDF-এর স্পষ্ট প্রকাশ-তারিখ যাচাই হয়নি।' };
  }
  if (!page.isArticle) return { ok: false, reason: 'পৃষ্ঠা Article/NewsArticle হিসেবে শনাক্ত হয়নি।' };
  if (!page.publishedAt || Number.isNaN(Date.parse(page.publishedAt))) {
    return { ok: false, reason: 'প্রকাশকের পৃষ্ঠায় যাচাইযোগ্য প্রকাশের তারিখ পাওয়া যায়নি।' };
  }
  const published = Date.parse(page.publishedAt);
  const age = now - published;
  const requestText = String(prompt || '');
  const asksToday = /\btoday\b/i.test(requestText) || /আজ(?:কে|কের)?/i.test(requestText);
  const explicitDays = requestText.match(/(?:গত|শেষের?|পূর্ববর্তী)\s*(\d{1,2}|[০-৯]{1,2})\s*দিন|(?:last|past|previous)\s*(\d{1,2})\s*days?/i);
  const bengaliDigits = value => String(value).replace(/[০-৯]/g, digit => '০১২৩৪৫৬৭৮৯'.indexOf(digit));
  const requestedDays = explicitDays
    ? Number(bengaliDigits(explicitDays[1] || explicitDays[2]))
    : (/গত\s*সপ্তাহ|last\s+week/i.test(requestText) ? 7 : 14);
  const boundedDays = Number.isInteger(requestedDays) && requestedDays >= 1 && requestedDays <= 90
    ? requestedDays : 14;
  const maxAge = asksToday ? 36 * 60 * 60 * 1000 : boundedDays * 24 * 60 * 60 * 1000;
  if (age < -24 * 60 * 60 * 1000) return { ok: false, reason: 'প্রকাশের তারিখ ভবিষ্যতের; তারিখ যাচাই ব্যর্থ।' };
  if (age > maxAge) return { ok: false, reason: 'প্রকাশের তারিখ নির্ধারিত সাম্প্রতিকতার সীমার বাইরে।' };
  return { ok: true, reason: 'মূল Article পৃষ্ঠা ও প্রকাশের তারিখ যাচাই হয়েছে।' };
}
