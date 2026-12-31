const axios = require('axios');
const { sql } = require('../db');
const { youtubeSearch } = require('../utils/youtubeSearch');

const YTM_CHART_PLAYLISTS = {
  trending: 'VLOLAK5uy_lSTp1DIuzZBUyee3kDsXwPgP25WdfwB40',   // Trending 20 India
  hindiTop: 'VLPL4fGSI1pDJn5RgLW0Sb_zECecWdH_4zOX',          // Top Weekly Hindi
  punjabi: 'VLPL4fGSI1pDJn5JXkyIohg2RstsbL2SnRew',           // Top Weekly Punjabi
  englishTop: 'VLPL4fGSI1pDJn6puJdseH2Rt9sMvt9E2M4i',        // Top 100 Songs Global
};

const parseDurationText = (text = '') => {
  const parts = String(text || '').trim().split(':').map((n) => parseInt(n, 10));
  if (parts.some(Number.isNaN)) return 0;
  if (parts.length === 2) return parts[0] * 60 + parts[1];
  if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
  return 0;
};

const fetchYtMusicChartPlaylist = async (browseId, maxResults = 20) => {
  try {
    const res = await axios.post(
      'https://music.youtube.com/youtubei/v1/browse',
      {
        context: {
          client: {
            clientName: 'WEB_REMIX',
            clientVersion: '1.20241126.01.00',
            hl: 'en',
            gl: 'IN',
          },
        },
        browseId,
      },
      {
        headers: {
          'Content-Type': 'application/json',
          Origin: 'https://music.youtube.com',
          Referer: 'https://music.youtube.com/',
          'Accept-Language': 'en-IN,en;q=0.9,hi;q=0.8',
        },
        timeout: 6000,
      }
    );

    const cols = res.data?.contents?.twoColumnBrowseResultsRenderer?.secondaryContents?.sectionListRenderer?.contents || [];
    const items = cols[0]?.musicPlaylistShelfRenderer?.contents || cols[0]?.musicShelfRenderer?.contents || [];
    const out = [];
    for (const it of items) {
      const m = it?.musicResponsiveListItemRenderer;
      if (!m) continue;
      const videoId =
        m.playlistItemData?.videoId ||
        m.overlay?.musicItemThumbnailOverlayRenderer?.content?.musicPlayButtonRenderer?.playNavigationEndpoint?.watchEndpoint?.videoId;
      if (!videoId) continue;

      const flex = m.flexColumns || [];
      const title = flex[0]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.map((r) => r.text).join('') || '';
      const artist = flex[1]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.map((r) => r.text).join('') || 'YouTube Music';
      const durText = m.fixedColumns?.[0]?.musicResponsiveListItemFixedColumnRenderer?.text?.runs?.[0]?.text || '';
      const duration = parseDurationText(durText);
      const thumbs = m.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails || [];
      let thumbnail = thumbs[thumbs.length - 1]?.url || `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`;
      if (thumbnail.includes('lh3.googleusercontent.com') || thumbnail.includes('yt3.ggpht.com')) {
        thumbnail = thumbnail.replace(/=w\d+-h\d+[^&]*/i, '=w544-h544-l90-rj');
      }
      if (title) out.push({ videoId, title, channel: artist, duration, thumbnail });
      if (out.length >= maxResults) break;
    }
    return out;
  } catch (err) {
    console.warn('[YTM CHART FALLBACK]', browseId, err.message);
    return [];
  }
};

const getDynamicQuery = (type, forceFresh = false) => {
  const yr = new Date().getFullYear();
  const variants = {
    trending: [
      `trending music ${yr} latest hits`,
      `viral hit songs ${yr} new music`,
      `top trending songs ${yr} official audio`,
    ],
    hindiTop: [
      `latest hindi songs ${yr} bollywood hits`,
      `new bollywood songs ${yr} superhits`,
      `top hindi tracks ${yr} trending`,
    ],
    englishTop: [
      `top english songs ${yr} billboard hot 100`,
      `latest english pop hits ${yr}`,
      `trending english songs ${yr} global top`,
    ],
    punjabi: [
      `latest punjabi songs ${yr} trending`,
      `new punjabi hits ${yr} top tracks`,
      `punjabi chartbusters ${yr} songs`,
    ],
    romantic: [
      `arijit singh romantic hindi songs`,
      `latest hindi romantic love songs ${yr}`,
      `bollywood soulful love songs`,
    ],
    party: [
      `bollywood party dance songs ${yr}`,
      `yo yo honey singh badshah party hits`,
      `punjabi bollywood club dance hits`,
    ],
  };
  const list = variants[type] || [];
  if (!list.length) return '';
  const idx = forceFresh
    ? Math.floor(Math.random() * list.length)
    : Math.floor(Date.now() / (2 * 3600 * 1000)) % list.length;
  return list[idx];
};

const PLAYLIST_TYPES = ['trending', 'hindiTop', 'englishTop', 'punjabi', 'romantic', 'party'];

const fetchFeedForType = async (type, maxResults = 20, forceFresh = false) => {
  const chartId = YTM_CHART_PLAYLISTS[type];
  if (chartId) {
    const chartTracks = await fetchYtMusicChartPlaylist(chartId, maxResults);
    if (chartTracks.length > 0) return chartTracks;
  }
  const query = getDynamicQuery(type, forceFresh);
  return youtubeSearch(query, { maxResults, videoCategoryId: '10' });
};

const getPlaylist = async (req, res) => {
  try {
    const { type } = req.params;
    const forceFresh = req.query.fresh === '1';

    if (!PLAYLIST_TYPES.includes(type)) {
      return res.status(400).json({ error: 'Invalid playlist type' });
    }

    const cacheKey = `ytm_feed_v1_${type}`;
    if (!forceFresh) {
      const cached = await sql`
        SELECT results, created_at 
        FROM playlist_cache 
        WHERE playlist_type = ${cacheKey}
        AND created_at > NOW() - INTERVAL '2 hours'
        LIMIT 1
      `;

      if (cached.length > 0 && Array.isArray(cached[0].results) && cached[0].results.length > 0) {
        return res.json({
          results: cached[0].results,
          cached: true,
          type,
        });
      }
    }

    const results = await fetchFeedForType(type, 20, forceFresh);

    if (results.length > 0) {
      await sql`
        INSERT INTO playlist_cache (playlist_type, results, created_at)
        VALUES (${cacheKey}, ${JSON.stringify(results)}, NOW())
        ON CONFLICT (playlist_type) 
        DO UPDATE SET results = ${JSON.stringify(results)}, created_at = NOW()
      `;
    }

    res.json({ results, cached: false, type });
  } catch (err) {
    console.error('[PLAYLIST ERROR]', err.message);
    res.status(500).json({ error: err.message });
  }
};

const getAllPlaylists = async (req, res) => {
  try {
    const forceFresh = req.query.fresh === '1';
    const results = {};

    await Promise.all(
      PLAYLIST_TYPES.map(async (type) => {
        const cacheKey = `ytm_feed_v1_${type}`;
        if (!forceFresh) {
          const cached = await sql`
            SELECT results 
            FROM playlist_cache 
            WHERE playlist_type = ${cacheKey}
            AND created_at > NOW() - INTERVAL '2 hours'
            LIMIT 1
          `;
          if (cached.length > 0 && Array.isArray(cached[0].results) && cached[0].results.length > 0) {
            results[type] = cached[0].results.slice(0, 6);
            return;
          }
        }

        const data = await fetchFeedForType(type, 20, forceFresh);
        if (data.length > 0) {
          await sql`
            INSERT INTO playlist_cache (playlist_type, results, created_at)
            VALUES (${cacheKey}, ${JSON.stringify(data)}, NOW())
            ON CONFLICT (playlist_type) 
            DO UPDATE SET results = ${JSON.stringify(data)}, created_at = NOW()
          `;
        }
        results[type] = data.slice(0, 6);
      })
    );

    res.json(results);
  } catch (err) {
    console.error('[ALL PLAYLISTS ERROR]', err.message);
    res.status(500).json({ error: err.message });
  }
};

module.exports = { getPlaylist, getAllPlaylists };
