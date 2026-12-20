import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import {isGeneralWebSearchIntent,isLocalWebSearchEligible,shouldExposeSearchSources,selectIndependentSearchPages,buildGeneralSearchAudit,suppressUnrequestedSourceDisclosure} from '../search-verification.js';
const longText=s=>(s+' ').repeat(45);
test('ordinary factual questions do not trigger an unrequested web search',()=>{for(const q of ['ভারতের রাজধানী কী?','পৃথিবীর সবচেয়ে বড় মহাসাগর কোনটি?','এ দিল হিন্দুস্থান গানটির গায়ক কে?','Who sang this song?','Who directed this film?'])assert.equal(isGeneralWebSearchIntent(q),false,q);});
test('explicit online research and freshness requests route to web search',()=>{for(const q of ['এই গানটির গায়ক কে? ওয়েবে সার্চ করে দাও','ইন্টারনেটে খুঁজে দেখো','Search the web for the latest official update','আজ আবহাওয়া কেমন?','বর্তমান খবর কী?'])assert.equal(isGeneralWebSearchIntent(q),true,q);});
test('named-file reads do not trigger implicit general web search',()=>{assert.equal(isGeneralWebSearchIntent('00-READ-ME-FIRST.txt ফাইলের সর্বশেষ অংশ কী?'),false);assert.equal(isGeneralWebSearchIntent('notes.pdf-এর বর্তমান তথ্যগুলো ব্যাখ্যা করো'),false);assert.equal(isGeneralWebSearchIntent('00-READ-ME-FIRST.txt ফাইলের তথ্য ওয়েবে সার্চ করে যাচাই করো'),true);});
test('Knowledge Base and explicit no-search prompts remain isolated',()=>{assert.equal(isGeneralWebSearchIntent('আমার Knowledge Base ফাইলে কে গান গেয়েছেন?'),false);assert.equal(isGeneralWebSearchIntent('এই গানটির গায়ক কে? কোনো সার্চ করবে না'),false);assert.equal(isGeneralWebSearchIntent('Who sang this song? Do not search'),false);});
test('ordinary chat and creative requests are not routed to web search',()=>{for(const q of ['তুমি কি বাংলা বলতে পারো?','আমাকে একটি সুন্দর গান লিখে দাও','তুমি কে?'])assert.equal(isGeneralWebSearchIntent(q),false,q);});
test('weather questions are routed for fresh factual lookup',()=>{assert.equal(isGeneralWebSearchIntent('আজ আবহাওয়া কেমন?'),true);});
test('sources remain hidden unless explicitly requested',()=>{assert.equal(shouldExposeSearchSources('এ দিল হিন্দুস্থান গানটির কণ্ঠশিল্পী কে?'),false);assert.equal(shouldExposeSearchSources('উত্তরটির সোর্স ও লিংক দেখাও'),true);assert.equal(shouldExposeSearchSources('তথ্যটি কোথা থেকে পেয়েছ?'),true);});
test('publisher count uses distinct domains and readable pages only',()=>{const pages=[{domain:'www.alpha.com',url:'https://www.alpha.com/song',read:true,text:longText('alpha singer song information')},{domain:'m.alpha.com',url:'https://m.alpha.com/copy',read:true,text:longText('different alpha article text')},{domain:'beta.org',url:'https://beta.org/song',read:true,text:longText('independent beta singer biography')},{domain:'gamma.net',url:'https://gamma.net/unreadable',read:false,text:longText('not readable')}];assert.deepEqual(selectIndependentSearchPages(pages).map(p=>p.publisherDomain),['alpha.com','beta.org']);});
test('near-identical syndicated copies are not independent evidence',()=>{const copied='the singer recorded this song for the original film soundtrack and performed the music with several famous musicians during the summer concert season in a large recording studio in Mumbai India with a producer and orchestra supporting the album release and promotion campaign';assert.equal(selectIndependentSearchPages([{domain:'publisher-one.com',url:'https://publisher-one.com/a',read:true,text:copied},{domain:'publisher-two.net',url:'https://publisher-two.net/b',read:true,text:copied}]).length,1);});
test('audit keeps source evidence internally and respects disclosure intent',()=>{const pages=[{domain:'alpha.com',url:'https://alpha.com/story',title:'Story A',read:true,text:longText('alpha evidence'),providers:['Bing'],publishedAt:'2026-12-15'},{domain:'beta.org',url:'https://beta.org/story',title:'Story B',read:true,text:longText('beta evidence'),providers:['Google']}];const audit=buildGeneralSearchAudit(pages,'এই তথ্যের উৎস দেখাও');assert.equal(audit.sourceDisclosureRequested,true);assert.equal(audit.independentPublisherCount,2);assert.equal(audit.sources[0].url,'https://alpha.com/story');assert.equal(audit.sources[0].publishedAt,'2026-12-15');assert.equal(buildGeneralSearchAudit(pages,'এই গানটির গায়ক কে?').sourceDisclosureRequested,false);});
test('production chat wiring routes general factual prompts and keeps source metadata out of normal chat events',()=>{
 const server=readFileSync(new URL('../server.js',import.meta.url),'utf8');
 assert.match(server,/isGeneralWebSearchIntent\(lastUserPrompt\)/);
 assert.match(server,/const shouldRunWebSearch = shouldSearchExternal;/);
 assert.doesNotMatch(server,/isStudyIntent\(lastUserPrompt\)\s*&&/);
 assert.match(server,/উৎস চাইলে দাবির পাশে উৎসের নাম/);
 assert.match(server,/না চাইলে এসব দেখাবে না/);
 assert.match(server,/send\(\{\s*type:\s*'text',\s*text:\s*answer\s*\}\)/);
 assert.doesNotMatch(server,/send\(\{\s*type:\s*'sources'|send\(\{\s*type:\s*'source_list'/);
});
test('production news pipeline selects independently published articles and instructs one-source disclosure',()=>{
 const server=readFileSync(new URL('../server.js',import.meta.url),'utf8');
 assert.match(server,/selectIndependentNewsPages\(relevantReadable\)/);
 assert.match(server,/independentNewsDomains\.length/);
 assert.match(server,/একই দাবিকে অন্তত দুইটি স্বাধীন প্রকাশক-ডোমেইন সমর্থন না করলে সেটিকে নিশ্চিত খবর বলবে না/);
});

test('source suppression strips citations and URLs only when not requested',()=>{
 const raw='সঠিক উত্তর।\n\nSources:\n- Publisher: https://example.com/story';
 assert.equal(suppressUnrequestedSourceDisclosure(raw,'সাধারণ প্রশ্ন?'),'সঠিক উত্তর।');
 assert.equal(suppressUnrequestedSourceDisclosure(raw,'উৎস ও লিংক দেখাও'),raw);
});

test('Local AI web search is enabled for factual questions but isolated from KB and file reads',()=>{
 for(const q of ['ভারতের রাজধানী কী?','Who is the current president of India?','আজকের আবহাওয়া কেমন?']) assert.equal(isLocalWebSearchEligible(q),true,q);
 for(const q of ['আমার Knowledge Base ফাইলে কী লেখা আছে?','00-READ-ME-FIRST.txt ফাইলের তথ্য কী?','notes.pdf-এর বর্তমান তথ্য ব্যাখ্যা করো','তুমি কে?','হ্যালো','আমাকে একটি গল্প লিখে দাও','এই প্রশ্নের উত্তর দাও, কোনো সার্চ করবে না']) assert.equal(isLocalWebSearchEligible(q),false,q);
});
test('Local AI can search externally only when a KB/file request explicitly asks for online verification',()=>{
 assert.equal(isLocalWebSearchEligible('আমার Knowledge Base-এর তথ্য ওয়েবে সার্চ করে যাচাই করো'),true);
 assert.equal(isLocalWebSearchEligible('00-READ-ME-FIRST.txt ফাইলটি ইন্টারনেটে খুঁজে দেখো'),true);
});
test('authenticated Local AI search endpoint applies the local eligibility guard and returns real newline-separated report metadata',()=>{
 const server=readFileSync(new URL('../server.js',import.meta.url),'utf8');
 const route=server.slice(server.indexOf("app.post('/api/search'"),server.indexOf('function facebookConfig()'));
 assert.match(route,/!isLocalWebSearchEligible\(prompt\)/);
 assert.match(route,/evidenceText\.split\('\\n'\)/);
 assert.match(route,/\.join\('\\n'\)/);
});
test('Bengali greeting alone stays offline, but greeting plus a real question still searches',()=>{
 for(const q of ['হ্যালো','হ্যালো সোনু','নমস্কার! কেমন আছো?']) assert.equal(isLocalWebSearchEligible(q),false,q);
 for(const q of ['হ্যালো, আজকের খবর কী?','হাইড্রোজেন কী?']) assert.equal(isLocalWebSearchEligible(q),true,q);
});
