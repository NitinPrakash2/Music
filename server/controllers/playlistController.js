const { sql } = require('../db');
const { youtubeSearch } = require('../utils/youtubeSearch');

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
      `romantic love songs ${yr} latest`,
      `latest hindi romantic songs ${yr}`,
      `new love songs ${yr} soulful hits`,
    ],
    party: [
      `party songs ${yr} dance hits`,
      `bollywood party anthems ${yr} latest`,
      `club dance hit songs ${yr}`,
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

const fetchFromYouTube = async (query, maxResults = 20) => {
  return youtubeSearch(query, { maxResults, videoCategoryId: '10' });
};

const getPlaylist = async (req, res) => {
  try {
    const { type } = req.params;
    const forceFresh = req.query.fresh === '1';

    if (!PLAYLIST_TYPES.includes(type)) {
      return res.status(400).json({ error: 'Invalid playlist type' });
    }

    if (!forceFresh) {
      const cached = await sql`
        SELECT results, created_at 
        FROM playlist_cache 
        WHERE playlist_type = ${type}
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

    const query = getDynamicQuery(type, forceFresh);
    const results = await fetchFromYouTube(query, 20);

    if (results.length > 0) {
      await sql`
        INSERT INTO playlist_cache (playlist_type, results, created_at)
        VALUES (${type}, ${JSON.stringify(results)}, NOW())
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
        if (!forceFresh) {
          const cached = await sql`
            SELECT results 
            FROM playlist_cache 
            WHERE playlist_type = ${type}
            AND created_at > NOW() - INTERVAL '2 hours'
            LIMIT 1
          `;
          if (cached.length > 0 && Array.isArray(cached[0].results) && cached[0].results.length > 0) {
            results[type] = cached[0].results.slice(0, 6);
            return;
          }
        }

        const query = getDynamicQuery(type, forceFresh);
        const data = await fetchFromYouTube(query, 6);
        if (data.length > 0) {
          await sql`
            INSERT INTO playlist_cache (playlist_type, results, created_at)
            VALUES (${type}, ${JSON.stringify(data)}, NOW())
            ON CONFLICT (playlist_type) 
            DO UPDATE SET results = ${JSON.stringify(data)}, created_at = NOW()
          `;
        }
        results[type] = data;
      })
    );

    res.json(results);
  } catch (err) {
    console.error('[ALL PLAYLISTS ERROR]', err.message);
    res.status(500).json({ error: err.message });
  }
};

module.exports = { getPlaylist, getAllPlaylists };
