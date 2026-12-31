import { useState, useEffect } from 'react'
import { Heart, AudioLines, Play, Shuffle, Plus, ListMusic, Trash2, ChevronRight, ChevronDown } from 'lucide-react'
import { apiFetch } from './api'
import { usePlaylists } from './PlaylistContext'
import { getCachedDuration, useMissingDurations } from './format'
import { SkeletonRows } from './Skeleton'

const decodeHtml = (s = '') => s.replace(/&amp;/g, '&').replace(/&#39;/g, "'").replace(/&quot;/g, '"')

export default function LikedPage({ onPlayTrack, activeItem, isPlaying, liked, onToggleLike, navigate }) {
  const [songs, setSongs] = useState([])
  const [loading, setLoading] = useState(true)
  const { playlists, loaded, fetchPlaylists, createPlaylist, deletePlaylist } = usePlaylists()
  const [showNew, setShowNew] = useState(false)
  const [newName, setNewName] = useState('')
  const [creating, setCreating] = useState(false)
  const [likedOpen, setLikedOpen] = useState(false)

  useEffect(() => {
    if (!loaded) fetchPlaylists()
    apiFetch('/api/liked/songs').then(r => r.json()).then(d => { setSongs(d.songs || []); setLoading(false) }).catch(() => setLoading(false))
  }, [])

  const handleCreatePlaylist = async (e) => {
    e.preventDefault()
    if (!newName.trim() || creating) return
    setCreating(true)
    try {
      await createPlaylist(newName.trim())
      setNewName('')
      setShowNew(false)
    } catch {}
    setCreating(false)
  }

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
      <div className="collection-page">
        <SkeletonRows count={7} />
      </div>
    )
  }

  return (
    <div className="collection-page">
      {/* Priority 1: My Playlists */}
      <div style={{ marginBottom: 20 }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 14 }}>
          <div>
            <h1 className="collection-title" style={{ margin: 0 }}>Your Library</h1>
            <p className="collection-sub" style={{ marginTop: 2 }}>{playlists.length} playlist{playlists.length !== 1 ? 's' : ''}</p>
          </div>
          <button
            type="button"
            className="collection-pill-btn"
            onClick={() => setShowNew(v => !v)}
            style={{ padding: '7px 14px', fontSize: 12.5 }}
          >
            <Plus size={14} /> New Playlist
          </button>
        </div>

        {showNew && (
          <form onSubmit={handleCreatePlaylist} style={{ display: 'flex', gap: 8, marginBottom: 14 }}>
            <input
              value={newName}
              onChange={e => setNewName(e.target.value)}
              placeholder="Playlist name..."
              autoFocus
              style={{
                flex: 1, padding: '10px 14px', borderRadius: 12,
                background: 'rgba(255,255,255,0.06)', border: '1px solid rgba(255,255,255,0.16)',
                color: '#fff', fontSize: 13.5, outline: 'none',
              }}
            />
            <button type="submit" className="collection-play-btn" disabled={creating || !newName.trim()} style={{ padding: '9px 18px' }}>
              {creating ? 'Creating...' : 'Create'}
            </button>
          </form>
        )}

        {playlists.length > 0 ? (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {playlists.map(p => (
              <div
                key={p.id}
                onClick={() => navigate(`/my-playlist/${p.id}`)}
                style={{
                  borderRadius: 16,
                  padding: '12px 14px',
                  background: 'linear-gradient(180deg, rgba(255,255,255,0.08) 0%, rgba(18,20,24,0.52) 100%)',
                  border: '1px solid rgba(255,255,255,0.12)',
                  boxShadow: 'inset 0 1px 0 rgba(255,255,255,0.16), 0 8px 20px rgba(0,0,0,0.25)',
                  display: 'flex',
                  alignItems: 'center',
                  gap: 12,
                  cursor: 'pointer',
                }}
              >
                <div className="collection-icon-glass" style={{ width: 46, height: 46, borderRadius: 13 }}>
                  <ListMusic size={20} color="#ffffff" />
                </div>
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div style={{ fontSize: 14.5, fontWeight: 700, color: '#fff', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{p.name}</div>
                  <div style={{ fontSize: 12, color: '#8b9199', marginTop: 2 }}>Playlist · {p.song_count || 0} songs</div>
                </div>
                <button
                  type="button"
                  onClick={e => { e.stopPropagation(); deletePlaylist(p.id) }}
                  style={{ background: 'none', border: 'none', color: '#71717a', padding: 6, cursor: 'pointer', display: 'flex' }}
                  title="Delete playlist"
                >
                  <Trash2 size={15} />
                </button>
                <ChevronRight size={17} style={{ color: '#71717a', flexShrink: 0 }} />
              </div>
            ))}
          </div>
        ) : (
          <div className="collection-panel" style={{ padding: '20px 16px', textAlign: 'center' }}>
            <p style={{ fontSize: 13, color: '#8b9199', margin: 0 }}>No playlists yet — tap + New Playlist to create one.</p>
          </div>
        )}
      </div>

      {/* Liked Songs Container */}
      <div className="collection-panel" style={{ padding: '14px' }}>
        <div
          onClick={() => setLikedOpen(v => !v)}
          style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10, cursor: 'pointer' }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0, flex: 1 }}>
            <div className="collection-icon-glass" style={{ width: 44, height: 44, borderRadius: 12 }}>
              <Heart size={19} color="#ffffff" />
            </div>
            <div style={{ minWidth: 0 }}>
              <div style={{ fontSize: 15, fontWeight: 700, color: '#fff' }}>Liked Songs</div>
              <div style={{ fontSize: 12, color: '#8b9199', marginTop: 1 }}>{songs.length} song{songs.length !== 1 ? 's' : ''}</div>
            </div>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexShrink: 0 }} onClick={e => e.stopPropagation()}>
            {songs.length > 0 && (
              <>
                <button className="collection-play-btn" onClick={handlePlayAll} style={{ padding: '7px 12px', fontSize: 12 }}>
                  <Play size={12} fill="currentColor" /> Play
                </button>
                <button className="collection-pill-btn" onClick={handleShuffle} style={{ padding: '7px 10px' }} title="Shuffle">
                  <Shuffle size={13} />
                </button>
              </>
            )}
            <button
              type="button"
              className="collection-pill-btn"
              onClick={() => setLikedOpen(v => !v)}
              style={{ padding: '7px 8px' }}
              aria-label="Toggle Liked Songs"
            >
              <ChevronDown size={15} style={{ transform: likedOpen ? 'rotate(180deg)' : 'rotate(0deg)', transition: 'transform 0.2s ease' }} />
            </button>
          </div>
        </div>

        {likedOpen && (
          <div style={{ marginTop: 14, borderTop: '1px solid rgba(255,255,255,0.07)', paddingTop: 10 }}>
            {songs.length === 0 ? (
              <div style={{ padding: '24px 12px', textAlign: 'center', color: '#71717a' }}>
                <Heart size={32} style={{ margin: '0 auto 8px', opacity: 0.5 }} />
                <p style={{ fontSize: 13, margin: 0 }}>Songs you like will appear here.</p>
              </div>
            ) : (
              songs.map((song, idx) => {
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
              })
            )}
          </div>
        )}
      </div>
    </div>
  )
}
