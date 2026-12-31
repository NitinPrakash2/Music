const path = require('path');
const fs = require('fs');
require('dotenv').config({
  path: process.env.ENV_PATH || path.join(__dirname, '.env'),
});
const express = require('express');
const cors = require('cors');
const morgan = require('morgan');
const rateLimit = require('express-rate-limit');
const swaggerUi = require('swagger-ui-express');
const swaggerSpec = require('./swagger');
const { initDB, cleanupCaches } = require('./db');

const searchRoute = require('./routes/search');
const streamRoute = require('./routes/stream');
const lyricsRoute = require('./routes/lyrics');
const playlistRoute = require('./routes/playlist');
const searchHistoryRoute = require('./routes/searchHistory');
const searchSuggestionsRoute = require('./routes/searchSuggestions');
const authRoute = require('./routes/auth');
const likedRoute = require('./routes/liked');
const userPlaylistsRoute = require('./routes/userPlaylists');
const recommendationsRoute = require('./routes/recommendations');
const { fetchVideoDurations, fetchRelatedTracks } = require('./utils/youtubeSearch');

const app = express();
const PORT = process.env.PORT || 5000;

app.use(cors({
  origin: (origin, callback) => {
    const allowed = [
      process.env.CLIENT_ORIGIN,
      'http://localhost:5173',
      'https://localhost',
      'http://localhost',
      'capacitor://localhost',
      'https://editor.swagger.io',
      'https://app.swaggerhub.com',
      'https://petstore.swagger.io',
    ].filter(Boolean)
    if (
      !origin ||
      allowed.includes(origin) ||
      origin.startsWith('http://127.0.0.1:') ||
      origin.startsWith('http://localhost:')
    ) {
      return callback(null, true)
    }
    callback(new Error('Not allowed by CORS'))
  },
  methods: ['GET', 'POST', 'DELETE', 'PUT', 'OPTIONS'],
  allowedHeaders: ['Content-Type', 'Authorization', 'X-App-Version'],
  credentials: true,
}));
app.use(morgan(process.env.NODE_ENV === 'production' ? 'combined' : 'dev'));
app.use(express.json());

// Rate limit auth endpoints — 20 attempts per 15 min per IP
const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 20,
  message: { error: 'Too many attempts, please try again later' },
  standardHeaders: true,
  legacyHeaders: false,
});

app.use('/api/auth/login', authLimiter);
app.use('/api/auth/signup', authLimiter);

// Block outdated Android APKs (including old v1 APKs without X-App-Version)
app.use('/api', (req, res, next) => {
  if (req.method === 'OPTIONS' || req.path === '/app-version') return next();
  const origin = req.headers.origin || '';
  const hasAppHeader = req.headers['x-app-version'] !== undefined;
  const isCapacitorApp = origin === 'https://localhost' || origin === 'capacitor://localhost';
  if (!isCapacitorApp && !hasAppHeader) return next();
  try {
    const v = JSON.parse(fs.readFileSync(path.join(__dirname, 'version.json'), 'utf8'));
    const clientVer = Number(req.headers['x-app-version'] || 0);
    if (clientVer < Number(v.minApkVersionCode || 1)) {
      return res.status(426).json({
        error: v.message || 'New update available. Kindly install the updated APK.',
      });
    }
  } catch {}
  next();
});

app.get('/api-docs.json', (_, res) => res.json(swaggerSpec));
app.use('/api-docs', swaggerUi.serve, swaggerUi.setup(swaggerSpec, {
  explorer: true,
  customSiteTitle: 'Relaxify API Docs',
}));

app.use('/api/search', searchRoute);
app.use('/api/stream', streamRoute);
app.use('/api/lyrics', lyricsRoute);
app.use('/api/playlists', playlistRoute);
app.use('/api/search-history', searchHistoryRoute);
app.use('/api/search-suggestions', searchSuggestionsRoute);
app.use('/api/auth', authRoute);
app.use('/api/liked', likedRoute);
app.use('/api/user-playlists', userPlaylistsRoute);
app.use('/api/recommendations', recommendationsRoute);

app.get('/api/durations', async (req, res) => {
  try {
    const raw = String(req.query.ids || '');
    const ids = raw.split(',').map((s) => s.trim()).filter(Boolean).slice(0, 50);
    if (ids.length === 0) return res.json({ durations: {} });
    const durations = await fetchVideoDurations(ids);
    return res.json({ durations });
  } catch (err) {
    return res.status(500).json({ error: err.message, durations: {} });
  }
});

app.get('/api/related', async (req, res) => {
  try {
    const videoId = String(req.query.videoId || '').trim();
    if (!videoId) return res.status(400).json({ error: 'videoId is required', results: [] });
    const title = String(req.query.title || '').trim();
    const channel = String(req.query.channel || '').replace(/\s*-\s*Topic$/i, '').trim();
    const fallbackQuery = channel && !/youtube/i.test(channel) ? `${channel} songs` : title ? `${title} songs` : '';
    const results = await fetchRelatedTracks(videoId, fallbackQuery, title);
    return res.json({ results });
  } catch (err) {
    return res.status(500).json({ error: err.message, results: [] });
  }
});

app.get('/health', (_, res) => res.json({ status: 'ok' }));

app.get('/api/app-version', (_, res) => {
  res.set('Cache-Control', 'no-store');
  try {
    const raw = fs.readFileSync(path.join(__dirname, 'version.json'), 'utf8');
    res.json(JSON.parse(raw));
  } catch {
    res.json({ minApkVersionCode: 1, latestApkVersion: '1.0.0', message: 'Please update Relaxify to the latest version.' });
  }
});

const startServer = ({ port = PORT, staticDir } = {}) => {
  if (staticDir && fs.existsSync(staticDir)) {
    app.use(express.static(staticDir));
    app.use((req, res, next) => {
      if (req.path.startsWith('/api') || req.path === '/health') return next();
      res.sendFile(path.join(staticDir, 'index.html'));
    });
  }

  app.use((err, req, res, _next) => {
    console.error('[UNHANDLED ERROR]', err.message);
    res.status(500).json({ error: 'Internal server error' });
  });

  return new Promise((resolve) => {
    const listenOn = (tryPort) => {
      const server = app.listen(tryPort, '127.0.0.1', () => {
        const addr = server.address();
        const actualPort = typeof addr === 'object' && addr ? addr.port : tryPort;
        console.log(`[SERVER] Running on http://127.0.0.1:${actualPort}`);
        initDB().catch((err) => console.error('[DB INIT WARNING]', err.message));
        resolve({ server, port: actualPort });
      });
      server.on('error', (err) => {
        if (err.code === 'EADDRINUSE' && tryPort !== 0) {
          listenOn(0);
        } else {
          throw err;
        }
      });
    };
    listenOn(port);
  });
};

if (require.main === module) {
  initDB()
    .then(() => {
      cleanupCaches();
      setInterval(cleanupCaches, 6 * 60 * 60 * 1000).unref();
      app.use((err, req, res, _next) => {
        console.error('[UNHANDLED ERROR]', err.message);
        res.status(500).json({ error: 'Internal server error' });
      });
      app.listen(PORT, () => console.log(`[SERVER] Running on http://localhost:${PORT}`));
    })
    .catch((err) => { console.error('[DB INIT FAILED]', err.message); process.exit(1); });
}

module.exports = { app, startServer };
