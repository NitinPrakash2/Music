const { Pool } = require('pg');

const pool = new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: { rejectUnauthorized: false },
  max: 10,
  idleTimeoutMillis: 30000,
  connectionTimeoutMillis: 10000,
});

pool.on('error', (err) => {
  console.error('[DB POOL ERROR]', err.message);
});

const sql = async (strings, ...values) => {
  let text = strings[0];
  for (let i = 0; i < values.length; i++) {
    text += `$${i + 1}${strings[i + 1]}`;
  }
  const res = await pool.query(text, values);
  return res.rows;
};

const initDB = async () => {
  await sql`
    CREATE TABLE IF NOT EXISTS users (
      id         SERIAL PRIMARY KEY,
      name       TEXT NOT NULL,
      email      TEXT UNIQUE NOT NULL,
      password   TEXT NOT NULL,
      created_at TIMESTAMP DEFAULT NOW()
    )
  `;
  await sql`CREATE TABLE IF NOT EXISTS search_cache (id SERIAL PRIMARY KEY, query TEXT UNIQUE NOT NULL, results JSONB NOT NULL, created_at TIMESTAMP DEFAULT NOW())`;
  await sql`CREATE TABLE IF NOT EXISTS audio_cache (video_id TEXT PRIMARY KEY, audio_b64 TEXT NOT NULL, created_at TIMESTAMP DEFAULT NOW())`;
  await sql`CREATE TABLE IF NOT EXISTS playlist_cache (playlist_type TEXT PRIMARY KEY, results JSONB NOT NULL, created_at TIMESTAMP DEFAULT NOW())`;
  await sql`CREATE TABLE IF NOT EXISTS lyrics_cache (video_id TEXT PRIMARY KEY, data JSONB NOT NULL, created_at TIMESTAMP DEFAULT NOW())`;
  await sql`CREATE TABLE IF NOT EXISTS search_history (id SERIAL PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, query TEXT NOT NULL, searched_at TIMESTAMP DEFAULT NOW())`;
  await sql`CREATE TABLE IF NOT EXISTS liked_songs (id SERIAL PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, video_id TEXT NOT NULL, title TEXT NOT NULL, thumbnail TEXT NOT NULL, channel TEXT NOT NULL, liked_at TIMESTAMP DEFAULT NOW(), UNIQUE(user_id, video_id))`;
  await sql`CREATE TABLE IF NOT EXISTS user_playlists (id SERIAL PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, name TEXT NOT NULL, created_at TIMESTAMP DEFAULT NOW())`;
  await sql`CREATE TABLE IF NOT EXISTS user_playlist_songs (id SERIAL PRIMARY KEY, playlist_id INTEGER NOT NULL REFERENCES user_playlists(id) ON DELETE CASCADE, video_id TEXT NOT NULL, title TEXT NOT NULL, thumbnail TEXT NOT NULL, channel TEXT NOT NULL, added_at TIMESTAMP DEFAULT NOW(), UNIQUE(playlist_id, video_id))`;
  console.log('[DB] Tables ready');
};

module.exports = { sql, initDB };
