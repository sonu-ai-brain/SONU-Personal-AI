export function parseGoogleNewsResults(data, query, cleanSearchText = value => String(value || '').replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ').trim()) {
  const rows = [
    ...(Array.isArray(data?.news_results) ? data.news_results : []),
    ...(Array.isArray(data?.top_news) ? data.top_news.flatMap(group =>
      Array.isArray(group?.stories) ? group.stories : []
    ) : [])
  ];
  const results = [];
  const seen = new Set();

  for (const item of rows) {
    try {
      if (!item || typeof item !== 'object' || typeof item.title !== 'string' || !item.title.trim()) continue;
      const target = new URL(String(item.link || ''));
      if (target.protocol !== 'https:' || !target.hostname ||
          /(^|\.)translate\.google(?:usercontent)?\.com$/i.test(target.hostname) ||
          /(^|\.)news\.google\.com$/i.test(target.hostname)) continue;
      if (seen.has(target.href)) continue;

      const title = cleanSearchText(item.title).slice(0, 300);
      if (!title) continue;
      seen.add(target.href);

      const sourceName = typeof item.source === 'string'
        ? item.source
        : String(item.source?.name || '');
      const dateHint = String(item.published_at || item.iso_date || item.date || '').slice(0, 120);
      const snippet = [
        cleanSearchText(item.snippet || ''),
        sourceName ? 'Publisher: ' + sourceName : '',
        dateHint ? 'Google News date (unverified publisher metadata): ' + dateHint : ''
      ].filter(Boolean).join(' | ');

      results.push({
        title,
        url: target.href,
        domain: target.hostname.toLowerCase().replace(/^www\./, ''),
        snippet: snippet.slice(0, 700),
        newsSource: sourceName.slice(0, 180),
        newsDateHint: dateHint,
        // Discovery metadata is never treated as publisher verification.
        discoveryOnly: true,
        foundBy: [query],
        providers: ['Google News']
      });
    } catch (_) {
      // Ignore malformed/untrusted search-result rows; publisher page is verified later.
    }
  }
  return results;
}
