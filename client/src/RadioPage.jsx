import { useState, useEffect, useMemo } from 'react'
import { Radio, Play, Pause, Shuffle, Loader2, Heart, AudioLines, Search } from 'lucide-react'
import { getCachedDuration, useMissingDurations } from './format'
import SuggestBar from './SuggestBar'

const API = import.meta.env.VITE_API_URL || ''

const STATIONS = [
  { id: 'bollywood-chill', name: 'Bollywood Chill', sub: 'Soft Hindi & soothing vibes', query: 'chill hindi songs acoustic lofi', accent: '#1ed760' },
  { id: 'arijit-radio', name: 'Arijit Radio', sub: 'Non-stop Arijit Singh hits', query: 'arijit singh hit songs mix', accent: '#2dd4bf' },
  { id: 'punjabi-drive', name: 'Punjabi Drive', sub: 'Diljit, AP Dhillon & Karan Aujla', query: 'punjabi latest hit songs drive', accent: '#38bdf8' },
  { id: 'lofi-beats', name: 'Lofi & Late Night', sub: 'Slowed reverb & study beats', query: 'hindi lofi slowed reverb songs', accent: '#a78bfa' },
  { id: 'retro-90s', name: '90s Retro Gold', sub: 'Kumar Sanu, Udit Narayan & Alka', query: '90s bollywood evergreen hit songs', accent: '#fbbf24' },
  { id: 'party-club', name: 'Party Club Mix', sub: 'High energy dance anthems', query: 'bollywood party dance hit songs', accent: '#fb7185' },
  { id: 'global-pop', name: 'Global Pop', sub: 'The Weeknd, Dua Lipa & Top 40', query: 'english pop top hits billboard', accent: '#34d399' },
  { id: 'sufi-soul', name: 'Sufi & Qawwali', sub: 'Nusrat, Rahat & soulful tracks', query: 'sufi bollywood soulful songs', accent: '#60a5fa' },
]

export default function RadioPage({ onPlayTrack, activeItem, isPlaying, liked, onToggleLike }) {
  const [customStations, setCustomStations] = useState(() => {
    try { return JSON.parse(localStorage.getItem('rx_custom_radios') || '[]') } catch { return [] }
  })
  const [radioInput, setRadioInput] = useState('')
  const [stationThumbs, setStationThumbs] = useState({})

  const allStations = useMemo(() => {
    const merged = [...customStations, ...STATIONS]
    const seen = new Set()
    const unique = []
    for (const s of merged) {
      if (!seen.has(s.id)) {
        seen.add(s.id)
        unique.push(s)
      }
    }
    return unique.slice(0, 4)
  }, [customStations])

  const [selected, setSelected] = useState(allStations[0] || STATIONS[0])
  const [tracks, setTracks] = useState([])
  const [loading, setLoading] = useState(true)

  useMissingDurations(tracks)

  useEffect(() => {
    let cancelled = false
    allStations.forEach(async (st) => {
      if (stationThumbs[st.id]) return
      const cacheKey = `rx_radio_${st.id}`
      try {
        const cached = sessionStorage.getItem(cacheKey)
        if (cached) {
          const list = JSON.parse(cached)
          if (list?.[0]?.thumbnail) {
            if (!cancelled) setStationThumbs(prev => ({ ...prev, [st.id]: list[0].thumbnail }))
            return
          }
        }
      } catch {}
      try {
        const res = await fetch(`${API}/api/search?q=${encodeURIComponent(st.query)}`)
        const data = await res.json()
        const list = data.results || []
        if (list.length > 0) {
          try { sessionStorage.setItem(cacheKey, JSON.stringify(list)) } catch {}
          if (!cancelled && list[0]?.thumbnail) {
            setStationThumbs(prev => ({ ...prev, [st.id]: list[0].thumbnail }))
          }
        }
      } catch {}
    })
    return () => { cancelled = true }
  }, [allStations])

  const startStation = async (station, autoplay = true) => {
    setSelected(station)
    const cacheKey = `rx_radio_${station.id}`
    try {
      const cached = sessionStorage.getItem(cacheKey)
      if (cached) {
        const list = JSON.parse(cached)
        if (Array.isArray(list) && list.length > 0) {
          setTracks(list)
          setLoading(false)
          if (list[0]?.thumbnail) setStationThumbs(prev => ({ ...prev, [station.id]: list[0].thumbnail }))
          if (autoplay) onPlayTrack(list[0], list)
          return
        }
      }
    } catch {}

    setLoading(true)
    try {
      const res = await fetch(`${API}/api/search?q=${encodeURIComponent(station.query)}`)
      const data = await res.json()
      const list = data.results || []
      setTracks(list)
      if (list.length > 0) {
        try { sessionStorage.setItem(cacheKey, JSON.stringify(list)) } catch {}
        if (list[0]?.thumbnail) setStationThumbs(prev => ({ ...prev, [station.id]: list[0].thumbnail }))
        if (autoplay) onPlayTrack(list[0], list)
      }
    } catch {}
    setLoading(false)
  }

  useEffect(() => {
    startStation(allStations[0] || STATIONS[0], false)
  }, [])

  const handleCreateRadio = (raw) => {
    const id = `custom-${raw.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`
    const station = {
      id,
      name: raw,
      sub: 'Custom Radio Mix',
      query: `${raw} songs mix`,
      accent: '#1ed760',
    }
    setCustomStations(prev => {
      const next = [station, ...prev.filter(x => x.id !== id)].slice(0, 4)
      try { localStorage.setItem('rx_custom_radios', JSON.stringify(next)) } catch {}
      return next
    })
    setRadioInput('')
    startStation(station, true)
  }

  const handleShuffleStation = () => {
    if (!tracks.length) return
    const shuffled = [...tracks].sort(() => Math.random() - 0.5)
    onPlayTrack(shuffled[0], shuffled)
  }

  return (
    <div className="collection-page">
      <div className="collection-hero">
        <div className="collection-hero-left">
          <div className="collection-icon-glass">
            <Radio size={20} color="#ffffff" />
          </div>
          <div className="collection-meta">
            <h1 className="collection-title">Radio Stations</h1>
            <p className="collection-sub">{selected?.name} · {tracks.length} tracks</p>
          </div>
        </div>
        {tracks.length > 0 && (
          <div className="collection-actions">
            <button className="collection-play-btn" onClick={() => onPlayTrack(tracks[0], tracks)}>
              <Play size={13} fill="currentColor" /> Play Station
            </button>
            <button className="collection-pill-btn" onClick={handleShuffleStation}>
              <Shuffle size={13} /> Shuffle
            </button>
          </div>
        )}
      </div>

      <SuggestBar
        value={radioInput}
        onChange={setRadioInput}
        onSelect={handleCreateRadio}
        placeholder="Tune custom radio (e.g. Rainy Day Hindi, Gym Workout, Kishore)..."
        buttonLabel="Tune"
        icon={Search}
      />

      <div className="collection-strip">
        {allStations.map((st) => {
          const isCur = selected?.id === st.id
          const thumb = stationThumbs[st.id]
          return (
            <div
              key={st.id}
              className="collection-capsule"
              onClick={() => startStation(st, true)}
              style={{
                flex: '1 0 215px',
                minWidth: 215,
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
              <div className="collection-capsule-thumb" style={{
                width: 48, height: 48, borderRadius: 12, overflow: 'hidden', flexShrink: 0,
                background: '#121314', display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                {thumb ? (
                  <img src={thumb} alt={st.name} style={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }} />
                ) : (
                  <Radio size={18} color={st.accent} />
                )}
              </div>
              <div style={{ flex: 1, minWidth: 0 }}>
                <div className="collection-capsule-title" style={{ fontSize: 14, fontWeight: 700, color: isCur ? '#fff' : '#f4f4f5', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {st.name}
                </div>
                <div className="collection-capsule-sub" style={{ fontSize: 11.5, color: '#8b9199', marginTop: 2, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {st.sub}
                </div>
              </div>
              <div className="collection-capsule-play" style={{
                width: 30, height: 30, borderRadius: '50%', flexShrink: 0,
                background: isCur
                  ? 'linear-gradient(180deg, rgba(255,255,255,0.26) 0%, rgba(255,255,255,0.1) 100%)'
                  : 'rgba(255,255,255,0.08)',
                border: isCur ? '1px solid rgba(255,255,255,0.34)' : '1px solid rgba(255,255,255,0.12)',
                color: '#ffffff',
                boxShadow: isCur ? 'inset 0 1px 0 rgba(255,255,255,0.4)' : 'none',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
              }}>
                {isCur && isPlaying ? <Pause size={12} fill="currentColor" /> : <Play size={12} fill="currentColor" style={{ marginLeft: 1 }} />}
              </div>
            </div>
          )
        })}
      </div>

      {loading ? (
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 44, color: '#1ed760', gap: 10 }}>
          <Loader2 size={24} className="spin" />
          <span style={{ fontSize: 13, color: '#8b9199' }}>Tuning {selected?.name}...</span>
        </div>
      ) : tracks.length > 0 && (
        <div className="collection-panel">
          <div className="collection-table-head">
            <span style={{ width: 24, textAlign: 'center' }}>#</span>
            <span style={{ flex: 1 }}>{selected?.name} · Up Next</span>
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
