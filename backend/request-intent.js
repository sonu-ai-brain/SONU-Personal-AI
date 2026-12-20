// Deterministic request intent helpers shared by the chat route and search pipeline.
export function isCurrentDateTimeQuestion(prompt) {
  const text = String(prompt || '').toLocaleLowerCase('bn').replace(/[؟?!.,،]/g, ' ');
  const bengaliDate = /(?:আজ|আজকে|আজকের|এখন|বর্তমান|এই মুহূর্তে).{0,35}(?:তারিখ|ডেট|date|দিন|বার|সময়|সময়|কটা|কয়টা|কয়টা)/i;
  const bengaliTime = /(?:কটা বাজে|কয়টা বাজে|কয়টা বাজে|সময় কত|সময় কত|এখন সময়|এখন সময়|বর্তমান সময়|বর্তমান সময়)/i;
  const englishDate = /\b(?:what(?:'s| is) the )?(?:current )?(?:date|day|time)\b|\bwhat time is it\b|\bwhat day is it\b|\btoday'?s date\b/i;
  return bengaliDate.test(text) || bengaliTime.test(text) || englishDate.test(text);
}

export function isRelevantToUserTopic(item, userPrompt, page = null) {
  const prompt = String(userPrompt || '').toLocaleLowerCase('bn');
  const evidence = [item?.title, item?.snippet, page?.pageTitle, page?.description, page?.text?.slice(0, 3000)]
    .filter(Boolean).join(' ').toLocaleLowerCase('bn');

  // "এ আই" is a common Bengali phonetic spelling of AI; recognize it as a topic.
  const techIntent = /প্রযুক্তি|technology|tech news|tech\b|artificial intelligence|\bai\b|এ\s*আই|এআই|সাইবার|software|গ্যাজেট|ডিজিটাল/i.test(prompt);
  if (techIntent) {
    const techPattern = /\b(technology|technologies|tech|artificial intelligence|ai|machine learning|software|hardware|cybersecurity|cyber attack|semiconductor|chip|smartphone|robotics|robot|gadget|openai|nvidia|qualcomm|samsung|isro|satellite|startup|android|iphone|processor|cloud computing|data centre|data center)\b|প্রযুক্তি|কৃত্রিম বুদ্ধিমত্তা|এ\s*আই|এআই|সাইবার|সফটওয়্যার|হার্ডওয়্যার|মোবাইল|চিপ|স্যাটেলাইট|রোবট/i;
    const hasTechEvidence = techPattern.test(evidence);
    const indiaFocus = /\bindia\b|\bindian\b|\bbharat\b|ভারত|ভারতের|ভারতীয়|ভারতীয়/i.test(prompt);
    if (indiaFocus) {
      const indiaEvidence = /\bindia\b|\bindian\b|\bbharat\b|ভারত|ভারতের|ভারতীয়|ভারতীয়/i.test(evidence);
      return hasTechEvidence && indiaEvidence;
    }
    return hasTechEvidence;
  }

  const stop = new Set([
    'today','latest','news','current','recent','update','updates','about','from','with','the','and','for','into','what','when','where','how','why','please','tell','show','find','search','live','top','headline','headlines','main','major','best',
    'নিয়ে','নিয়ে','বিষয়ে','বিষয়ে','বিষয়ক','আজ','আজকে','আজকের','সর্বশেষ','খবর','সংবাদ','আপডেট','সাম্প্রতিক','প্রধান','গুরুত্বপূর্ণ','সেরা','সব','থেকে','জানাও','করো','দাও','কী','কি','কোন','একটি','এবং','জন্য','সম্পর্কে','এখন','আছে','হচ্ছে','হবে','দিন','বার'
  ]);
  const terms = [...new Set((prompt.match(/[a-z0-9]{3,}|[\u0980-\u09ff]{3,}/gi) || [])
    .map(x => x.toLocaleLowerCase('bn')).filter(x => !stop.has(x)))];

  // Broad "today's headlines" requests have no named subject to match lexically.
  // Do not discard every result merely because the prompt contains only news words.
  if (!terms.length) return true;
  return terms.some(term => evidence.includes(term));
}
