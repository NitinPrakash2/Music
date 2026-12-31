const axios = require('axios');
const yts = require('yt-search');

const getApiKeys = () => {
  const multi = (process.env.YOUTUBE_API_KEYS || '')
    .split(',')
    .map((k) => k.trim())
    .filter(Boolean);
  const single = (process.env.YOUTUBE_API_KEY || '').trim();
  if (single && !multi.includes(single)) multi.unshift(single);
  return multi;
};

const NON_MUSIC_RE = /(#shorts|\bshorts\b|\byoutube shorts\b|\broast\b|\bvlog\b|\bpodcast\b|\binterview\b|\breaction\b|\bgameplay\b|\bwalkthrough\b|\btrailer\b|\bteaser\b|\bfull movie\b|\bepisode\b|\bunboxing\b|\breview\b|\bwhatsapp status\b|\bstatus video\b)/i;
const HAS_MUSIC_WORD_RE = /\b(song|songs|music|audio|lyrics|lyrical|lofi|remix|rap|track|album|ost|qawwali|ghazal|bhajan|mashup|jukebox|cover)\b/i;

// Cooldown exhausted YT API keys for 15 min so searches don't stall on 403s
const keyCooldowns = new Map();
const KEY_COOLDOWN_MS = 15 * 60 * 1000;

const withTimeout = (promise, ms) =>
  Promise.race([
    promise,
    new Promise((_, reject) => setTimeout(() => reject(new Error(`Timeout after ${ms}ms`)), ms)),
  ]);

const parseIsoDuration = (iso = '') => {
  const m = iso.match(/PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?/);
  if (!m) return 0;
  return (parseInt(m[1] || 0, 10) * 3600) + (parseInt(m[2] || 0, 10) * 60) + parseInt(m[3] || 0, 10);
};

const parseLengthText = (text = '') => {
  const parts = String(text || '').trim().split(':').map((n) => parseInt(n, 10));
  if (parts.some(Number.isNaN)) return 0;
  if (parts.length === 2) return parts[0] * 60 + parts[1];
  if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
  return 0;
};

const parseViewCountText = (text = '') => {
  const s = String(text || '').toUpperCase().replace(/,/g, '');
  const m = s.match(/([\d.]+)\s*([KMB])?/);
  if (!m) return 0;
  const n = parseFloat(m[1]);
  if (Number.isNaN(n)) return 0;
  if (m[2] === 'B') return Math.round(n * 1e9);
  if (m[2] === 'M') return Math.round(n * 1e6);
  if (m[2] === 'K') return Math.round(n * 1e3);
  return Math.round(n);
};

const innertubeSearch = async (query, region = 'IN') => {
  const res = await axios.post(
    'https://www.youtube.com/youtubei/v1/search',
    {
      context: {
        client: {
          clientName: 'WEB',
          clientVersion: '2.20241126.01.00',
          hl: 'en',
          gl: region,
        },
      },
      query,
    },
    {
      headers: {
        'Content-Type': 'application/json',
        'Accept-Language': 'en-IN,en;q=0.9,hi;q=0.8',
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
      },
      timeout: 6000,
    }
  );
  const sections = res.data?.contents?.twoColumnSearchResultsRenderer?.primaryContents?.sectionListRenderer?.contents || [];
  const videos = [];
  for (const sec of sections) {
    for (const item of sec?.itemSectionRenderer?.contents || []) {
      const v = item?.videoRenderer;
      if (!v?.videoId) continue;
      const title = v.title?.runs?.map((r) => r.text).join('') || '';
      const channel = v.ownerText?.runs?.[0]?.text || 'YouTube';
      const seconds = parseLengthText(v.lengthText?.simpleText || '');
      const views = parseViewCountText(v.viewCountText?.simpleText || '');
      const thumbs = v.thumbnail?.thumbnails || [];
      const thumbnail = thumbs[thumbs.length - 1]?.url || `https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg`;
      videos.push({ videoId: v.videoId, title, channel, seconds, views, thumbnail });
    }
  }
  return videos;
};

const isMusicCandidate = (title = '', seconds = 0) => {
  if (NON_MUSIC_RE.test(title)) return false;
  // Filter out all YouTube Shorts (< 60s) without capping legitimate long songs
  if (seconds > 0 && seconds < 60) return false;
  return true;
};

// Smart YouTube Music-style ranking: exact query match + regional popularity (views) + official signal
const rankMusicResult = (query = '', title = '', channel = '', views = 0, idx = 0) => {
  const q = query.toLowerCase().trim();
  const t = title.toLowerCase();
  const c = channel.toLowerCase();
  let score = -idx * 1.1;

  // Exact / strong title match
  if (t === q || t.startsWith(`${q} `) || t.includes(` ${q} `) || t.includes(q)) {
    score += 6;
  } else {
    const words = q.split(/\s+/).filter((w) => w.length >= 2);
    if (words.length > 0 && words.every((w) => t.includes(w) || c.includes(w))) {
      score += 4;
    }
  }

  // Popularity boost (logarithmic viewCount so 500M+ hits beat 10K covers)
  if (views > 0) {
    score += Math.min(9, Math.log10(views + 1));
  }

  // Official artist / label / Topic boost
  if (/\s-\stopic$/i.test(channel)) score += 2.5;
  if (/\b(official\s*(audio|video|music\s*video)|full\s*video\s*song)\b/i.test(t)) score += 2.0;
  if (/(t-series|sony\s*music|zee\s*music|saregama|tips\s*official|yrf|speed\s*records|desi\s*music|shemaroo|eros\s*now)/i.test(c)) {
    score += 2.5;
  }

  // Demote covers/karaoke/slowed/reverb/8d unless user explicitly asked for them
  if (!/\b(cover|karaoke|slowed|reverb|lofi|8d|remix|mashup|status|ringtone)\b/i.test(q)) {
    if (/\b(cover|karaoke|slowed|reverb|8d\s*audio|ringtone|instrumental|tutorial|piano)\b/i.test(t)) {
      score -= 6;
    }
  }
  return score;
};

const ytMusicSearch = async (query, { maxResults = 10, regionCode = 'IN' } = {}) => {
  const res = await axios.post(
    'https://music.youtube.com/youtubei/v1/search',
    {
      context: {
        client: {
          clientName: 'WEB_REMIX',
          clientVersion: '1.20241126.01.00',
          hl: 'en',
          gl: regionCode,
        },
      },
      query,
      params: 'EgWKAQIIAWoKEAMQBBAJEAoQBQ==', // YouTube Music "Songs" filter
    },
    {
      headers: {
        'Content-Type': 'application/json',
        'Origin': 'https://music.youtube.com',
        'Referer': 'https://music.youtube.com/',
        'Accept-Language': 'en-IN,en;q=0.9,hi;q=0.8',
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
      },
      timeout: 5500,
    }
  );

  const tabs = res.data?.contents?.tabbedSearchResultsRenderer?.tabs || [];
  const sections = tabs[0]?.tabRenderer?.content?.sectionListRenderer?.contents || [];
  const results = [];

  for (const sec of sections) {
    const items = sec?.musicShelfRenderer?.contents || [];
    for (const it of items) {
      const m = it?.musicResponsiveListItemRenderer;
      if (!m) continue;
      const videoId =
        m.playlistItemData?.videoId ||
        m.overlay?.musicItemThumbnailOverlayRenderer?.content?.musicPlayButtonRenderer?.playNavigationEndpoint?.watchEndpoint?.videoId;
      if (!videoId) continue;

      const cols = m.flexColumns || [];
      const title = cols[0]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.map((r) => r.text).join('') || '';
      const subText = cols[1]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.map((r) => r.text).join('') || '';
      const parts = subText.split('•').map((p) => p.trim()).filter(Boolean);
      const durationPart = parts.length > 0 && /^\d+:\d{2}(:\d{2})?$/.test(parts[parts.length - 1]) ? parts.pop() : '';
      const channel = parts[0] || 'YouTube Music';
      const duration = parseLengthText(durationPart);

      const thumbs = m.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails || [];
      let thumbnail = thumbs[thumbs.length - 1]?.url || `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`;
      if (thumbnail.includes('lh3.googleusercontent.com') || thumbnail.includes('yt3.ggpht.com')) {
        thumbnail = thumbnail.replace(/=w\d+-h\d+[^&]*/i, '=w544-h544-l90-rj');
      }

      if (title && isMusicCandidate(title, duration)) {
        results.push({ videoId, title, channel, duration, thumbnail });
      }
      if (results.length >= maxResults) break;
    }
    if (results.length >= maxResults) break;
  }

  return results;
};

/**
 * Search YouTube Music directly (WEB_REMIX Songs filter, region IN)
 * with Data API v3, India InnerTube, and yt-search fallbacks.
 */
const youtubeSearch = async (query, { maxResults = 10, videoCategoryId = '10', regionCode = 'IN' } = {}) => {
  try {
    const ytmResults = await ytMusicSearch(query, { maxResults, regionCode });
    if (ytmResults.length > 0) return ytmResults;
  } catch (err) {
    console.warn('[YT MUSIC SEARCH FALLBACK]', err.message);
  }

  const keys = getApiKeys();

  for (const key of keys) {
    if ((keyCooldowns.get(key) || 0) > Date.now()) continue;
    try {
      const params = {
        part: 'snippet',
        q: query,
        type: 'video',
        regionCode,
        maxResults: Math.min(25, maxResults * 2),
        key,
      };
      if (videoCategoryId) params.videoCategoryId = videoCategoryId;

      const res = await axios.get('https://www.googleapis.com/youtube/v3/search', {
        params,
        timeout: 4000,
      });

      const rawItems = res.data.items || [];
      const ids = rawItems.map((i) => i.id?.videoId).filter(Boolean);

      // Fetch exact durations & view counts (1 quota unit total)
      const durations = {};
      const viewCounts = {};
      if (ids.length > 0) {
        try {
          const vRes = await axios.get('https://www.googleapis.com/youtube/v3/videos', {
            params: { part: 'contentDetails,statistics', id: ids.join(','), key },
            timeout: 3500,
          });
          for (const v of vRes.data.items || []) {
            durations[v.id] = parseIsoDuration(v.contentDetails?.duration || '');
            viewCounts[v.id] = parseInt(v.statistics?.viewCount || '0', 10) || 0;
          }
        } catch {}
      }

      const filtered = rawItems
        .filter((item) => isMusicCandidate(item.snippet?.title, durations[item.id?.videoId] || 0))
        .map((item, idx) => ({
          videoId: item.id.videoId,
          title: item.snippet.title,
          channel: item.snippet.channelTitle,
          duration: durations[item.id?.videoId] || 0,
          thumbnail: item.snippet.thumbnails.high?.url || item.snippet.thumbnails.medium?.url || item.snippet.thumbnails.default?.url,
          _score: rankMusicResult(query, item.snippet.title, item.snippet.channelTitle, viewCounts[item.id?.videoId] || 0, idx),
        }))
        .sort((a, b) => b._score - a._score)
        .slice(0, maxResults)
        .map(({ _score, ...rest }) => rest);

      if (filtered.length > 0) return filtered;
    } catch (err) {
      const status = err.response?.status;
      if (status === 403 || status === 429) {
        keyCooldowns.set(key, Date.now() + KEY_COOLDOWN_MS);
      }
      console.warn(`[YT API] Key failed (${status || err.message}), trying next/fallback...`);
    }
  }

  // Zero-quota InnerTube JSON search (India region gl=IN) + yt-search fallback
  const searchTerm = HAS_MUSIC_WORD_RE.test(query) ? query : `${query} song`;
  let videos = [];
  try {
    videos = await innertubeSearch(searchTerm, regionCode);
    if (videos.length === 0 && searchTerm !== query) {
      videos = await innertubeSearch(query, regionCode);
    }
  } catch (err) {
    console.warn('[INNERTUBE SEARCH FALLBACK]', err.message);
  }

  if (videos.length === 0) {
    try {
      const r = await withTimeout(yts(searchTerm), 6500);
      videos = (r?.videos || []).map((v) => ({
        videoId: v.videoId,
        title: v.title,
        channel: v.author?.name || 'YouTube',
        seconds: v.seconds || 0,
        views: v.views || 0,
        thumbnail: v.thumbnail || `https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg`,
      }));
    } catch {
      if (searchTerm !== query) {
        try {
          const r2 = await withTimeout(yts(query), 6500);
          videos = (r2?.videos || []).map((v) => ({
            videoId: v.videoId,
            title: v.title,
            channel: v.author?.name || 'YouTube',
            seconds: v.seconds || 0,
            views: v.views || 0,
            thumbnail: v.thumbnail || `https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg`,
          }));
        } catch {}
      }
    }
  }

  return videos
    .filter((v) => isMusicCandidate(v.title, v.seconds || 0))
    .map((v, idx) => ({
      videoId: v.videoId,
      title: v.title,
      channel: v.channel || 'YouTube',
      duration: v.seconds || 0,
      thumbnail: v.thumbnail || `https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg`,
      _score: rankMusicResult(query, v.title, v.channel || '', v.views || 0, idx),
    }))
    .sort((a, b) => b._score - a._score)
    .slice(0, maxResults)
    .map(({ _score, ...rest }) => rest);
};

const durationCache = new Map();
const DURATION_CACHE_TTL_MS = 24 * 60 * 60 * 1000;

const fetchVideoDurations = async (ids = []) => {
  const unique = [...new Set((ids || []).filter(Boolean))].slice(0, 50);
  const result = {};
  const missing = [];

  for (const id of unique) {
    const cached = durationCache.get(id);
    if (cached && cached.expiresAt > Date.now()) {
      result[id] = cached.duration;
    } else {
      missing.push(id);
    }
  }

  if (missing.length === 0) return result;

  const keys = getApiKeys();
  for (const key of keys) {
    if ((keyCooldowns.get(key) || 0) > Date.now()) continue;
    try {
      const vRes = await axios.get('https://www.googleapis.com/youtube/v3/videos', {
        params: { part: 'contentDetails', id: missing.join(','), key },
        timeout: 4000,
      });
      for (const v of vRes.data.items || []) {
        const sec = parseIsoDuration(v.contentDetails?.duration || '');
        if (sec > 0) {
          result[v.id] = sec;
          durationCache.set(v.id, { duration: sec, expiresAt: Date.now() + DURATION_CACHE_TTL_MS });
        }
      }
      break;
    } catch (err) {
      const status = err.response?.status;
      if (status === 403 || status === 429) {
        keyCooldowns.set(key, Date.now() + KEY_COOLDOWN_MS);
      }
    }
  }

  const stillMissing = missing.filter((id) => !(result[id] > 0));
  if (stillMissing.length > 0) {
    await Promise.all(
      stillMissing.slice(0, 12).map(async (videoId) => {
        try {
          const info = await withTimeout(yts({ videoId }), 4000);
          const sec = Number(info?.seconds || 0);
          if (sec > 0) {
            result[videoId] = sec;
            durationCache.set(videoId, { duration: sec, expiresAt: Date.now() + DURATION_CACHE_TTL_MS });
          }
        } catch {}
      })
    );
  }

  return result;
};

const relatedCache = new Map();
const RELATED_CACHE_TTL_MS = 60 * 60 * 1000;

const normalizeSongCore = (title = '') => {
  let s = String(title || '')
    .replace(/&amp;/g, '&').replace(/&#39;/g, "'").replace(/&quot;/g, '"')
    .toLowerCase();
  // Take primary segment before | or // or :
  s = s.split(/\s*[|｜/]{1,2}\s*/)[0];
  // Remove parenthetical/bracket tags
  s = s.replace(/[\(\[\{][^\)\]\}]*[\)\]\}]/g, ' ');
  // Remove common YouTube music upload suffixes & variant labels
  s = s.replace(/\b(official|video|audio|lyrical|lyrics|lyric|full|song|songs|music|hd|4k|8k|uhd|mv|slowed|reverb|lofi|lo-fi|remix|mashup|jukebox|version|bonus|track|cover|unplugged|live|session|original|soundtrack|ost|theme|ft|feat|featuring|x|mix|reprise|acoustic|chill|beats|ringtone|status|whatsapp|sped|up|bass|boosted|extended|edit|prod|from|movie|album|teaser|promo|trailer|jhankar|dj|8d|3d|karaoke|instrumental)\b/g, ' ');
  s = s.replace(/[^a-z0-9\s]/g, ' ').replace(/\s+/g, ' ').trim();
  return s;
};

const extractStyleTag = (title = '') => {
  const t = String(title || '').toLowerCase();
  if (/\b(slowed|reverb)\b/.test(t)) return 'slowed reverb';
  if (/\b(lofi|lo-fi)\b/.test(t)) return 'lofi';
  if (/\b(remix|dj)\b/.test(t)) return 'remix';
  if (/\b(unplugged|acoustic)\b/.test(t)) return 'unplugged';
  if (/\b(mashup)\b/.test(t)) return 'mashup';
  if (/\b(8d)\b/.test(t)) return '8d audio';
  if (/\b(instrumental|karaoke)\b/.test(t)) return 'instrumental';
  if (/\b(sped\s*up)\b/.test(t)) return 'sped up';
  if (/\b(qawwali)\b/.test(t)) return 'qawwali';
  if (/\b(bhajan)\b/.test(t)) return 'bhajan';
  return '';
};

const isSameSongTitle = (a = '', b = '') => {
  const na = normalizeSongCore(a);
  const nb = normalizeSongCore(b);
  if (!na || !nb) return false;
  if (na === nb) return true;
  if (na.length >= 5 && nb.length >= 5 && (na.includes(nb) || nb.includes(na))) return true;
  const wa = new Set(na.split(' ').filter((w) => w.length > 2));
  const wb = new Set(nb.split(' ').filter((w) => w.length > 2));
  if (wa.size === 0 || wb.size === 0) return false;
  let common = 0;
  for (const w of wa) if (wb.has(w)) common++;
  const minSize = Math.min(wa.size, wb.size);
  return minSize >= 2 && common / minSize >= 0.75;
};

const parsePanelRenderer = (v) => {
  if (!v?.videoId) return null;
  const title = v.title?.simpleText || v.title?.runs?.map((r) => r.text).join('') || '';
  const channel = v.longBylineText?.runs?.[0]?.text || v.shortBylineText?.runs?.[0]?.text || 'YouTube';
  const duration = parseLengthText(v.lengthText?.simpleText || '');
  const thumbs = v.thumbnail?.thumbnails || [];
  const thumbnail = thumbs[thumbs.length - 1]?.url || `https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg`;
  return { videoId: v.videoId, title, channel, duration, thumbnail };
};

const fetchYtMusicRadio = async (videoId) => {
  try {
    const res = await axios.post(
      'https://music.youtube.com/youtubei/v1/next',
      {
        context: {
          client: {
            clientName: 'WEB_REMIX',
            clientVersion: '1.20241127.01.00',
            hl: 'en',
            gl: 'IN',
          },
        },
        videoId,
        playlistId: `RDAMVM${videoId}`,
      },
      {
        headers: {
          'Content-Type': 'application/json',
          'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
        },
        timeout: 6000,
      }
    );
    const tabs = res.data?.contents?.singleColumnMusicWatchNextResultsRenderer?.tabbedRenderer?.watchNextTabbedResultsRenderer?.tabs || [];
    const pl = tabs[0]?.tabRenderer?.content?.musicQueueRenderer?.content?.playlistPanelRenderer?.contents || [];
    return pl
      .map((x) => parsePanelRenderer(x?.playlistPanelVideoRenderer))
      .filter((v) => v && v.videoId !== videoId && isMusicCandidate(v.title, v.duration));
  } catch (err) {
    console.warn('[RELATED YTM ERROR]', err.message);
    return [];
  }
};

const fetchYtWebRadio = async (videoId) => {
  try {
    const res = await axios.post(
      'https://www.youtube.com/youtubei/v1/next',
      {
        context: {
          client: {
            clientName: 'WEB',
            clientVersion: '2.20241126.01.00',
            hl: 'en',
            gl: 'IN',
          },
        },
        videoId,
        playlistId: `RD${videoId}`,
      },
      {
        headers: {
          'Content-Type': 'application/json',
          'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
        },
        timeout: 6000,
      }
    );
    const pl = res.data?.contents?.twoColumnWatchNextResults?.playlist?.playlist?.contents || [];
    return pl
      .map((x) => parsePanelRenderer(x?.playlistPanelVideoRenderer))
      .filter((v) => v && v.videoId !== videoId && isMusicCandidate(v.title, v.duration));
  } catch (err) {
    console.warn('[RELATED RD ERROR]', err.message);
    return [];
  }
};

const fetchRelatedTracks = async (videoId, fallbackQuery = '', seedTitle = '') => {
  if (!videoId) return [];
  const cached = relatedCache.get(videoId);
  if (cached && cached.expiresAt > Date.now()) return cached.results;

  const styleTag = extractStyleTag(seedTitle);
  let raw = await fetchYtMusicRadio(videoId);
  if (raw.length < 8) {
    const webRaw = await fetchYtWebRadio(videoId);
    const seenIds = new Set(raw.map((x) => x.videoId));
    for (const item of webRaw) {
      if (!seenIds.has(item.videoId)) {
        seenIds.add(item.videoId);
        raw.push(item);
      }
    }
  }

  // If the user is playing a specific style (lofi / slowed reverb / remix / unplugged / etc.),
  // prioritize matching-style tracks first so the Up Next vibe stays consistent.
  if (styleTag && raw.length > 0) {
    const styleRegex = new RegExp(styleTag.split(' ').join('|'), 'i');
    const matched = raw.filter((v) => styleRegex.test(v.title));
    const others = raw.filter((v) => !styleRegex.test(v.title));
    raw = [...matched, ...others];
  }

  const results = [];
  const seenTitles = seedTitle ? [seedTitle] : [];
  const seenIds = new Set([videoId]);

  for (const v of raw) {
    if (seenIds.has(v.videoId)) continue;
    if (seenTitles.some((t) => isSameSongTitle(t, v.title))) continue;
    seenIds.add(v.videoId);
    seenTitles.push(v.title);
    results.push(v);
    if (results.length >= 25) break;
  }

  if (results.length < 8 && (fallbackQuery || styleTag)) {
    try {
      const styledQuery = styleTag
        ? `${styleTag} ${fallbackQuery || 'hindi'} songs`.trim()
        : fallbackQuery;
      const searched = await youtubeSearch(styledQuery, { maxResults: 15, videoCategoryId: '10' });
      for (const v of searched) {
        if (seenIds.has(v.videoId)) continue;
        if (seenTitles.some((t) => isSameSongTitle(t, v.title))) continue;
        seenIds.add(v.videoId);
        seenTitles.push(v.title);
        results.push(v);
        if (results.length >= 25) break;
      }
    } catch {}
  }

  if (results.length > 0) {
    if (relatedCache.size >= 200) {
      const oldest = relatedCache.keys().next().value;
      relatedCache.delete(oldest);
    }
    relatedCache.set(videoId, { results, expiresAt: Date.now() + RELATED_CACHE_TTL_MS });
  }
  return results;
};

module.exports = { youtubeSearch, fetchVideoDurations, fetchRelatedTracks };
