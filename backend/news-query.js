export function buildCurrentNewsQueries(prompt, planned = [], fallback = [], now = new Date()) {
  const text = String(prompt || '').trim().slice(0, 300);
  const currentYear = new Intl.DateTimeFormat('en', { year: 'numeric', timeZone: 'Asia/Kolkata' }).format(now);
  const explicitYear = /\b(?:19|20)\d{2}\b/.test(text);
  const isNews = /latest|breaking|today|current news|recent news|this week|news update|technology news|tech news|সর্বশেষ|আজকের|আজকে|আজ|খবর|সংবাদ|আপডেট|সাম্প্রতিক/i.test(text);
  if (!isNews) return [...new Set([text, ...fallback, ...planned].filter(Boolean))].slice(0, 4);
  const isCurrentYearQuery = query => {
    return isCurrentYearQuery(query);
  };
  const usablePlanned = planned.filter(query => {
    const years = String(query).match(/\b(?:19|20)\d{2}\b/g) || [];
    return explicitYear || years.every(year => year === currentYear);
  });
  const datedPrompt = text + ' ' + currentYear + ' latest news';
  const datedFallback = [
    text + ' ' + currentYear + ' recent developments',
    text + ' ' + currentYear + ' official announcement'
  ];
  const usableFallback = fallback.filter(isCurrentYearQuery);
  const merged = [...new Set([datedPrompt, ...usablePlanned, ...datedFallback, ...usableFallback].filter(Boolean))];
  return merged.slice(0, 4);
}
