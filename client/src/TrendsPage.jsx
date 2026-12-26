import { useState, useEffect } from 'react'
import { Flame, Play, Shuffle, Loader2, Heart, AudioLines } from 'lucide-react'
import { getCachedDuration, useMissingDurations } from './format'

const API = import.meta.env.VITE_API_URL || ''

const TABS = [
  { key: 'trending', label: 'Top Hits' },
  { key: 'hindiTop', label: 'Hindi' },
  { key: 'englishTop', label: 'English' },
  { key: 'punjabi', label: 'Punjabi' },
  { key: 'romantic', label: 'Romantic' },
  { key: 'party', label: 'Party' },
]

export default function TrendsPage({ onPlayTrack, activeItem, isPlaying, liked, onToggleLike }) {
  const [tab, setTab] = useState('trending')
  const [songs, setSongs] = useState([])
  const [loading, setLoading] = useState(true)

  useMissingDurations(songs)

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    fetch(`${API}/api/playlists/${tab}`)
      .then((r) => r.json())
      .then((d) => {
        if (!cancelled) {
          setSongs(d.results || [])
          setLoading(false)
        }
      })
      .catch(() => {
        if (!cancelled) setLoading(false)
      })
    return () => { cancelled = true }
  }, [tab])

  const handleShuffle = () => {
    if (!songs.length) return
    const shuffled = [...songs].sort(() => Math.random() - 0.5)
    onPlayTrack(shuffled[0], shuffled)
  }

  return (
    <div className="collection-page">
      <div className="collection-hero">
        <div className="collection-hero-left">
          <div className="collection-icon-glass">
            <Flame size={20} color="#ffffff" />
          </div>
          <div className="collection-meta">
            <h1 className="collection-title">Trending Charts</h1>
            <p className="collection-sub">{TABS.find(t => t.key === tab)?.label} · {songs.length} tracks</p>
          </div>
        </div>
        {songs.length > 0 && (
          <div className="collection-actions">
            <button className="collection-play-btn" onClick={() => onPlayTrack(songs[0], songs)}>
              <Play size={13} fill="currentColor" /> Play All
            </button>
            <button className="collection-pill-btn" onClick={handleShuffle}>
              <Shuffle size={13} /> Shuffle
            </button>
          </div>
        )}
      </div>

      <div className="collection-tabs">
        {TABS.map((t) => (
          <button
            key={t.key}
            type="button"
            onClick={() => setTab(t.key)}
            className={`collection-pill-btn${tab === t.key ? ' active' : ''}`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {loading ? (
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 48, color: '#1ed760' }}>
          <Loader2 size={28} className="spin" />
        </div>
      ) : (
        <div className="collection-panel">
          <div className="collection-table-head">
            <span style={{ width: 24, textAlign: 'center' }}>#</span>
            <span style={{ flex: 1 }}>Chart Track</span>
            <span style={{ width: 64, textAlign: 'right' }}></span>
          </div>
          {songs.map((song, idx) => {
            const active = activeItem?.videoId === song.videoId
            const dur = getCachedDuration(song.videoId, song.duration)
            return (
              <div
                key={song.videoId}
                className={`collection-row${active ? ' active' : ''}`}
                onClick={() => onPlayTrack(song, songs)}
              >
                <span className="collection-row-num" style={{ color: idx < 3 && !active ? '#ffffff' : undefined, fontWeight: idx < 3 ? 700 : undefined }}>
                  {active && isPlaying ? <AudioLines size={15} /> : idx + 1}
                </span>
                <img src={song.thumbnail} alt="" className="collection-row-thumb" />
                <div className="collection-row-meta">
                  <div className="collection-row-title">{song.title}</div>
                  <div className="collection-row-ch">{song.channel}</div>
                </div>
                {dur && (
                  <span style={{ fontSize: 12, fontWeight: 600, color: '#71717a', fontVariantNumeric: 'tabular-nums', flexShrink: 0 }}>
                    {dur}
                  </span>
                )}
                <button
                  type="button"
                  style={{ background: 'none', border: 'none', padding: 6, cursor: 'pointer', color: liked[song.videoId] ? '#1ed760' : '#71717a', display: 'flex', alignItems: 'center', flexShrink: 0 }}
                  onClick={e => { e.stopPropagation(); onToggleLike(e, song.videoId, song) }}
                >
                  <Heart size={16} fill={liked[song.videoId] ? '#1ed760' : 'none'} />
                </button>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
