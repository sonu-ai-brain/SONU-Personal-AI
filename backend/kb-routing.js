// SONU Knowledge Base: text extraction, chunking, retrieval and intent routing.
// Pure helpers live here so they can be unit-tested without network or database.

export const KB_MAX_FILE_BYTES = 8 * 1024 * 1024;
export const KB_MAX_TEXT_CHARS = 2_000_000;
export const KB_CHUNK_SIZE = 1200;
export const KB_CHUNK_OVERLAP = 150;
export const KB_SUPPORTED = ['pdf', 'docx', 'txt', 'html', 'htm', 'md', 'markdown'];

export function fileExtension(name) {
  const m = String(name || '').toLowerCase().match(/\.([a-z0-9]+)$/);
  return m ? m[1] : '';
}

export function stripHtml(html) {
  return String(html || '')
    .replace(/<(script|style|noscript)[\s\S]*?<\/\1>/gi, ' ')
    .replace(/<!--[\s\S]*?-->/g, ' ')
    .replace(/<\/(p|div|h[1-6]|li|tr|br|section|article)>/gi, '\n')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&nbsp;/gi, ' ').replace(/&amp;/gi, '&').replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>').replace(/&quot;/gi, '"').replace(/&#39;/gi, "'")
    .replace(/[ \t\f\v]+/g, ' ')
    .replace(/\n\s*\n+/g, '\n\n')
    .trim();
}

export function normalizeText(text) {
  return String(text || '').replace(/\r\n?/g, '\n').replace(/\u0000/g, '').replace(/[ \t]+\n/g, '\n').trim();
}

export async function extractText(name, buffer) {
  const ext = fileExtension(name);
  if (!KB_SUPPORTED.includes(ext)) throw new Error('এই ফাইলের ধরন সমর্থিত নয়। সমর্থিত: PDF, DOCX, TXT, HTML, Markdown।');
  if (!buffer?.length) throw new Error('ফাইলটি খালি।');
  if (buffer.length > KB_MAX_FILE_BYTES) throw new Error('ফাইল ৮ MB-এর বেশি বড়।');
  let text = '';
  if (ext === 'txt' || ext === 'md' || ext === 'markdown') text = buffer.toString('utf8');
  else if (ext === 'html' || ext === 'htm') text = stripHtml(buffer.toString('utf8'));
  else if (ext === 'docx') {
    const mammoth = (await import('mammoth')).default;
    text = (await mammoth.extractRawText({ buffer })).value;
  } else if (ext === 'pdf') {
    const pdfParse = (await import('pdf-parse/lib/pdf-parse.js')).default;
    text = (await pdfParse(buffer)).text;
  }
  text = normalizeText(text);
  if (!text) throw new Error('ফাইল থেকে পাঠযোগ্য লেখা পাওয়া যায়নি (স্ক্যান করা ছবি-ভিত্তিক PDF হতে পারে)।');
  return text.slice(0, KB_MAX_TEXT_CHARS);
}

// Split on paragraph/sentence boundaries where possible; every character is kept.
export function chunkText(text, size = KB_CHUNK_SIZE, overlap = KB_CHUNK_OVERLAP) {
  const src = normalizeText(text);
  const chunks = [];
  let start = 0;
  while (start < src.length) {
    let end = Math.min(start + size, src.length);
    if (end < src.length) {
      const window = src.slice(start + Math.floor(size * 0.6), end);
      const cut = Math.max(window.lastIndexOf('\n\n'), window.lastIndexOf('\n'), window.lastIndexOf('।'), window.lastIndexOf('. '));
      if (cut > 0) end = start + Math.floor(size * 0.6) + cut + 1;
    }
    const piece = src.slice(start, end).trim();
    if (piece) chunks.push(piece);
    if (end >= src.length) break;
    start = Math.max(end - overlap, start + 1);
  }
  return chunks;
}

export function tokenize(value) {
  return (String(value || '').toLowerCase().match(/[\p{L}\p{M}\p{N}]+/gu) || []).filter(t => t.length > 1);
}

const STOP = new Set(['কী', 'কি', 'কে', 'কোন', 'এই', 'এর', 'ও', 'আমার', 'আমাকে', 'বলো', 'বলুন', 'দাও', 'কর', 'করো', 'থেকে', 'মধ্যে', 'ফাইল', 'ফাইলে', 'ডকুমেন্ট', 'নথি', 'knowledge', 'base', 'the', 'is', 'of', 'and', 'what', 'in', 'from', 'my', 'file', 'document']);

function sameWord(a, b) {
  if (a === b) return 1;
  const n = Math.min(a.length, b.length);
  if (n >= 3 && (a.startsWith(b.slice(0, Math.max(3, n - 2))) || b.startsWith(a.slice(0, Math.max(3, n - 2))))) return 0.5;
  return 0;
}

// BM25-style scoring with light prefix matching for Bengali suffixes.
export function scoreChunks(chunks, query, limit = 12) {
  const q = [...new Set(tokenize(query).filter(t => !STOP.has(t)))];
  if (!q.length || !chunks.length) return [];
  const docs = chunks.map(c => tokenize(c.content));
  const avg = docs.reduce((s, d) => s + d.length, 0) / docs.length || 1;
  const df = q.map(t => docs.reduce((n, d) => n + (d.some(w => sameWord(w, t) > 0) ? 1 : 0), 0));
  const scored = chunks.map((chunk, i) => {
    const d = docs[i];
    let score = 0;
    q.forEach((t, k) => {
      let tf = 0;
      for (const w of d) tf += sameWord(w, t);
      if (!tf) return;
      const idf = Math.log(1 + (docs.length - df[k] + 0.5) / (df[k] + 0.5));
      score += idf * ((tf * 2.2) / (tf + 1.2 * (0.25 + 0.75 * (d.length / avg))));
    });
    return { chunk, score };
  }).filter(x => x.score > 0);
  scored.sort((a, b) => b.score - a.score);
  return scored.slice(0, limit).map(x => ({ ...x.chunk, score: Number(x.score.toFixed(3)) }));
}

// User explicitly asks for the live web / Google / browser: NOT a KB-only question.
export function wantsWebSearch(prompt) {
  return /(ওয়েবে|ওয়েব\s*সার্চ|ইন্টারনেটে|অনলাইনে|গুগলে|গুগল\s*সার্চ|ব্রাউজারে|google|browser|web\s*search|search\s*the\s*web|search\s*online|verify\s*(this\s*)?(on|with)\s*(the\s*)?web)/i.test(prompt || '');
}

export function isKbInventoryQuestion(prompt) {
  return /((কী\s*কী|কি\s*কি|কতগুলো|তালিকা|list|inventory|সব).{0,30}(ফাইল|নথি|ডকুমেন্ট|files|documents))|((ফাইল|নথি|ডকুমেন্ট).{0,20}(তালিকা|কী\s*কী|কি\s*কি|আছে))/i.test(prompt || '');
}

export function mentionsKnowledgeBase(prompt) {
  return /(নলেজ\s*বেস|নলেজবেস|knowledge\s*base|জ্ঞান\s*ভান্ডার|\bKB\b|আপলোড\s*(করা|কৃত)|সংরক্ষিত\s*(ফাইল|নথি|ডকুমেন্ট)|আমার\s*(ফাইল|নথি|ডকুমেন্ট)|ফাইলে\s*(কী|কি|লেখা)|ডকুমেন্টে\s*(কী|কি|লেখা)|\.(pdf|docx|txt|md|html)\b)/i.test(prompt || '');
}

export function findMentionedFiles(prompt, files) {
  const p = String(prompt || '').toLowerCase();
  return files.filter(f => {
    const full = String(f.name || '').toLowerCase();
    const base = full.replace(/\.[a-z0-9]+$/, '');
    return (full && p.includes(full)) || (base.length >= 3 && p.includes(base));
  });
}

export function decideKbRoute(prompt, files) {
  const web = wantsWebSearch(prompt);
  const mentioned = findMentionedFiles(prompt, files);
  const kbIntent = mentionsKnowledgeBase(prompt) || mentioned.length > 0 || isKbInventoryQuestion(prompt);
  return { useKb: kbIntent && !web, web, kbIntent, mentioned, inventory: isKbInventoryQuestion(prompt) && !mentioned.length };
}

export function buildKbPrompt(question, hits) {
  const excerpts = hits.map((h, i) => '[' + (i + 1) + '] ফাইল: ' + h.file_name + ' (অংশ ' + (Number(h.chunk_index) + 1) + ')\n' + h.content).join('\n\n---\n\n');
  return [
    'তুমি সোনু। নিচের Knowledge Base অংশগুলো থেকেই কেবল উত্তর দাও।',
    'নিয়ম: (১) শুধু নিচের অংশে যা লেখা আছে তা ব্যবহার করো; নিজের জ্ঞান, অনুমান বা ওয়েব থেকে কিছু যোগ করবে না। (২) উত্তর না থাকলে স্পষ্ট বলো: “আপনার সংরক্ষিত ডকুমেন্টে এর উত্তর পাওয়া যায়নি।” (৩) ব্যবহারকারী Google/Browser সার্চ করতে বলেনি, তাই সার্চের প্রস্তাব বা প্রশ্ন করবে না। (৪) উত্তর সহজ বাংলায়; কোন ফাইল থেকে নেওয়া তা শেষে এক লাইনে বলো।',
    '',
    'প্রশ্ন: ' + question,
    '',
    'Knowledge Base অংশ:',
    excerpts
  ].join('\n');
}

export const KB_NOT_FOUND = 'আপনার সংরক্ষিত ডকুমেন্টে এর উত্তর পাওয়া যায়নি।';
