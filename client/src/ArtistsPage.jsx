import { useState, useMemo, useEffect } from 'react'
import { Mic2, Play, Shuffle, Loader2, Heart, AudioLines, Search } from 'lucide-react'
import { getCachedDuration, useMissingDurations } from './format'
import SuggestBar from './SuggestBar'

const API = import.meta.env.VITE_API_URL || ''

const CURATED_ARTISTS = [
  'Arijit Singh',
  'A.R. Rahman',
  'Pritam',
  'Shreya Ghoshal',
  'Diljit Dosanjh',
  'Anirudh Ravichander',
  'Atif Aslam',
  'Sid Sriram',
  'AP Dhillon',
  'The Weeknd',
]

const LABEL_RE = /(official|music|records|company|production|series|yrf|sony|zee|tips|speed|vibe|lyrics|beats|superhit|universal|saregama|vevo|studio|audio)/i

export default function ArtistsPage({ recentlyPlayed = [], onPlayTrack, activeItem, isPlaying, liked, onToggleLike }) {
  const [customArtists, setCustomArtists] = useState(() => {
    try { return JSON.parse(localStorage.getItem('rx_custom_artists') || '[]') } catch { return [] }
  })
  const [artistInput, setArtistInput] = useState('')
  const [artistThumbs, setArtistThumbs] = useState({})

  const artists = useMemo(() => {
    const list = []
    const seen = new Set()
    for (const name of customArtists) {
      if (name && !seen.has(name.toLowerCase())) {
        seen.add(name.toLowerCase())
        list.push(name)
      }
    }
    for (const name of CURATED_ARTISTS) {
      if (!seen.has(name.toLowerCase())) {
        seen.add(name.toLowerCase())
        list.push(name)
      }
    }
    for (const item of recentlyPlayed) {
      const ch = (item?.channel || '').replace(/\s*-\s*Topic$/i, '').trim()
      if (ch && ch.length <= 24 && !seen.has(ch.toLowerCase()) && !LABEL_RE.test(ch)) {
        seen.add(ch.toLowerCase())
        list.push(ch)
      }
    }
    return list.slice(0, 4)
  }, [recentlyPlayed, customArtists])

  const [selected, setSelected] = useState(artists[0] || 'Arijit Singh')
  const [tracks, setTracks] = useState([])
  const [loading, setLoading] = useState(false)

  useMissingDurations(tracks)

  useEffect(() => {
    let cancelled = false
    artists.forEach(async (name) => {
      if (artistThumbs[name]) return
      const imgKey = `rx_artist_img_${name.toLowerCase()}`
      try {
        const cachedImg = sessionStorage.getItem(imgKey)
        if (cachedImg) {
          if (!cancelled) setArtistThumbs(prev => ({ ...prev, [name]: cachedImg }))
          return
        }
      } catch {}

      try {
        const wikiRes = await fetch(`https://en.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(name)}`)
        if (wikiRes.ok) {
          const wikiData = await wikiRes.json()
          const src = wikiData?.thumbnail?.source
          if (src) {
            try { sessionStorage.setItem(imgKey, src) } catch {}
            if (!cancelled) setArtistThumbs(prev => ({ ...prev, [name]: src }))
            return
          }
        }
      } catch {}

      try {
        const res = await fetch(`${API}/api/search?q=${encodeURIComponent(`${name} best songs`)}`)
        const data = await res.json()
        const list = data.results || []
        const thumb = list[0]?.thumbnail
        if (list.length > 0) {
          try { sessionStorage.setItem(`rx_artist_${name.toLowerCase()}`, JSON.stringify(list)) } catch {}
        }
        if (thumb) {
          try { sessionStorage.setItem(imgKey, thumb) } catch {}
          if (!cancelled) setArtistThumbs(prev => ({ ...prev, [name]: thumb }))
        }
      } catch {}
    })
    return () => { cancelled = true }
  }, [artists])

  const handleArtistSelect = (name) => {
    setCustomArtists(prev => {
      const next = [name, ...prev.filter(x => x.toLowerCase() !== name.toLowerCase())].slice(0, 4)
      try { localStorage.setItem('rx_custom_artists', JSON.stringify(next)) } catch {}
      return next
    })
    setArtistInput('')
    loadArtist(name)
  }

  const loadArtist = async (name) => {
    setSelected(name)
    const cacheKey = `rx_artist_${name.toLowerCase()}`
    try {
      const cached = sessionStorage.getItem(cacheKey)
      if (cached) {
        const list = JSON.parse(cached)
        if (Array.isArray(list) && list.length > 0) {
          setTracks(list)
          return
        }
      }
    } catch {}

    setLoading(true)
    try {
      const res = await fetch(`${API}/api/search?q=${encodeURIComponent(`${name} best songs`)}`)
      const data = await res.json()
      const list = data.results || []
      setTracks(list)
      if (list.length > 0) {
        try { sessionStorage.setItem(cacheKey, JSON.stringify(list)) } catch {}
      }
    } catch {}
    setLoading(false)
  }

  useEffect(() => {
    if (selected) loadArtist(selected)
  }, [])

  const handleShuffle = () => {
    if (!tracks.length) return
    const shuffled = [...tracks].sort(() => Math.random() - 0.5)
    onPlayTrack(shuffled[0], shuffled)
  }

  return (
    <div className="collection-page">
      <div className="collection-hero">
        <div className="collection-hero-left">
          <div className="collection-icon-glass">
            <Mic2 size={20} color="#ffffff" />
          </div>
          <div className="collection-meta">
            <h1 className="collection-title">{selected || 'Artists'}</h1>
            <p className="collection-sub">Best of Artist · {tracks.length} tracks</p>
          </div>
        </div>
        {tracks.length > 0 && (
          <div className="collection-actions">
            <button className="collection-play-btn" onClick={() => onPlayTrack(tracks[0], tracks)}>
              <Play size={13} fill="currentColor" /> Play All
            </button>
            <button className="collection-pill-btn" onClick={handleShuffle}>
              <Shuffle size={13} /> Shuffle
            </button>
          </div>
        )}
      </div>

      <SuggestBar
        value={artistInput}
        onChange={setArtistInput}
        onSelect={handleArtistSelect}
        placeholder="Search any artist (e.g. Rahat Fateh Ali Khan, KK, Ed Sheeran)..."
        buttonLabel="Find"
        icon={Search}
      />

      <div className="collection-strip">
        {artists.map((name) => {
          const isCur = selected === name
          const thumb = artistThumbs[name]
          return (
            <div
              key={name}
              className="collection-capsule"
              onClick={() => loadArtist(name)}
              style={{
                flex: '1 0 205px',
                minWidth: 205,
                borderRadius: 16,
                padding: '12px 14px',
                background: isCur
                  ? 'linear-gradient(180deg, rgba(255,255,255,0.13) 0%, rgba(20,22,26,0.52) 100%)'
                  : 'linear-gradient(180deg, rgba(255,255,255,0.06) 0%, rgba(18,20,24,0.46) 100%)',
                backdropFilter: 'blur(20px) saturate(200%)',
                WebkitBackdropFilter: 'blur(20px) saturate(200%)',
                cursor: 'pointer',
                border: isCur ? '1px solid rgba(255,255,255,0.3)' : '1px solid rgba(255,255,255,0.1)',
                boxShadow: isCur
                  ? 'inset 0 1px 0 rgba(255,255,255,0.32), 0 10px 28px rgba(0,0,0,0.42)'
                  : 'inset 0 1px 0 rgba(255,255,255,0.14)',
                display: 'flex',
                alignItems: 'center',
                gap: 12,
                transition: 'transform 0.25s cubic-bezier(0.22,1,0.36,1), border-color 0.2s ease, background 0.2s ease',
              }}
              onMouseEnter={e => { e.currentTarget.style.transform = 'translateY(-2px)'; if (!isCur) e.currentTarget.style.borderColor = 'rgba(255,255,255,0.2)' }}
              onMouseLeave={e => { e.currentTarget.style.transform = 'translateY(0)'; if (!isCur) e.currentTarget.style.borderColor = 'rgba(255,255,255,0.1)' }}
            >
              <div className="collection-capsule-thumb round" style={{
                width: 46, height: 46, borderRadius: '50%', overflow: 'hidden', flexShrink: 0,
                background: '#121314', border: isCur ? '2px solid rgba(255,255,255,0.65)' : '1px solid rgba(255,255,255,0.14)',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                {thumb ? (
                  <img src={thumb} alt={name} style={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }} />
                ) : (
                  <span style={{ fontSize: 15, fontWeight: 800, color: isCur ? '#ffffff' : '#a1a1aa' }}>
                    {name[0]?.toUpperCase()}
                  </span>
                )}
              </div>
              <div style={{ flex: 1, minWidth: 0 }}>
                <div className="collection-capsule-title" style={{ fontSize: 14, fontWeight: 700, color: isCur ? '#fff' : '#f4f4f5', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis', textTransform: 'capitalize' }}>
                  {name}
                </div>
                <div className="collection-capsule-sub" style={{ fontSize: 11.5, color: '#8b9199', marginTop: 2 }}>Artist</div>
              </div>
            </div>
          )
        })}
      </div>

      {loading ? (
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 48, color: '#1ed760' }}>
          <Loader2 size={28} className="spin" />
        </div>
      ) : (
        <div className="collection-panel">
          <div className="collection-table-head">
            <span style={{ width: 24, textAlign: 'center' }}>#</span>
            <span style={{ flex: 1 }}>Top Songs · {selected}</span>
            <span style={{ width: 64, textAlign: 'right' }}></span>
          </div>
          {tracks.map((song, idx) => {
            const active = activeItem?.videoId === song.videoId
            const dur = getCachedDuration(song.videoId, song.duration)
            return (
              <div
                key={song.videoId}
                className={`collection-row${active ? ' active' : ''}`}
                onClick={() => onPlayTrack(song, tracks)}
              >
                <span className="collection-row-num">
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
