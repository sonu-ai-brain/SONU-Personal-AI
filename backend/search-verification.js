import { normalizePublisherDomain } from './news-verification.js';
const KNOWLEDGE_CONTEXT = /knowledge\s*base|জ্ঞানভান্ডার|জ্ঞানভাণ্ডার|আমার\s+(?:সংরক্ষিত\s+)?(?:ফাইল|নথি|বই)|নিজস্ব\s+(?:ফাইল|নথি|বই)/i;
const NO_SEARCH = /(?:সার্চ|search).{0,35}(?:করবে না|করো না|করবেন না|করতে হবে না|নয়|নয়)|(?:don't|do not|no)\s+(?:live\s+|web\s+|online\s+)?search/i;
export function isGeneralWebSearchIntent(prompt) {
 const text=String(prompt||'').trim();
 if(!text||KNOWLEDGE_CONTEXT.test(text)||NO_SEARCH.test(text)) return false;
 const bn=/(?:গান|গানটি|গানটিতে|সঙ্গীত|সিনেমা|ছবি|চলচ্চিত্র).{0,90}(?:কে.{0,35}(?:কণ্ঠ|কন্ঠ|গেয়েছেন|গেয়েছেন|গায়ক|গায়ক|কণ্ঠশিল্পী|অভিনয়|অভিনয়|পরিচালনা|লিখেছেন)|(?:গায়ক|গায়ক|কণ্ঠশিল্পী|কণ্ঠ দিয়েছেন|কন্ঠ দিয়েছেন|কন্ঠ দিয়েছেন))|(?:কে|কার).{0,45}(?:গেয়েছেন|গেয়েছেন|গেয়েছে|গেয়েছে|কণ্ঠ দিয়েছেন|কন্ঠ দিয়েছেন|কণ্ঠ দিয়েছেন|কন্ঠ দিয়েছেন|লিখেছেন|পরিচালনা করেছেন|অভিনয় করেছেন|অভিনয় করেছেন|অভিনেতা|অভিনেত্রী|গায়ক|গায়ক|কণ্ঠশিল্পী)/i.test(text);
 const en=/\bwho\s+(?:sang|sings|is the singer|performed|wrote|directed|starred|invented|founded|discovered)|\bwho is the (?:author|writer|director|singer|actor|actress)|\bwhen (?:was|did)|\bwhere (?:was|is|did)|\bwhich (?:film|movie|song|book|country|person)/i.test(text);
 return bn||en;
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
