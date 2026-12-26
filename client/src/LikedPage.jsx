import { useState, useEffect } from 'react'
import { Loader2, Heart, AudioLines, Play, Shuffle } from 'lucide-react'
import { apiFetch } from './api'
import { getCachedDuration, useMissingDurations } from './format'

const decodeHtml = (s = '') => s.replace(/&amp;/g, '&').replace(/&#39;/g, "'").replace(/&quot;/g, '"')

export default function LikedPage({ onPlayTrack, activeItem, isPlaying, liked, onToggleLike, navigate }) {
  const [songs, setSongs] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    apiFetch('/api/liked/songs').then(r => r.json()).then(d => { setSongs(d.songs || []); setLoading(false) }).catch(() => setLoading(false))
  }, [])

  useEffect(() => {
    setSongs(prev => prev.filter(s => liked[s.video_id]))
  }, [liked])

  useMissingDurations(songs)

  const toTrack = s => ({ videoId: s.video_id, title: decodeHtml(s.title), thumbnail: s.thumbnail, channel: decodeHtml(s.channel) })

  const handlePlayAll = () => {
    if (!songs.length) return
    const list = songs.map(toTrack)
    onPlayTrack(list[0], list)
  }

  const handleShuffle = () => {
    if (!songs.length) return
    const list = [...songs].sort(() => Math.random() - 0.5).map(toTrack)
    onPlayTrack(list[0], list)
  }

  if (loading) {
    return (
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', height: '50vh' }}>
        <Loader2 size={38} className="spin" style={{ color: '#1ed760' }} />
      </div>
    )
  }

  return (
    <div className="collection-page">
      <div className="collection-hero">
        <div className="collection-hero-left">
          <div className="collection-icon-glass">
            <Heart size={20} color="#ffffff" />
          </div>
          <div className="collection-meta">
            <h1 className="collection-title">Liked Songs</h1>
            <p className="collection-sub">{songs.length} song{songs.length !== 1 ? 's' : ''}</p>
          </div>
        </div>

        {songs.length > 0 && (
          <div className="collection-actions">
            <button className="collection-play-btn" onClick={handlePlayAll}>
              <Play size={13} fill="currentColor" /> Play All
            </button>
            <button className="collection-pill-btn" onClick={handleShuffle}>
              <Shuffle size={13} /> Shuffle
            </button>
          </div>
        )}
      </div>

      {songs.length === 0 ? (
        <div className="collection-panel" style={{ padding: '64px 20px', textAlign: 'center', color: '#71717a' }}>
          <Heart size={44} style={{ color: '#27272a', margin: '0 auto 12px' }} />
          <p style={{ fontSize: 15, fontWeight: 600, color: '#d4d4d8' }}>No liked songs yet</p>
          <p style={{ fontSize: 13, marginTop: 4 }}>Like songs to build your collection</p>
        </div>
      ) : (
        <div className="collection-panel">
          <div className="collection-table-head">
            <span style={{ width: 24, textAlign: 'center' }}>#</span>
            <span style={{ flex: 1 }}>Title</span>
            <span style={{ width: 36, textAlign: 'right' }}></span>
          </div>
          {songs.map((song, idx) => {
            const active = activeItem?.videoId === song.video_id
            const title = decodeHtml(song.title)
            const channel = decodeHtml(song.channel)
            return (
              <div
                key={song.video_id}
                className={`collection-row${active ? ' active' : ''}`}
                onClick={() => onPlayTrack(toTrack(song), songs.map(toTrack))}
              >
                <span className="collection-row-num">
                  {active && isPlaying ? <AudioLines size={15} /> : idx + 1}
                </span>
                <img src={song.thumbnail} alt="" className="collection-row-thumb" />
                <div className="collection-row-meta">
                  <div className="collection-row-title">{title}</div>
                  <div className="collection-row-ch">{channel}</div>
                </div>
                {getCachedDuration(song.video_id, song.duration) && (
                  <span style={{ fontSize: 12, fontWeight: 600, color: '#71717a', fontVariantNumeric: 'tabular-nums', flexShrink: 0 }}>
                    {getCachedDuration(song.video_id, song.duration)}
                  </span>
                )}
                <button
                  type="button"
                  style={{ background: 'none', border: 'none', padding: 6, cursor: 'pointer', color: '#1ed760', display: 'flex', alignItems: 'center', flexShrink: 0 }}
                  onClick={e => onToggleLike(e, song.video_id, toTrack(song))}
                  aria-label="Unlike"
                >
                  <Heart size={17} fill="#1ed760" />
                </button>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
