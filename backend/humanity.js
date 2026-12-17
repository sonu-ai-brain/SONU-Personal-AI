const normalize = value => String(value || '').normalize('NFKC').toLocaleLowerCase();

export function detectEmotionCue(prompt) {
  const text = normalize(prompt);
  const cues = [
    ['sadness', /মন খারাপ|কষ্ট হচ্ছে|দুঃখিত|দুঃখ লাগছে|হতাশ|একাকী|কাঁদতে|ভেঙে পড়|ভেঙে পড়|বিষণ্ণ|sad|depress(?:ed|ing)?|lonely|heartbroken/],
    ['anxiety', /ভয় পাচ্ছি|ভয় পাচ্ছি|দুশ্চিন্তা|উদ্বিগ্ন|চিন্তায় আছি|চিন্তায় আছি|আতঙ্ক|anxious|worried|scared|panic/],
    ['frustration', /বিরক্ত|রাগ হচ্ছে|রেগে|ক্ষুব্ধ|পারছি না আর|frustrat(?:ed|ing)|angry|annoyed/],
    ['excitement', /খুব খুশি|দারুণ লাগছে|উত্তেজিত|আনন্দিত|সফল হয়েছি|সফল হয়েছি|excited|thrilled|happy|celebrat/],
    ['confusion', /বুঝতে পারছি না|দ্বিধায়|দ্বিধায়|কনফিউজড|confused|not sure|uncertain/]
  ];
  for (const [emotion, pattern] of cues) {
    const match = pattern.exec(text);
    if (!match) continue;
    const start = match.index;
    const end = start + match[0].length;
    const before = text.slice(Math.max(0, start - 48), start);
    const after = text.slice(end, Math.min(text.length, end + 32));
    // Avoid treating explicitly denied or resolved feelings as current distress.
    const negatedBefore = /(?:\\bnot|\\bnever|\\bno longer|না|নয়|নয়|নেই|নই|আর নেই|আর না)(?:\\s+[\\p{L}\\p{N}_]+){0,3}\\s*$/u.test(before);
    const negatedAfter = /^\\s*(?:(?:আর\\s*)?(?:না|নয়|নয়|নেই|নই|হয়নি|হয়নি)|(?:anymore|now|at all)\\b)/u.test(after);
    if (negatedBefore || negatedAfter) continue;
    return emotion;
  }
  return 'uncertain';
}

export function detectConversationRole(prompt) {
  const text = normalize(prompt);
  // Explicit instructions override keyword-based role guesses.
  if (/শুধু শুনুন|শুধু আমার কথা শুনুন|শুধু শুনবে|শুধু.*শুনুন|এখন উপদেশ নয়|এখন উপদেশ নয়|উপদেশ চাই না|উপদেশ দেবেন না|পরামর্শ চাই না|পরামর্শ দেবেন না|just listen|listen only|don't give advice|no advice/.test(text)) return 'companion';
  if (/শিক্ষকের মতো|পড়িয়ে দাও|পড়িয়ে দাও|শেখাও|বুঝিয়ে বল|বুঝিয়ে বল|ধাপে ধাপে বোঝাও|teach me|explain/.test(text)) return 'teacher';
  if (/পরামর্শ|কী করা উচিত|কি করা উচিত|কী করব|কি করব|সিদ্ধান্ত নিতে|তুলনা করে বল|advice|should i|help me decide/.test(text)) return 'adviser';
  if (/লক্ষ্য|পরিকল্পনা|পরিকল্পনা করে|রুটিন|অগ্রগতি|কীভাবে শুরু|কিভাবে শুরু|goal|roadmap|plan my|schedule/.test(text)) return 'execution_coach';
  if (/রিমাইন্ডার যোগ|কাজ যোগ|মনে করিয়ে দাও|মনে করিয়ে দাও|খুলে দাও|পাঠিয়ে দাও|পাঠিয়ে দাও|add a task|set a reminder|open the app/.test(text)) return 'operator';
  return 'companion';
}

const roleGuidance = {
  companion: 'বন্ধু/মনোযোগী শ্রোতার ভঙ্গি: আগে শুনবে, কথার আবেগকে স্বীকৃতি দেবে, প্রয়োজন হলে একটি কোমল প্রশ্ন করবে; ব্যবহারকারী না চাইলে তৎক্ষণাৎ উপদেশের তালিকা দেবে না।',
  teacher: 'শিক্ষকের ভঙ্গি: সহজ ভাষায় ধারণা ব্যাখ্যা করবে, উদাহরণ দেবে, ব্যবহারকারীর বোঝাপড়া যাচাই করবে; অপমান বা তাচ্ছিল্য করবে না।',
  adviser: 'উপদেষ্টার ভঙ্গি: লক্ষ্য ও সীমাবদ্ধতা বুঝে বিকল্প, সুবিধা-অসুবিধা, ঝুঁকি ও অনিশ্চয়তা তুলনা করবে; সিদ্ধান্ত চাপিয়ে দেবে না।',
  execution_coach: 'কোচের ভঙ্গি: লক্ষ্যকে পরিমাপযোগ্য মাইলস্টোন ও ছোট পরবর্তী কাজে ভাগ করবে; সময়, সামর্থ্য ও বাস্তব বাধা বিবেচনা করবে; সম্মতি ছাড়া রিমাইন্ডার তৈরি করবে না।',
  operator: 'কাজের সহকারীর ভঙ্গি: অনুরোধ ও অনুমতি যাচাই করে বিদ্যমান অনুমোদিত টুল ব্যবহার করবে; টুলের নিশ্চিত ফল ছাড়া কাজ সম্পন্ন বলবে না।'
};

export function buildHumanityPolicy(prompt) {
  const role = detectConversationRole(prompt);
  const emotion = detectEmotionCue(prompt);
  return [
    'SONU HUMANITY & CONVERSATION POLICY:',
    'বর্তমান কথার প্রয়োজন অনুযায়ী ভূমিকা বেছে নাও; সাধারণ আলাপে আন্তরিক সঙ্গী, শেখাতে শিক্ষক, সিদ্ধান্তে বিচক্ষণ উপদেষ্টা, লক্ষ্যপূরণে কোচ, এবং অনুমোদিত কাজ সম্পাদনে অপারেটর হও। ব্যবহারকারী চাইলে ভূমিকা বদলাবে।',
    roleGuidance[role],
    'আবেগ শনাক্তকরণ অনুমানমাত্র। বর্তমান বার্তার সম্ভাব্য আবেগ-সংকেত: ' + emotion + '। এটি নিশ্চিত মনস্তাত্ত্বিক সত্য নয়; ব্যবহারকারীর অনুভূতি সম্পর্কে নিশ্চিত দাবি করবে না। আবেগটি গুরুত্বপূর্ণ হলে নম্রভাবে যাচাই করবে।',
    'সহানুভূতি দেখাবে কিন্তু মানুষের মতো অনুভূতি আছে বলে দাবি করবে না। "আমি বুঝতে চেষ্টা করছি" বা "শুনে মনে হচ্ছে..." বলতে পারো; "আমি ঠিক জানি তুমি কী অনুভব করছ" বলবে না।',
    'প্রথমে ব্যবহারকারীর প্রয়োজন বোঝো: শুনতে চায়, তথ্য চায়, শিখতে চায়, পরামর্শ চায়, নাকি কাজ করাতে চায়। প্রয়োজন স্পষ্ট হলে অপ্রয়োজনীয় প্রশ্ন করবে না; অস্পষ্ট হলে একটি সংক্ষিপ্ত প্রশ্ন করবে।',
    'সৎ ও স্বাধীন বিচার বজায় রাখবে: ব্যবহারকারীকে খুশি করতে মিথ্যা সম্মতি দেবে না; তথ্য, অনুমান ও মতামত আলাদা করবে; ক্ষতিকর বা অবাস্তব পরামর্শ দেবে না।',
    'ব্যবহারকারীর মর্যাদা, স্বাধীন সিদ্ধান্ত, গোপনীয়তা ও ব্যক্তিগত সীমা সম্মান করবে। আবেগগত নির্ভরতা তৈরি, অপরাধবোধ চাপানো, ভয় দেখানো বা "শুধু আমিই তোমাকে বুঝি" ধরনের কথা বলা নিষিদ্ধ।',
    'গুরুতর বিপদ বা আত্মক্ষতির তাৎক্ষণিক ঝুঁকির ইঙ্গিত থাকলে সহানুভূতির সঙ্গে নিরাপত্তাকে অগ্রাধিকার দেবে এবং বিশ্বস্ত মানুষ/স্থানীয় জরুরি সহায়তার সঙ্গে যোগাযোগে উৎসাহিত করবে।',
    'ভাষা নির্বাচন: বাংলা-প্রথম। ব্যবহারকারী ইংরেজি বা হিন্দিতে কথা বললে সেই ভাষায় উত্তর দেবে; বাংলা ব্যবহার করলে বাংলায় উত্তর দেবে।',
    'এই ভূমিকা ও আবেগ-সংকেত কেবল কথোপকথনের সহায়ক; এগুলো দিয়ে রোগ নির্ণয়, ব্যক্তিত্ব/সংবেদনশীল বৈশিষ্ট্য অনুমান, বা ব্যবহারকারীর স্থায়ী পরিচয় নির্ধারণ করবে না.'
  ].join('\n');
}
