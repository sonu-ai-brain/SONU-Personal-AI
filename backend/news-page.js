import dns from 'node:dns/promises';
import https from 'node:https';
import net from 'node:net';
import { parseVerifiedPublicationDate } from './news-verification.js';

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
    const verifiedDate = parseVerifiedPublicationDate(candidate);
    if (verifiedDate !== null) {
      publishedAt = new Date(verifiedDate).toISOString();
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
        body: Buffer.concat(chunks).toString('utf8')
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
    if (response.status < 200 || response.status >= 300) throw new Error('মূল পৃষ্ঠা HTTP ' + response.status);
    if (!/text\/html|application\/xhtml\+xml/i.test(response.headers?.['content-type'] || '')) {
      throw new Error('লিংকটি HTML ওয়েবপেজ নয়।');
    }
    return { finalUrl: safeUrl.href, ...extractPageEvidence(response.body || '') };
  }
  throw new Error('মূল পৃষ্ঠা খোলা যায়নি।');
}

export function newsArticleEligibility(page, prompt = '', options = {}) {
  const now = options.now ?? Date.now();
  if (!page.read && page.read !== undefined) return { ok: false, reason: 'মূল পৃষ্ঠা পড়া যায়নি।' };
  if (page.extractionMethod && page.extractionMethod !== 'direct' &&
      !(page.extractionMethod === 'reader_proxy' && page.readerPublishedAtExplicit === true)) {
    return { ok: false, reason: 'সরাসরি পৃষ্ঠা বা স্পষ্ট Reader metadata যাচাই হয়নি।' };
  }
  // Some authoritative research reports and publisher articles omit Article JSON-LD.
  // Accept only a dated, substantial original page at an article-like URL in that case;
  // never promote a category page, search page, video, or undated page to news evidence.
  const articleUrl = String(page.finalUrl || page.url || '');
  let articleLikePath = false;
  try {
    const parsedUrl = new URL(articleUrl);
    const segments = parsedUrl.pathname.split('/').filter(Boolean);
    const last = segments.at(-1) || '';
    articleLikePath = parsedUrl.protocol === 'https:' && segments.length >= 2 &&
      !/^(section|sections|category|categories|tag|tags|topic|topics|author|authors|search|latest|page)$/i.test(segments[0]) &&
      (last.length >= 8 || /\\d{4}/.test(parsedUrl.pathname) || /\\.html?$/i.test(last));
  } catch (_) {}
  const substantialUndeclaredArticle = !page.isArticle && articleLikePath &&
    String(page.text || '').trim().length >= 500;
  if (!page.isArticle && !substantialUndeclaredArticle) {
    return { ok: false, reason: 'পৃষ্ঠা Article/NewsArticle হিসেবে শনাক্ত হয়নি এবং যাচাইযোগ্য বিকল্প আর্টিকেল কাঠামোও নেই।' };
  }
  const verifiedPublishedAt = parseVerifiedPublicationDate(page.publishedAt);
  if (verifiedPublishedAt === null) {
    return { ok: false, reason: 'প্রকাশকের পৃষ্ঠায় যাচাইযোগ্য প্রকাশের তারিখ পাওয়া যায়নি।' };
  }
  const published = verifiedPublishedAt;
  const age = now - published;
  const asksToday = /\btoday\b/i.test(String(prompt)) || /আজ(?:কে|কের)?/i.test(String(prompt));
  const maxAge = asksToday ? 36 * 60 * 60 * 1000 : 14 * 24 * 60 * 60 * 1000;
  if (age < -24 * 60 * 60 * 1000) return { ok: false, reason: 'প্রকাশের তারিখ ভবিষ্যতের; তারিখ যাচাই ব্যর্থ।' };
  if (age > maxAge) return { ok: false, reason: 'প্রকাশের তারিখ নির্ধারিত সাম্প্রতিকতার সীমার বাইরে।' };
  return { ok: true, reason: 'মূল Article পৃষ্ঠা ও প্রকাশের তারিখ যাচাই হয়েছে।' };
}
