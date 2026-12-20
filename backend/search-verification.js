import { normalizePublisherDomain } from './news-verification.js';
import { isKnowledgeFileReadIntent } from './knowledge.js';
const KNOWLEDGE_CONTEXT = /knowledge\s*base|জ্ঞানভান্ডার|জ্ঞানভাণ্ডার|আমার\s+(?:সংরক্ষিত\s+)?(?:ফাইল|নথি|বই)|নিজস্ব\s+(?:ফাইল|নথি|বই)/i;
const NO_SEARCH = /(?:সার্চ|search).{0,35}(?:করবে না|করো না|করবেন না|করতে হবে না|নয়|নয়)|(?:don't|do not|no)\s+(?:live\s+|web\s+|online\s+)?search/i;
const ASSISTANT_CHAT = /^(?:তুমি|আপনি)\s+(?:কে|কি|কী|কেমন|বাংলা বলতে পারো|আমাকে চিনতে পারো)|^(?:hello|hi|hey)\b/i;
const QUESTION = /(?:\?|？)|(?:^|\s)(?:কে|কার|কী|কি|কখন|কোথায়|কোথায়|কেন|কত|কোন|কিভাবে|কীভাবে|what|who|when|where|why|how|which)\b/i;
const CREATIVE_REQUEST = /(?:লিখে দাও|লিখে দিন|তৈরি করো|তৈরি করে দাও|বানিয়ে দাও|বানিয়ে দাও|কল্পনা কর|গল্প বল|write me|create a|make me)\b/i;
export function isGeneralWebSearchIntent(prompt) {
 const text=String(prompt||'').trim();
 if(!text||KNOWLEDGE_CONTEXT.test(text)||NO_SEARCH.test(text)||ASSISTANT_CHAT.test(text)) return false;
 if(CREATIVE_REQUEST.test(text)) return false;
 // Ordinary factual questions use SONU's configured AI. Search only when the
 // user explicitly asks for online research or the answer must be current.
 const explicitSearch = /ওয়েবে\s*(?:সার্চ|খুঁজে)|ওয়েবে\s*(?:সার্চ|খুঁজে)|ইন্টারনেটে\s*(?:সার্চ|খুঁজে)|লাইভ\s*সার্চ|সার্চ\s*করে\s*(?:দাও|দিন|দেখ)|অনলাইনে\s*(?:খুঁজে|সার্চ)|search\s+(?:the\s+)?web|search\s+online|look\s+up\s+online|on\s+the\s+internet/i.test(text);
 // A named-file read must not be converted into a live search merely because
 // the wording contains "latest/current"; explicit online-search requests remain valid.
 if (isKnowledgeFileReadIntent(text) && !explicitSearch) return false;
 const freshness = /সাম্প্রতিক|সর্বশেষ|আজকের|আজকে|এখনকার|বর্তমান|বর্তমানে|এই মুহূর্তে|লাইভ|খবর|সংবাদ|নতুন আপডেট|আবহাওয়া|আবহাওয়া|weather|forecast|latest|recent|current|today|tonight|breaking news|live update|right now|this week|this month/i.test(text);
 return explicitSearch || freshness;
}
// Local mode searches factual questions by default while keeping chat, creative
// requests, explicit no-search instructions and Knowledge Base reads offline.
const LOCAL_NO_SEARCH = /(?:সার্চ|search).{0,35}(?:করবে না|করো না|করবেন না|করতে হবে না|নয়|নয়)|(?:don't|do not|no)\s+(?:live\s+|web\s+|online\s+)?search/i;
const LOCAL_CHAT = /^(?:তুমি|আপনি)\s+(?:কে|কি|কী|কেমন|বাংলা বলতে পারো|আমাকে চিনতে পারো)|^(?:হ্যালো|নমস্কার|সালাম|hello|hi|hey)\b/i;
// JavaScript's \b does not work after Bengali letters/vowel signs, so Bengali greetings use an explicit lookahead.
const LOCAL_BN_GREETING = /^\s*(?:হ্যালো|হ্যাল্লো|হেলো|হাই|নমস্কার|সালাম|আদাব|সুপ্রভাত|শুভ\s*(?:সকাল|সন্ধ্যা|রাত্রি))(?:[\s,!?.।]+(?:সোনু|কেমন\s*আছ(?:ো|েন)))*[\s,!?.।]*$/iu;
const LOCAL_CREATIVE = /(?:লিখে\s*(?:দাও|দিন)|তৈরি\s*(?:করো|করে\s*দাও|করে\s*দিন)|বানিয়ে\s*দাও|বানিয়ে\s*দাও|কল্পনা\s*কর|গল্প\s*বল|\bwrite me\b|\bcreate a\b|\bmake me\b)/i;
const LOCAL_KNOWLEDGE = /knowledge\s*base|জ্ঞানভান্ডার|জ্ঞানভাণ্ডার|আমার\s+(?:সংরক্ষিত\s+)?(?:ফাইল|নথি|বই)|নিজস্ব\s+(?:ফাইল|নথি|বই)/i;
const LOCAL_EXPLICIT_SEARCH = /ওয়েবে\s*(?:সার্চ|খুঁজে)|ওয়েবে\s*(?:সার্চ|খুঁজে)|ইন্টারনেটে\s*(?:সার্চ|খুঁজে)|লাইভ\s*সার্চ|সার্চ\s*করে\s*(?:দাও|দিন|দেখ)|অনলাইনে\s*(?:খুঁজে|সার্চ)|search\s+(?:the\s+)?web|search\s+online|look\s+up\s+online|on\s+the\s+internet/i;
export function isLocalWebSearchEligible(prompt) {
  const text = String(prompt || '').trim();
  if (!text || LOCAL_NO_SEARCH.test(text) || (LOCAL_CHAT.test(text)||LOCAL_BN_GREETING.test(text)) || LOCAL_CREATIVE.test(text)) return false;
  const explicitSearch = LOCAL_EXPLICIT_SEARCH.test(text);
  if (isKnowledgeFileReadIntent(text) && !explicitSearch) return false;
  if (LOCAL_KNOWLEDGE.test(text) && !explicitSearch) return false;
  return true;
}

export function shouldExposeSearchSources(prompt) {
 return /উৎস|সূত্র|সোর্স|রেফারেন্স|তথ্যসূত্র|লিংক|লিঙ্ক|ওয়েবসাইট|ওয়েবসাইট|কোথা থেকে|সার্চের বিবরণ|কীভাবে সার্চ|source|citation|reference|\burls?\b|\blinks?\b|where did you find/i.test(String(prompt||''));
}
function tokens(v){return new Set((String(v||'').toLowerCase().match(/[a-z0-9]{3,}|[\u0980-\u09ff]{3,}/g)||[]));}
function similarity(a,b){if(a.size<30||b.size<30)return 0;let n=0;for(const t of a)if(b.has(t))n++;return n/(a.size+b.size-n);}
export function selectIndependentSearchPages(pages){
 const selected=[],domains=new Set();
 for(const p of Array.isArray(pages)?pages:[]){
  if(!p?.read||String(p.text||'').trim().length<=100)continue;
  const domain=normalizePublisherDomain(p.domain||p.finalUrl||p.url);
  if(!domain||domains.has(domain))continue;
  const set=tokens(p.text);
  if(selected.some(x=>similarity(set,tokens(x.text))>=0.92))continue;
  selected.push({...p,publisherDomain:domain,sourceIndependence:'independent_publisher'});domains.add(domain);
 }
 return selected;
}
export function buildGeneralSearchAudit(pages,prompt=''){
 const readable=(Array.isArray(pages)?pages:[]).filter(p=>p?.read&&String(p.text||'').trim().length>100);
 const independent=selectIndependentSearchPages(readable),urls=new Set(independent.map(p=>p.finalUrl||p.url));
 return {sourceDisclosureRequested:shouldExposeSearchSources(prompt),readablePageCount:readable.length,independentPublisherCount:independent.length,independentPublisherDomains:independent.map(p=>p.publisherDomain),sources:readable.map(p=>({title:String(p.pageTitle||p.title||'').slice(0,180),domain:normalizePublisherDomain(p.domain||p.finalUrl||p.url),url:String(p.finalUrl||p.url||'').slice(0,500),providers:Array.isArray(p.providers)?p.providers:[],publishedAt:p.publishedAt||null,independentPublisher:urls.has(p.finalUrl||p.url)}))};
}

export function suppressUnrequestedSourceDisclosure(answer, prompt = '') {
  const text = String(answer || '');
  if (shouldExposeSearchSources(prompt)) return text;
  return text
    .replace(/^\s*(?:#{1,4}\s*)?(?:sources?|references?|citations?|তথ্যসূত্র|সূত্র|সোর্স|উৎস)\s*:?\s*[\s\S]*$/gim, '')
    .replace(/\bhttps?:\/\/[^\s<>()\]]+/gi, '')
    .replace(/\s{2,}/g, ' ')
    .trim();
}
