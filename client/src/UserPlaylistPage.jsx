import { useState, useEffect } from 'react'
import { Loader2, ListMusic, Play, Shuffle, Repeat, AudioLines, Pause, MinusCircle } from 'lucide-react'
import { apiFetch } from './api'
import { usePlaylists } from './PlaylistContext'
import { getCachedDuration, useMissingDurations } from './format'

const decodeHtml = (s = '') => s.replace(/&amp;/g, '&').replace(/&#39;/g, "'").replace(/&quot;/g, '"')

export default function UserPlaylistPage({ playlistId, onPlayTrack, onSetQueue, onSetRepeat, activeItem, isPlaying, navigate }) {
  const { playlists, removeSong } = usePlaylists()
  const [songs, setSongs] = useState([])
  const [loading, setLoading] = useState(true)
  const [loop, setLoop] = useState(false)

  const playlist = playlists.find(p => String(p.id) === String(playlistId)) || null

  useEffect(() => {
    apiFetch(`/api/user-playlists/${playlistId}/songs`)
      .then(r => r.json())
      .then(d => { setSongs(d.songs || []); setLoading(false) })
      .catch(() => setLoading(false))
  }, [playlistId])

  const toTrack = s => ({ videoId: s.video_id, title: decodeHtml(s.title), thumbnail: s.thumbnail, channel: decodeHtml(s.channel) })

  useEffect(() => {
    if (!songs.length) return
    onSetQueue(songs.map(toTrack))
  }, [songs])

  const handlePlay = (song) => {
    onSetQueue(songs.map(toTrack))
    onPlayTrack(toTrack(song))
  }

  const handlePlayAll = () => {
    if (!songs.length) return
    const mapped = songs.map(toTrack)
    onSetQueue(mapped)
    onPlayTrack(mapped[0])
  }

  const handleShuffle = () => {
    if (!songs.length) return
    const shuffled = [...songs].sort(() => Math.random() - 0.5).map(toTrack)
    onSetQueue(shuffled)
    onPlayTrack(shuffled[0])
  }

  const toggleLoop = () => {
    const next = !loop
    setLoop(next)
    onSetRepeat(next ? 'all' : 'off')
  }

  const handleRemove = async (e, videoId) => {
    e.stopPropagation()
    await removeSong(Number(playlistId), videoId)
    setSongs(prev => prev.filter(s => s.video_id !== videoId))
  }

  const activeIdx = songs.findIndex(s => s.video_id === activeItem?.videoId)
  const isThisPlaylistActive = activeIdx !== -1
  useMissingDurations(songs)

  if (loading) {
    return (
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', height: '50vh' }}>
        <Loader2 size={38} className="spin" style={{ color: '#1ed760' }} />
      </div>
    )
  }
  if (!playlist) {
    return (
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', height: '50vh', color: '#71717a' }}>
        <p>Playlist not found</p>
      </div>
    )
  }

  return (
    <div className="collection-page">
      <div className="collection-hero">
        <div className="collection-hero-left">
          <div className="collection-cover">
            {songs.length >= 4 ? (
              <div className="collection-collage">
                {songs.slice(0, 4).map(s => <img key={s.video_id} src={s.thumbnail} alt="" />)}
              </div>
            ) : songs[0]?.thumbnail ? (
              <img src={songs[0].thumbnail} alt="" />
            ) : (
              <ListMusic size={20} color="#1ed760" />
            )}
          </div>

          <div className="collection-meta">
            <h1 className="collection-title">{playlist.name}</h1>
            <p className="collection-sub">
              {songs.length} song{songs.length !== 1 ? 's' : ''}
              {isThisPlaylistActive ? ` · Playing ${activeIdx + 1} of ${songs.length}` : ''}
              {loop ? ' · Looping' : ''}
            </p>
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
            <button className={`collection-pill-btn${loop ? ' active' : ''}`} onClick={toggleLoop}>
              <Repeat size={13} /> {loop ? 'Loop On' : 'Loop'}
            </button>
          </div>
        )}
      </div>

      {songs.length === 0 ? (
        <div className="collection-panel" style={{ padding: '64px 20px', textAlign: 'center', color: '#71717a' }}>
          <ListMusic size={44} style={{ color: '#27272a', margin: '0 auto 12px' }} />
          <p style={{ fontSize: 15, fontWeight: 600, color: '#d4d4d8' }}>No songs yet</p>
          <p style={{ fontSize: 13, marginTop: 4 }}>Add songs from the home page or search</p>
        </div>
      ) : (
        <div className="collection-panel">
          <div className="collection-table-head">
            <span style={{ width: 24, textAlign: 'center' }}>#</span>
            <span style={{ flex: 1 }}>Title</span>
            <span style={{ width: 52, textAlign: 'right' }}></span>
          </div>
          {songs.map((song, idx) => {
            const active = activeItem?.videoId === song.video_id
            const isNext = isThisPlaylistActive && !active && idx === (activeIdx + 1) % songs.length
            const title = decodeHtml(song.title)
            const channel = decodeHtml(song.channel)
            return (
              <div
                key={song.video_id}
                className={`collection-row${active ? ' active' : ''}`}
                onClick={() => handlePlay(song)}
              >
                <span className="collection-row-num">
                  {active && isPlaying ? <AudioLines size={15} /> : active ? <Pause size={15} /> : idx + 1}
                </span>
                <img src={song.thumbnail} alt="" className="collection-row-thumb" />
                <div className="collection-row-meta">
                  <div className="collection-row-title">{title}</div>
                  <div className="collection-row-ch">{channel}</div>
                </div>
                {isNext && (
                  <span style={{ fontSize: 11, fontWeight: 600, color: '#1ed760', flexShrink: 0, marginRight: 4 }}>Next</span>
                )}
                {getCachedDuration(song.video_id, song.duration) && (
                  <span style={{ fontSize: 12, fontWeight: 600, color: '#71717a', fontVariantNumeric: 'tabular-nums', flexShrink: 0 }}>
                    {getCachedDuration(song.video_id, song.duration)}
                  </span>
                )}
                <button
                  type="button"
                  style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#71717a', display: 'flex', alignItems: 'center', padding: 6, borderRadius: 6, transition: 'color 0.15s', flexShrink: 0 }}
                  onClick={e => handleRemove(e, song.video_id)}
                  onMouseEnter={e => e.currentTarget.style.color = '#f87171'}
                  onMouseLeave={e => e.currentTarget.style.color = '#71717a'}
                  aria-label="Remove from playlist"
                >
                  <MinusCircle size={17} />
                </button>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
