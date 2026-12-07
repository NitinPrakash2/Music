const { sql } = require('../db');
const axios = require('axios');

const ytSuggestCache = new Map();
const YT_SUGGEST_TTL_MS = 5 * 60 * 1000;

const fetchYtSuggestions = async (query) => {
  const key = query.toLowerCase();
  const cached = ytSuggestCache.get(key);
  if (cached && cached.expiresAt > Date.now()) return cached.list;

  try {
    const ytRes = await axios.get('https://suggestqueries.google.com/complete/search', {
      params: { client: 'firefox', ds: 'yt', q: query },
      timeout: 1800,
    });
    const list = Array.isArray(ytRes.data?.[1]) ? ytRes.data[1].slice(0, 8) : [];
    if (list.length > 0) {
      if (ytSuggestCache.size >= 500) {
        const oldest = ytSuggestCache.keys().next().value;
        ytSuggestCache.delete(oldest);
      }
      ytSuggestCache.set(key, { list, expiresAt: Date.now() + YT_SUGGEST_TTL_MS });
    }
    return list;
  } catch {
    return [];
  }
};

const getSearchSuggestions = async (req, res) => {
  try {
    const { q } = req.query;
    if (!q?.trim()) return res.json({ suggestions: [] });

    const query = q.trim();
    const userId = req.user.id;

    // Run DB history & YouTube autocomplete in parallel for minimal latency
    const [historyRows, ytList] = await Promise.all([
      sql`
        SELECT query FROM search_history
        WHERE user_id = ${userId} AND LOWER(query) LIKE ${query.toLowerCase() + '%'}
        ORDER BY searched_at DESC
        LIMIT 5
      `.catch(() => []),
      fetchYtSuggestions(query),
    ]);

    const suggestions = [];
    for (const h of historyRows) {
      if (h?.query && !suggestions.includes(h.query)) suggestions.push(h.query);
    }
    for (const s of ytList) {
      if (suggestions.length < 8 && !suggestions.includes(s)) suggestions.push(s);
    }

    if (suggestions.length < 5) {
      [`${query} songs`, `${query} music`].forEach((s) => {
        if (!suggestions.includes(s)) suggestions.push(s);
      });
    }

    res.json({ suggestions: suggestions.slice(0, 8) });
  } catch (err) {
    console.error('[SEARCH SUGGESTIONS ERROR]', err.message);
    res.status(500).json({ error: err.message });
  }
};

module.exports = { getSearchSuggestions };
