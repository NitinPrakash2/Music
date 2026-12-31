import { useState, useRef, useEffect, useLayoutEffect, useMemo } from 'react'
import { LazyMotion, domAnimation, m } from 'framer-motion'
import {
  Search as SearchIcon, X, History, LogOut, UserCog,
  SkipBack, SkipForward, Play, Pause, Loader2,
  Heart, ChevronUp, ChevronDown, VolumeX, Volume1, Volume2,
  Shuffle, Repeat, Repeat1, Download, WifiOff, RefreshCw, ListPlus, Mic2, Moon, ChevronRight, Music, ListOrdered,
  Home as HomeIcon, Radio as RadioIcon, Flame, MoreHorizontal
} from 'lucide-react'
import TrackMenu from './TrackMenu'
import { resolveStreamUrl, prewarmStreams, triggerTrackDownload, updateNativeMediaState, updateNativeGlassUi, onNativeMediaAction, isNativeAndroid } from './nativeAudio'
import Home from './Home'
import Search from './Search'
import Playlist from './Playlist'
import LikedPage from './LikedPage'
import UserPlaylistPage from './UserPlaylistPage'
import AccountPage from './AccountPage'
import RadioPage from './RadioPage'
import ArtistsPage from './ArtistsPage'
import TrendsPage from './TrendsPage'
import Landing from './Landing'
import Auth from './Auth'
import Sidebar from './Sidebar'
import { apiFetch } from './api'
import { PlaylistProvider, usePlaylists } from './PlaylistContext'
import { extractThumbnailTheme } from './colorExtract'

const API = import.meta.env.VITE_API_URL || ''

const fmt = (s) => {
  if (!s || isNaN(s) || s < 0) return '0:00'
  const total = Math.floor(s)
  const h = Math.floor(total / 3600)
  const m = Math.floor((total % 3600) / 60)
  const sec = (total % 60).toString().padStart(2, '0')
  if (h > 0) return `${h}:${m.toString().padStart(2, '0')}:${sec}`
  return `${m}:${sec}`
}

function AppInner() {
  const { fetchPlaylists, reset: resetPlaylists } = usePlaylists()
  const [landed, setLanded] = useState(() => !!localStorage.getItem('rx_token'))
  const [showAuth, setShowAuth] = useState(false)
  const [user, setUser] = useState(() => JSON.parse(localStorage.getItem('rx_user') || 'null'))
  const [sidebarOpen] = useState(true)
  const [route, setRoute] = useState(() => window.location.hash.slice(1) || '/')
  const [activeItem, setActiveItem] = useState(null)
  const [isPlaying, setIsPlaying] = useState(false)
  const [streamError, setStreamError] = useState('')
  const [liked, setLiked] = useState({})
  const [progress, setProgress] = useState(0)
  const [currentTime, setCurrentTime] = useState('0:00')
  const [duration, setDuration] = useState('0:00')
  const [volume, setVolume] = useState(() => {
    const saved = parseFloat(localStorage.getItem('rx_volume'))
    return Number.isFinite(saved) ? Math.min(1, Math.max(0, saved)) : 1
  })
  const [downloading, setDownloading] = useState(false)
  const [buffering, setBuffering] = useState(false)
  const [showVol, setShowVol] = useState(false)
  const [showCard, setShowCard] = useState(false)
  const [cardClosing, setCardClosing] = useState(false)
  const [npThumbInset, setNpThumbInset] = useState(null)
  const playerBarRef = useRef(null)
  const barThumbRef = useRef(null)
  const npHeroRef = useRef(null)
  const npThumbRectRef = useRef(null)
  const [queueMenuOpen, setQueueMenuOpen] = useState(false)
  const [navCollapsed, setNavCollapsed] = useState(false)
  const [navDragging, setNavDragging] = useState(false)
  const [navDragPct, setNavDragPct] = useState(null)
  const lastScrollTopRef = useRef(0)
  const navPillRef = useRef(null)
  const navDragStartRef = useRef(null)

  const NAV_TABS = [
    { path: '/', label: 'Home', Icon: HomeIcon },
    { path: '/radio', label: 'Radio', Icon: RadioIcon },
    { path: '/artists', label: 'Artists', Icon: Mic2 },
    { path: '/trends', label: 'Trends', Icon: Flame },
    { path: '/liked', label: 'Library', Icon: Heart },
  ]

  const updateNavFromClientX = (clientX, shouldNavigate = true) => {
    const el = navPillRef.current
    if (!el || navCollapsed) return
    const rect = el.getBoundingClientRect()
    const innerW = rect.width - 8
    if (innerW <= 0) return
    const relX = Math.max(0, Math.min(innerW, clientX - rect.left - 4))
    const slotW = innerW / NAV_TABS.length
    const maxPct = (NAV_TABS.length - 1) * 100
    const pct = Math.max(0, Math.min(maxPct, ((relX - slotW / 2) / slotW) * 100))
    setNavDragPct(pct)
    if (shouldNavigate) {
      const idx = Math.max(0, Math.min(NAV_TABS.length - 1, Math.floor((relX / innerW) * NAV_TABS.length)))
      if (NAV_TABS[idx] && route !== NAV_TABS[idx].path) {
        navigate(NAV_TABS[idx].path)
      }
    }
  }

  const handleContentScroll = (e) => {
    const st = e.currentTarget.scrollTop
    const delta = st - lastScrollTopRef.current
    if (searchOpen && !searchQuery.trim() && (delta > 6 || st > 40)) {
      setSearchOpen(false)
      setSearchFocused(false)
      setShowRecentSearches(false)
      setShowSuggestions(false)
      searchInputRef.current?.blur()
    }
    if (st < 32) {
      if (navCollapsed) setNavCollapsed(false)
    } else if (delta > 8 && st > 48) {
      if (!navCollapsed) setNavCollapsed(true)
    } else if (delta < -8) {
      if (navCollapsed) setNavCollapsed(false)
    }
    lastScrollTopRef.current = st
  }

  useEffect(() => {
    const onPlayNext = (e) => {
      const item = e.detail
      if (!item?.videoId) return
      setQueue(prev => {
        const filtered = prev.filter(x => x.videoId !== item.videoId)
        if (!activeItem?.videoId) return [item, ...filtered]
        const idx = filtered.findIndex(x => x.videoId === activeItem.videoId)
        if (idx === -1) return [activeItem, item, ...filtered]
        const next = [...filtered]
        next.splice(idx + 1, 0, item)
        return next
      })
    }
    window.addEventListener('rx:play-next', onPlayNext)
    return () => window.removeEventListener('rx:play-next', onPlayNext)
  }, [activeItem?.videoId])
  const [npTheme, setNpTheme] = useState({ rgb: '30, 215, 96', rgb2: '22, 156, 70', fg: '#07120c' })

  useEffect(() => {
    let cancelled = false
    if (!activeItem?.thumbnail) return
    extractThumbnailTheme(activeItem.thumbnail).then((theme) => {
      if (!cancelled) setNpTheme(theme)
    })
    return () => { cancelled = true }
  }, [activeItem?.thumbnail])
  const [shuffle, setShuffle] = useState(false)
  const [repeat, setRepeat] = useState('off')
  const [queue, setQueue] = useState([])
  const [searchQuery, setSearchQuery] = useState('')
  const [searchFocused, setSearchFocused] = useState(false)
  const [recentSearches, setRecentSearches] = useState([])
  const [showRecentSearches, setShowRecentSearches] = useState(false)
  const [searchSuggestions, setSearchSuggestions] = useState([])
  const [showSuggestions, setShowSuggestions] = useState(false)
  const [searchOpen, setSearchOpen] = useState(false)
  const [accountMenuOpen, setAccountMenuOpen] = useState(false)
  const [npMenuOpen, setNpMenuOpen] = useState(false)
  const [showLyrics, setShowLyrics] = useState(false)
  const [lyricsData, setLyricsData] = useState({ synced: [], plain: '' })
  const [lyricsLoading, setLyricsLoading] = useState(false)
  const [rawTime, setRawTime] = useState(0)
  const [recentlyPlayed, setRecentlyPlayed] = useState(() => {
    try {
      const stored = JSON.parse(localStorage.getItem('rx_recently_played') || '[]')
      if (Array.isArray(stored) && stored.length > 0) return stored
      const pb = JSON.parse(localStorage.getItem('rx_playback_state') || 'null')
      if (pb?.item?.videoId) return [pb.item]
      return []
    } catch { return [] }
  })
  const [heroAmbientThumb, setHeroAmbientThumb] = useState('')
  const [isOnline, setIsOnline] = useState(typeof navigator !== 'undefined' ? navigator.onLine : true)
  const [updateRequired, setUpdateRequired] = useState(null)
  const [checkingUpdate, setCheckingUpdate] = useState(false)
  const [refreshNonce, setRefreshNonce] = useState(0)
  const [pullY, setPullY] = useState(0)
  const [pullRefreshing, setPullRefreshing] = useState(false)
  const [cardDragY, setCardDragY] = useState(0)
  const [cardDismissing, setCardDismissing] = useState(false)
  const [sleepMenuOpen, setSleepMenuOpen] = useState(false)
  const [sleepTargetAt, setSleepTargetAt] = useState(null)
  const [sleepRemainingSec, setSleepRemainingSec] = useState(0)
  const [sleepEndOfTrack, setSleepEndOfTrack] = useState(false)
  const [sleepFinishTrack, setSleepFinishTrack] = useState(false)
  const [sleepHours, setSleepHours] = useState(0)
  const [sleepMins, setSleepMins] = useState(15)
  const [sleepPendingMin, setSleepPendingMin] = useState(null)
  const sleepEndOfTrackRef = useRef(false)
  const sleepFinishTrackRef = useRef(false)
  const preloadedStreamRef = useRef({ videoId: null, url: null, expiresAt: 0 })
  const playNextRef = useRef(null)
  const playPrevRef = useRef(null)
  const contentRef = useRef(null)
  const pullStartYRef = useRef(null)
  const pullYRef = useRef(0)
  const cardDragStartRef = useRef(null)
  const cardDragYRef = useRef(0)
  const suppressSuggestionsRef = useRef(false)
  const accountWrapRef = useRef(null)
  const accountCardRef = useRef(null)
  const npMenuBtnRef = useRef(null)
  const activeLyricRef = useRef(null)

  useEffect(() => {
    const onOutside = (e) => {
      if (accountWrapRef.current && !accountWrapRef.current.contains(e.target)) {
        setAccountMenuOpen(false)
      }
    }
    document.addEventListener('mousedown', onOutside)
    document.addEventListener('touchstart', onOutside)
    return () => {
      document.removeEventListener('mousedown', onOutside)
      document.removeEventListener('touchstart', onOutside)
    }
  }, [])

  const CURRENT_APK_VERSION = Number(import.meta.env.VITE_APP_VERSION_CODE || 0)

  const checkAppUpdate = async () => {
    if (!isNativeAndroid() || !CURRENT_APK_VERSION) return
    setCheckingUpdate(true)
    try {
      const res = await fetch(`${API}/api/app-version`, { cache: 'no-store' })
      if (res.ok) {
        const data = await res.json()
        if (Number(data.minApkVersionCode || 0) > CURRENT_APK_VERSION) {
          audioRef.current?.pause()
          setIsPlaying(false)
          setUpdateRequired({
            latestVersion: data.latestApkVersion || 'New',
            apkUrl: data.apkUrl || 'https://github.com/NitinPrakash2/Music/releases/latest/download/Relaxify.apk',
            message: data.message || 'Please update your Relaxify app to continue.',
          })
        } else {
          setUpdateRequired(null)
        }
      }
    } catch {}
    finally { setCheckingUpdate(false) }
  }

  useEffect(() => {
    checkAppUpdate()
    const onFocus = () => checkAppUpdate()
    window.addEventListener('focus', onFocus)
    return () => window.removeEventListener('focus', onFocus)
  }, [])

  useEffect(() => {
    const goOnline = () => setIsOnline(true)
    const goOffline = () => setIsOnline(false)
    window.addEventListener('online', goOnline)
    window.addEventListener('offline', goOffline)
    return () => {
      window.removeEventListener('online', goOnline)
      window.removeEventListener('offline', goOffline)
    }
  }, [])
  const searchInputRef = useRef(null)
  const audioRef = useRef(null)
  const barSeekRef = useRef(null)
  const cardSeekRef = useRef(null)
  const volBarVertRef = useRef(null)
  const volWrapRef = useRef(null)

  const queueRef = useRef([])
  const activeItemRef = useRef(null)
  const repeatRef = useRef('off')
  const shuffleRef = useRef(false)
  const pendingResumeTimeRef = useRef(0)
  const lastSavedTimeRef = useRef(0)
  const playedHistoryRef = useRef(new Set())
  const streamRetryRef = useRef({ videoId: null, count: 0 })
  const lyricsAttemptRef = useRef({ videoId: null, ok: false, tries: 0 })

  const savePlaybackState = (item, time, dur, q) => {
    if (!item?.videoId) return
    try {
      localStorage.setItem('rx_playback_state', JSON.stringify({
        item,
        time: Number.isFinite(time) ? time : 0,
        duration: Number.isFinite(dur) ? dur : 0,
        queue: (q || []).slice(0, 50),
      }))
    } catch {}
  }

  // Fetch synced lyrics whenever activeItem changes, or retry when real audio duration loads
  useEffect(() => {
    const vid = activeItem?.videoId
    const title = activeItem?.title
    const audioDur = Number.isFinite(audioRef.current?.duration) ? Math.round(audioRef.current.duration) : 0
    const dur = Math.round(activeItem?.duration || audioDur || 0)
    if (!vid || !title) {
      lyricsAttemptRef.current = { videoId: null, ok: false, tries: 0, durSent: 0 }
      setLyricsData({ synced: [], plain: '', disabled: false })
      return
    }
    const isNewTrack = lyricsAttemptRef.current.videoId !== vid
    if (!isNewTrack && lyricsAttemptRef.current.ok && (lyricsAttemptRef.current.durSent > 0 || dur === 0)) return
    if (!isNewTrack && lyricsAttemptRef.current.inFlight) return

    let cancelled = false
    let retryTimer = null
    if (isNewTrack) {
      lyricsAttemptRef.current = { videoId: vid, ok: false, tries: 0, durSent: 0, inFlight: false }
      setLyricsData({ synced: [], plain: '', disabled: false })
    }

    const fetchLyrics = () => {
      if (cancelled) return
      lyricsAttemptRef.current.inFlight = true
      setLyricsLoading(true)
      const curAudioDur = Number.isFinite(audioRef.current?.duration) ? Math.round(audioRef.current.duration) : 0
      const currentDur = Math.round(activeItem?.duration || curAudioDur || 0)
      fetch(`${API}/api/lyrics?videoId=${encodeURIComponent(vid)}&title=${encodeURIComponent(title)}&channel=${encodeURIComponent(activeItem.channel || '')}${currentDur > 0 ? `&duration=${currentDur}` : ''}`)
        .then(r => {
          if (!r.ok) throw new Error(`HTTP ${r.status}`)
          return r.json()
        })
        .then(d => {
          if (cancelled) return
          lyricsAttemptRef.current = { videoId: vid, ok: true, tries: 0, durSent: currentDur, inFlight: false }
          setLyricsData({ synced: d.synced || [], plain: d.plain || '', disabled: Boolean(d.disabled) })
        })
        .catch(() => {
          if (cancelled) return
          const nextTries = (lyricsAttemptRef.current.tries || 0) + 1
          lyricsAttemptRef.current = { videoId: vid, ok: false, tries: nextTries, durSent: 0, inFlight: false }
          if (nextTries <= 2) {
            retryTimer = setTimeout(fetchLyrics, 2500)
          }
        })
        .finally(() => {
          lyricsAttemptRef.current.inFlight = false
          if (!cancelled) setLyricsLoading(false)
        })
    }

    fetchLyrics()
    return () => {
      cancelled = true
      lyricsAttemptRef.current.inFlight = false
      if (retryTimer) clearTimeout(retryTimer)
    }
  }, [activeItem?.videoId, showLyrics, showCard, duration])

  // High-precision 50ms clock while lyrics are visible for real-time Spotify-like sync
  useEffect(() => {
    if (!isPlaying || !showLyrics || !showCard || !lyricsData.synced.length) return
    const id = setInterval(() => {
      if (audioRef.current && !audioRef.current.paused) {
        setRawTime(audioRef.current.currentTime || 0)
      }
    }, 50)
    return () => clearInterval(id)
  }, [isPlaying, showLyrics, showCard, lyricsData.synced.length])

  // Build display lyrics with Spotify-style '...' instrumental breaks (intro + long gaps)
  const displayLyrics = useMemo(() => {
    const lines = lyricsData.synced
    if (!lines.length) return []
    const out = []
    if (!lines[0].isBreak && lines[0].time >= 4) {
      out.push({ time: 0, text: '•••', isBreak: true, key: 'intro' })
    }
    for (let i = 0; i < lines.length; i++) {
      const cur = lines[i]
      out.push({ ...cur, key: `${cur.time}-${i}` })
      const next = lines[i + 1]
      if (next && !cur.isBreak && !next.isBreak && next.time - cur.time >= 20) {
        out.push({ time: cur.time + 10, text: '•••', isBreak: true, key: `gap-${i}` })
      }
    }
    return out
  }, [lyricsData.synced])

  const activeLyricIdx = (() => {
    if (!displayLyrics.length) return -1
    let idx = -1
    for (let i = 0; i < displayLyrics.length; i++) {
      if (displayLyrics[i].time <= rawTime + 0.08) idx = i
      else break
    }
    return idx
  })()

  useEffect(() => {
    if (showLyrics && showCard && activeLyricRef.current) {
      activeLyricRef.current.scrollIntoView({ behavior: 'smooth', block: 'center' })
    }
  }, [activeLyricIdx, showLyrics, showCard])

  // Mark document root for native Android hybrid RenderEffect glass
  useEffect(() => {
    if (isNativeAndroid()) {
      document.documentElement.classList.add('is-android')
    }
  }, [])

  // Handle taps & gestures from NativeGlassOverlay
  useEffect(() => {
    if (!isNativeAndroid()) return
    window.__rxNativeAction = (type, payload) => {
      if (type === 'nav' && payload) {
        setNavCollapsed(false)
        navigate(payload)
      } else if (type === 'expandNav') {
        setNavCollapsed(false)
      } else if (type === 'search') {
        setNavCollapsed(false)
        setSearchOpen(true)
        setTimeout(() => searchInputRef.current?.focus(), 80)
      } else if (type === 'openCard') {
        openCard()
      } else if (type === 'togglePlay') {
        togglePlay()
      } else if (type === 'next') {
        playNextRef.current?.(true)
      } else if (type === 'manageAccount') {
        setAccountMenuOpen(false)
        navigate('/account')
      } else if (type === 'signOut') {
        setAccountMenuOpen(false)
        handleLogout()
      } else if (type === 'closeAccount') {
        setAccountMenuOpen(false)
      }
    }
    return () => { delete window.__rxNativeAction }
  })

  // Sync live state to NativeGlassOverlay (RenderEffect blur on Android 12+)
  useEffect(() => {
    if (!isNativeAndroid()) return
    const visible = Boolean(user && landed && !showCard && !updateRequired && isOnline && !searchOpen)
    let accRect = null
    if (accountMenuOpen && accountCardRef.current) {
      const r = accountCardRef.current.getBoundingClientRect()
      if (r.width > 0 && r.height > 0) accRect = r
    }
    updateNativeGlassUi({
      visible,
      route: route || '/',
      navCollapsed,
      hasTrack: Boolean(activeItem),
      title: activeItem?.title || '',
      channel: activeItem?.channel || '',
      thumbnail: activeItem?.thumbnail || '',
      isPlaying,
      progress: Number.isFinite(progress) ? progress / 100 : 0,
      accountOpen: Boolean(accountMenuOpen && accRect),
      accLeft: accRect ? accRect.left : 0,
      accTop: accRect ? accRect.top : 0,
      accRight: accRect ? accRect.right : 0,
      accBottom: accRect ? accRect.bottom : 0,
      userName: user?.name || '',
      userEmail: user?.email || '',
    })
  }, [user, landed, showCard, updateRequired, isOnline, accountMenuOpen, searchOpen, route, navCollapsed, activeItem?.videoId, activeItem?.title, activeItem?.channel, activeItem?.thumbnail, isPlaying, progress])

  // Sync native Android Foreground Media Service & lock-screen notification
  useEffect(() => {
    if (!activeItem?.videoId) return
    const posMs = Number.isFinite(audioRef.current?.currentTime) ? audioRef.current.currentTime * 1000 : 0
    const durMs = Number.isFinite(audioRef.current?.duration) ? audioRef.current.duration * 1000 : 0
    updateNativeMediaState({
      title: activeItem.title || 'Relaxify',
      artist: activeItem.channel || '',
      thumbnail: activeItem.thumbnail || '',
      isPlaying,
      positionMs: posMs,
      durationMs: durMs,
    })
  }, [activeItem?.videoId, isPlaying, duration])

  // Listen to Play/Pause/Next/Prev/Seek actions from Android notification & lock screen
  useEffect(() => {
    return onNativeMediaAction(({ action, seekMs }) => {
      if (action === 'play') {
        audioRef.current?.play().then(() => setIsPlaying(true)).catch(() => {})
      } else if (action === 'pause') {
        audioRef.current?.pause()
        setIsPlaying(false)
      } else if (action === 'next') {
        playNextRef.current?.()
      } else if (action === 'prev') {
        playPrevRef.current?.()
      } else if (action === 'seek' && typeof seekMs === 'number' && audioRef.current) {
        audioRef.current.currentTime = seekMs / 1000
      }
    })
  }, [])

  // Keep refs in sync with state so closures always read current values
  useEffect(() => { queueRef.current = queue }, [queue])
  useEffect(() => { activeItemRef.current = activeItem }, [activeItem])
  useEffect(() => { repeatRef.current = repeat }, [repeat])
  useEffect(() => { shuffleRef.current = shuffle }, [shuffle])
  useEffect(() => { sleepEndOfTrackRef.current = sleepEndOfTrack }, [sleepEndOfTrack])
  useEffect(() => { sleepFinishTrackRef.current = sleepFinishTrack }, [sleepFinishTrack])

  // Sleep Timer real-time countdown & automatic pause (immediate or after current track finishes)
  useEffect(() => {
    if (!sleepTargetAt) {
      setSleepRemainingSec(0)
      return
    }
    const tick = () => {
      const rem = Math.max(0, Math.ceil((sleepTargetAt - Date.now()) / 1000))
      setSleepRemainingSec(rem)
      if (rem <= 0) {
        setSleepTargetAt(null)
        setSleepRemainingSec(0)
        if (sleepFinishTrackRef.current && audioRef.current && !audioRef.current.paused) {
          setSleepEndOfTrack(true)
        } else {
          if (audioRef.current && !audioRef.current.paused) {
            audioRef.current.pause()
          }
          setIsPlaying(false)
        }
      }
    }
    tick()
    const id = setInterval(tick, 500)
    return () => clearInterval(id)
  }, [sleepTargetAt])

  const startSleepTimer = (minutes, finishCurrent = false) => {
    setSleepFinishTrack(Boolean(finishCurrent))
    if (minutes === 'end') {
      setSleepTargetAt(null)
      setSleepRemainingSec(0)
      setSleepEndOfTrack(true)
    } else if (minutes === 0) {
      setSleepTargetAt(null)
      setSleepRemainingSec(0)
      setSleepEndOfTrack(false)
    } else {
      setSleepEndOfTrack(false)
      setSleepTargetAt(Date.now() + minutes * 60 * 1000)
      setSleepRemainingSec(minutes * 60)
    }
    setSleepPendingMin(null)
    setSleepMenuOpen(false)
  }

  useEffect(() => {
    const onHash = () => setRoute(window.location.hash.slice(1) || '/')
    window.addEventListener('hashchange', onHash)
    return () => window.removeEventListener('hashchange', onHash)
  }, [])

  // Native Android back button handler: close overlays/search first, then navigate back to Home
  useEffect(() => {
    window.__rxHandleBack = () => {
      if (sleepMenuOpen) { setSleepMenuOpen(false); return true }
      if (npMenuOpen) { setNpMenuOpen(false); return true }
      if (showVol) { setShowVol(false); return true }
      if (showCard) { closeCard(); return true }
      if (accountMenuOpen) { setAccountMenuOpen(false); return true }
      if (searchOpen || searchFocused || showSuggestions || showRecentSearches) {
        setSearchOpen(false)
        setSearchFocused(false)
        setShowSuggestions(false)
        setShowRecentSearches(false)
        searchInputRef.current?.blur()
        return true
      }
      const curRoute = window.location.hash.slice(1) || '/'
      if (curRoute !== '/' && curRoute !== '') {
        if (window.history.length > 1) window.history.back()
        else navigate('/')
        return true
      }
      return false
    }
    return () => { delete window.__rxHandleBack }
  }, [sleepMenuOpen, npMenuOpen, showVol, showCard, accountMenuOpen, searchOpen, searchFocused, showSuggestions, showRecentSearches])

  useEffect(() => {
    if (user) {
      apiFetch('/api/auth/me').then(r => {
        if (r.status === 401) handleLogout()
        else if (r.ok) {
          fetchSearchHistory()
          fetchLiked()
          fetchPlaylists()
        }
      }).catch(() => {})
    }
  }, [])

  // Restore last played song and timestamp on startup
  useEffect(() => {
    if (!user) return
    try {
      const raw = localStorage.getItem('rx_playback_state')
      if (!raw) return
      const saved = JSON.parse(raw)
      if (!saved?.item?.videoId) return
      setActiveItem(saved.item)
      if (Array.isArray(saved.queue) && saved.queue.length) setQueue(saved.queue)
      const t = saved.time || 0
      const d = saved.duration || 0
      setCurrentTime(fmt(t))
      if (d > 0) {
        setDuration(fmt(d))
        setProgress((t / d) * 100)
      }
      pendingResumeTimeRef.current = t
      setTimeout(async () => {
        const audio = audioRef.current
        if (!audio || audio.src) return
        try {
          const url = await resolveStreamUrl(saved.item.videoId, API)
          if (audio && !audio.src) {
            audio.src = url
            audio.preload = 'metadata'
          }
        } catch {}
      }, 0)
    } catch {}
  }, [user?.id])

  // Save current playback timestamp right before closing window
  useEffect(() => {
    const onBeforeUnload = () => {
      const audio = audioRef.current
      if (activeItemRef.current && audio) {
        savePlaybackState(activeItemRef.current, audio.currentTime, audio.duration, queueRef.current)
      }
    }
    window.addEventListener('beforeunload', onBeforeUnload)
    return () => window.removeEventListener('beforeunload', onBeforeUnload)
  }, [])

  const suggestionsCacheRef = useRef(new Map())
  const suggestAbortRef = useRef(null)

  useEffect(() => {
    if (suppressSuggestionsRef.current) return
    const q = searchQuery.trim()
    if (q.length > 0 && searchFocused) {
      const cacheKey = q.toLowerCase()
      const cached = suggestionsCacheRef.current.get(cacheKey)
      if (cached && Date.now() - cached.ts < 120000) {
        setSearchSuggestions(cached.list)
        setShowSuggestions(cached.list.length > 0)
        if (Date.now() - cached.ts < 30000) return
      }
      const localMatches = recentSearches
        .filter(item => typeof item === 'string' && item.toLowerCase().includes(cacheKey))
        .slice(0, 4)
      if (localMatches.length > 0) {
        setSearchSuggestions(localMatches)
        setShowSuggestions(true)
      }
      const timer = setTimeout(() => {
        if (!suppressSuggestionsRef.current) fetchSuggestions(q)
      }, 80)
      return () => clearTimeout(timer)
    } else {
      suggestAbortRef.current?.abort()
      setSearchSuggestions([])
      setShowSuggestions(false)
    }
  }, [searchQuery, searchFocused, recentSearches])

  const fetchLiked = async () => {
    try {
      const res = await apiFetch('/api/liked')
      const data = await res.json()
      if (res.ok) setLiked(data.liked || {})
    } catch {}
  }

  const fetchSearchHistory = async () => {
    try {
      setRecentSearches([])
      const res = await apiFetch('/api/search-history')
      const data = await res.json()
      if (res.ok) setRecentSearches(data.history || [])
    } catch (err) {
      console.error('Failed to fetch search history:', err)
    }
  }

  const fetchSuggestions = async (query) => {
    const cacheKey = query.trim().toLowerCase()
    suggestAbortRef.current?.abort()
    const controller = new AbortController()
    suggestAbortRef.current = controller
    try {
      const res = await apiFetch(`/api/search-suggestions?q=${encodeURIComponent(query)}`, {
        signal: controller.signal,
      })
      const data = await res.json()
      if (res.ok && Array.isArray(data.suggestions) && !suppressSuggestionsRef.current) {
        suggestionsCacheRef.current.set(cacheKey, { list: data.suggestions, ts: Date.now() })
        setSearchSuggestions(data.suggestions)
        setShowSuggestions(data.suggestions.length > 0)
      }
    } catch (err) {
      if (err.name === 'AbortError') return
      console.error('Failed to fetch suggestions:', err)
    }
  }

  const handleTimeUpdate = () => {
    const audio = audioRef.current
    if (!audio) return
    setRawTime(audio.currentTime || 0)
    setCurrentTime(fmt(audio.currentTime))
    const dur = audio.duration
    if (dur && isFinite(dur)) {
      setDuration(fmt(dur))
      setProgress((audio.currentTime / dur) * 100)
    }
    const now = Date.now()
    if (now - lastSavedTimeRef.current >= 1000 && activeItemRef.current) {
      lastSavedTimeRef.current = now
      savePlaybackState(activeItemRef.current, audio.currentTime, dur, queueRef.current)
    }
  }

  const handleLoadedMetadata = () => {
    const audio = audioRef.current
    if (!audio) return
    if (audio.duration && isFinite(audio.duration)) {
      setDuration(fmt(audio.duration))
      const durSec = Math.floor(audio.duration)
      if (durSec > 0 && activeItem?.videoId) {
        setRecentlyPlayed(prev => {
          const target = prev.find(x => x.videoId === activeItem.videoId)
          if (!target || target.duration > 0) return prev
          const next = prev.map(x => x.videoId === activeItem.videoId ? { ...x, duration: durSec } : x)
          try { localStorage.setItem('rx_recently_played', JSON.stringify(next)) } catch {}
          return next
        })
      }
    }
    if (pendingResumeTimeRef.current > 0) {
      const target = Math.min(pendingResumeTimeRef.current, audio.duration || pendingResumeTimeRef.current)
      audio.currentTime = target
      setCurrentTime(fmt(target))
      if (audio.duration && isFinite(audio.duration)) {
        setProgress((target / audio.duration) * 100)
      }
      pendingResumeTimeRef.current = 0
    }
  }

  useEffect(() => {
    if (audioRef.current) audioRef.current.volume = volume
  }, [])

  useEffect(() => {
    const onKey = (e) => {
      const tag = e.target.tagName
      if (tag === 'INPUT' || tag === 'TEXTAREA') return
      if (e.key === 'Escape') { closeCard(); setSearchOpen(false); setSearchQuery('') }
      if (e.key === ' ') { e.preventDefault(); togglePlay() }
      if (e.key === 'ArrowRight') { const a = audioRef.current; if (a) a.currentTime = Math.min(a.duration || 0, a.currentTime + 10) }
      if (e.key === 'ArrowLeft') { const a = audioRef.current; if (a) a.currentTime = Math.max(0, a.currentTime - 10) }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])

  const handleSearch = (q = searchQuery) => {
    q = q.trim()
    if (!q) return
    suppressSuggestionsRef.current = true
    setShowRecentSearches(false)
    setShowSuggestions(false)
    setSearchSuggestions([])
    setSearchFocused(false)
    searchInputRef.current?.blur()
    navigate(`/search?q=${encodeURIComponent(q)}`)
    // Save search history in background so navigation & search start immediately
    apiFetch('/api/search-history', {
      method: 'POST',
      body: JSON.stringify({ query: q })
    })
      .then(() => fetchSearchHistory())
      .catch(() => {})
  }

  const removeRecentSearch = async (q) => {
    try {
      await apiFetch(`/api/search-history/${encodeURIComponent(q)}`, { method: 'DELETE' })
      await fetchSearchHistory()
    } catch (err) {
      console.error('Failed to delete search history:', err)
    }
  }

  const clearAllRecentSearches = async () => {
    try {
      await apiFetch('/api/search-history', { method: 'DELETE' })
      await fetchSearchHistory()
    } catch (err) {
      console.error('Failed to clear search history:', err)
    }
  }

  // Attach non-passive touch listeners directly to seek/volume bars
  useEffect(() => {
    const barSeek = barSeekRef.current
    const cardSeek = cardSeekRef.current
    const volVert = volBarVertRef.current
    if (barSeek) barSeek.addEventListener('touchstart', handleBarSeek, { passive: false })
    if (cardSeek) cardSeek.addEventListener('touchstart', handleCardSeek, { passive: false })
    if (volVert) volVert.addEventListener('touchstart', handleVolume, { passive: false })
    return () => {
      if (barSeek) barSeek.removeEventListener('touchstart', handleBarSeek)
      if (cardSeek) cardSeek.removeEventListener('touchstart', handleCardSeek)
      if (volVert) volVert.removeEventListener('touchstart', handleVolume)
    }
  }, [showCard, showVol])

  useEffect(() => {
    if (audioRef.current) audioRef.current.volume = volume
    try { localStorage.setItem('rx_volume', String(volume)) } catch {}
  }, [volume])

  useEffect(() => {
    if (!showVol) return
    const onOutside = (e) => {
      if (volWrapRef.current && !volWrapRef.current.contains(e.target)) {
        setShowVol(false)
      }
    }
    document.addEventListener('mousedown', onOutside)
    document.addEventListener('touchstart', onOutside)
    return () => {
      document.removeEventListener('mousedown', onOutside)
      document.removeEventListener('touchstart', onOutside)
    }
  }, [showVol])

  const drag = (barRef, onMove) => (e) => {
    if (e.cancelable) e.preventDefault()
    const bar = barRef.current
    if (!bar) return
    const getPct = (clientX) => {
      const rect = bar.getBoundingClientRect()
      return Math.min(Math.max((clientX - rect.left) / rect.width, 0), 1)
    }
    const getX = (ev) => ev.touches ? ev.touches[0].clientX : ev.clientX
    onMove(getPct(getX(e)))
    const move = (ev) => { if (ev.cancelable) ev.preventDefault(); onMove(getPct(getX(ev))) }
    const up = () => {
      window.removeEventListener('mousemove', move)
      window.removeEventListener('mouseup', up)
      window.removeEventListener('touchmove', move)
      window.removeEventListener('touchend', up)
    }
    window.addEventListener('mousemove', move)
    window.addEventListener('mouseup', up)
    window.addEventListener('touchmove', move, { passive: false })
    window.addEventListener('touchend', up)
  }

  const seekFn = (pct) => {
    const audio = audioRef.current
    if (!audio || !audio.duration) return
    audio.currentTime = pct * audio.duration
    setProgress(pct * 100)
  }

  const handleBarSeek = drag(barSeekRef, seekFn)
  const handleCardSeek = drag(cardSeekRef, seekFn)
  const dragVertical = (barRef, onMove) => (e) => {
    if (e.cancelable) e.preventDefault()
    const bar = barRef.current
    if (!bar) return
    const getPct = (clientY) => {
      const rect = bar.getBoundingClientRect()
      return Math.min(Math.max((clientY - rect.top) / rect.height, 0), 1)
    }
    const getY = (ev) => ev.touches ? ev.touches[0].clientY : ev.clientY
    onMove(getPct(getY(e)))
    const move = (ev) => { if (ev.cancelable) ev.preventDefault(); onMove(getPct(getY(ev))) }
    const up = () => {
      window.removeEventListener('mousemove', move)
      window.removeEventListener('mouseup', up)
      window.removeEventListener('touchmove', move)
      window.removeEventListener('touchend', up)
    }
    window.addEventListener('mousemove', move)
    window.addEventListener('mouseup', up)
    window.addEventListener('touchmove', move, { passive: false })
    window.addEventListener('touchend', up)
  }

  const handleVolume = dragVertical(volBarVertRef, (pct) => {
    const v = 1 - pct
    if (audioRef.current) audioRef.current.volume = v
    setVolume(v)
  })

  const recordRecentlyPlayed = (item) => {
    if (!item?.videoId) return
    setRecentlyPlayed(prev => {
      const next = [item, ...prev.filter(x => x.videoId !== item.videoId)].slice(0, 20)
      try { localStorage.setItem('rx_recently_played', JSON.stringify(next)) } catch {}
      return next
    })
  }

  const normalizeSongCore = (title = '') => String(title || '')
    .replace(/&amp;/g, '&').replace(/&#39;/g, "'").replace(/&quot;/g, '"')
    .toLowerCase()
    .split(/\s*[|｜/]{1,2}\s*/)[0]
    .replace(/[\(\[\{][^\)\]\}]*[\)\]\}]/g, ' ')
    .replace(/\b(official|video|audio|lyrical|lyrics|lyric|full|song|songs|music|hd|4k|8k|uhd|mv|slowed|reverb|lofi|lo-fi|remix|mashup|jukebox|version|bonus|track|cover|unplugged|live|session|original|soundtrack|ost|theme|ft|feat|featuring|x|mix|reprise|acoustic|chill|beats|ringtone|status|whatsapp|sped|up|bass|boosted|extended|edit|prod|from|movie|album|teaser|promo|trailer|jhankar|dj|8d|3d|karaoke|instrumental)\b/g, ' ')
    .replace(/[^a-z0-9\s]/g, ' ').replace(/\s+/g, ' ').trim()

  const isSameSongTitle = (a = '', b = '') => {
    const na = normalizeSongCore(a)
    const nb = normalizeSongCore(b)
    if (!na || !nb) return false
    if (na === nb) return true
    if (na.length >= 5 && nb.length >= 5 && (na.includes(nb) || nb.includes(na))) return true
    const wa = new Set(na.split(' ').filter(w => w.length > 2))
    const wb = new Set(nb.split(' ').filter(w => w.length > 2))
    if (!wa.size || !wb.size) return false
    let common = 0
    for (const w of wa) if (wb.has(w)) common++
    const minSize = Math.min(wa.size, wb.size)
    return minSize >= 2 && common / minSize >= 0.75
  }

  const relatedFetchingRef = useRef(null)

  const fillRelatedQueue = async (item, replaceAfterCur = false) => {
    if (!item?.videoId) return
    const curQueue = queueRef.current
    const seed = (!replaceAfterCur && curQueue.length > 1) ? curQueue[curQueue.length - 1] : item
    const fetchKey = `${item.videoId}:${seed.videoId}:${replaceAfterCur}`
    if (relatedFetchingRef.current === fetchKey) return
    relatedFetchingRef.current = fetchKey
    try {
      const url = `${API}/api/related?videoId=${encodeURIComponent(seed.videoId)}&title=${encodeURIComponent(seed.title || '')}&channel=${encodeURIComponent(seed.channel || '')}`
      const res = await fetch(url)
      if (!res.ok) return
      const data = await res.json()
      const related = data.results || []
      if (!related.length) return
      // Only update if user is still on the same song
      if (activeItemRef.current?.videoId !== item.videoId) return
      setQueue(prev => {
        const curIdx = prev.findIndex(x => x.videoId === item.videoId)
        const trimmedPrev = curIdx > 10 ? prev.slice(curIdx - 10) : prev
        const trimmedCurIdx = trimmedPrev.findIndex(x => x.videoId === item.videoId)
        const base = replaceAfterCur
          ? (trimmedCurIdx !== -1 ? trimmedPrev.slice(0, trimmedCurIdx + 1) : [item])
          : (trimmedPrev.length ? trimmedPrev : [item])
        const seen = new Set([...base.map(x => x.videoId), ...playedHistoryRef.current])
        const seenTitles = base.map(x => x.title).filter(Boolean)
        const extras = []
        for (const x of related) {
          if (!x?.videoId || seen.has(x.videoId)) continue
          if (x.title && seenTitles.some(t => isSameSongTitle(t, x.title))) continue
          seen.add(x.videoId)
          if (x.title) seenTitles.push(x.title)
          extras.push(x)
        }
        const next = [...base, ...extras].slice(0, 60)
        queueRef.current = next
        return next
      })
    } catch {} finally {
      if (relatedFetchingRef.current === fetchKey) relatedFetchingRef.current = null
    }
  }

  useEffect(() => {
    if (!activeItem?.videoId || !Array.isArray(queue) || queue.length < 2) return
    const curIdx = queue.findIndex(x => x.videoId === activeItem.videoId)
    const upcoming = curIdx !== -1
      ? queue.slice(curIdx + 1, curIdx + 3)
      : queue.slice(0, 2)
    const ids = upcoming.map(x => x?.videoId).filter(id => id && id !== activeItem.videoId)
    if (ids.length > 0) prewarmStreams(ids)
    // Keep Up Next infinitely stocked (N-number) as user skips/plays forward
    if (curIdx !== -1 && queue.length - 1 - curIdx <= 5) {
      fillRelatedQueue(activeItem, false)
    }
  }, [activeItem?.videoId, queue])

  const consecutiveSkipRef = useRef(0)

  const findAlternateStreamUrl = async (item) => {
    if (!item?.videoId) return null
    try {
      const cleanArtist = (item.channel || '').replace(/\s*-\s*Topic$/i, '').trim()
      const q = `${item.title || ''} ${cleanArtist}`.trim()
      if (!q) return null
      const sRes = await fetch(`${API}/api/search?q=${encodeURIComponent(q)}`)
      if (!sRes.ok) return null
      const sData = await sRes.json()
      const alts = (sData.results || []).filter(r => r?.videoId && r.videoId !== item.videoId).slice(0, 2)
      for (const alt of alts) {
        try {
          const url = await resolveStreamUrl(alt.videoId, API)
          if (url) return url
        } catch {}
      }
    } catch {}
    return null
  }

  const play = async (item, list = null) => {
    if (item?.videoId) activeItemRef.current = item
    if (Array.isArray(list) && list.length > 1) {
      queueRef.current = list
      setQueue(list)
      const idx = list.findIndex(x => x.videoId === item?.videoId)
      if (idx === -1 || list.length - 1 - idx <= 5) fillRelatedQueue(item, false)
    } else if (item?.videoId) {
      const curList = queueRef.current
      const inCurrent = curList.some(x => x.videoId === item.videoId)
      if (!inCurrent || curList.length <= 1) {
        queueRef.current = [item]
        setQueue([item])
        fillRelatedQueue(item, true)
      } else {
        const idx = curList.findIndex(x => x.videoId === item.videoId)
        if (curList.length - 1 - idx <= 5) fillRelatedQueue(item, false)
      }
    }
    if (item?.videoId) {
      playedHistoryRef.current.add(item.videoId)
      recordRecentlyPlayed(item)
    }
    streamRetryRef.current = { videoId: item?.videoId || null, count: 0 }
    pendingResumeTimeRef.current = 0
    setStreamError('')
    setActiveItem(item)
    setProgress(0)
    setCurrentTime('0:00')
    setDuration('0:00')
    savePlaybackState(item, 0, 0, queueRef.current)

    const audio = audioRef.current
    setDownloading(true)
    setBuffering(true)
    setIsPlaying(false)

    // Revoke previous blob URL to free memory
    const prevUrl = localStorage.getItem('rx_playing_key')
    if (prevUrl && prevUrl !== `rx_blob_${item.videoId}`) {
      if (prevUrl.startsWith('blob:')) URL.revokeObjectURL(prevUrl)
      localStorage.removeItem('rx_playing_key')
    }

    const cacheKey = `rx_blob_${item.videoId}`
    const cachedUrl = sessionStorage.getItem(cacheKey)
    const preloaded = preloadedStreamRef.current?.videoId === item.videoId && preloadedStreamRef.current.expiresAt > Date.now()
      ? preloadedStreamRef.current.url
      : null

    const preloadNextInQueue = () => {
      const q = queueRef.current || []
      const idx = q.findIndex(r => r.videoId === item.videoId)
      const nextItem = idx !== -1 && idx < q.length - 1 ? q[idx + 1] : null
      if (!nextItem?.videoId || preloadedStreamRef.current?.videoId === nextItem.videoId) return
      resolveStreamUrl(nextItem.videoId, API)
        .then(u => {
          if (u) preloadedStreamRef.current = { videoId: nextItem.videoId, url: u, expiresAt: Date.now() + 20 * 60 * 1000 }
        })
        .catch(() => {})
    }

    const startPlayback = async (src) => {
      audio.src = src
      audio.preload = 'auto'
      audio.load()
      const stallTimer = setTimeout(() => {
        if (activeItemRef.current?.videoId === item.videoId && audio.readyState < 3 && !audio.paused) {
          recoverStream(item, audio.currentTime || 0, 1)
        }
      }, 7000)
      try {
        await audio.play()
        clearTimeout(stallTimer)
        setIsPlaying(true)
        preloadNextInQueue()
      } catch (e) {
        clearTimeout(stallTimer)
        if (e.name === 'AbortError') return
        const recovered = await recoverStream(item, 0, 1)
        if (!recovered) {
          if (navigator.onLine && consecutiveSkipRef.current < 3) {
            consecutiveSkipRef.current += 1
            setStreamError('Track unavailable — skipping to next...')
            setTimeout(() => playNextRef.current?.(), 500)
          } else {
            setStreamError('Tap play to start')
            setIsPlaying(false)
          }
        }
      } finally {
        clearTimeout(stallTimer)
        setDownloading(false)
        setBuffering(false)
      }
    }

    if (cachedUrl || preloaded) {
      await startPlayback(cachedUrl || preloaded)
    } else {
      let resolvedUrl = null
      let lastErr = null
      for (let attempt = 0; attempt < 2; attempt++) {
        try {
          resolvedUrl = await resolveStreamUrl(item.videoId, API)
          break
        } catch (e) {
          lastErr = e
          if (attempt === 0) await new Promise(r => setTimeout(r, 400))
        }
      }
      if (resolvedUrl) {
        await startPlayback(resolvedUrl)
      } else if (isNativeAndroid()) {
        const altUrl = await findAlternateStreamUrl(item)
        if (altUrl) {
          await startPlayback(altUrl)
        } else {
          // Last resort: backend /api/stream proxy
          const proxyUrl = await resolveStreamUrl(item.videoId, API, { useProxyFallback: true })
          await startPlayback(proxyUrl)
        }
      } else {
        setStreamError(lastErr?.message || 'Failed to load audio')
        setIsPlaying(false)
        setDownloading(false)
        setBuffering(false)
      }
    }

    // Media Session API
    if ('mediaSession' in navigator) {
      navigator.mediaSession.metadata = new MediaMetadata({
        title: item.title,
        artist: item.channel,
        artwork: [{ src: item.thumbnail, sizes: '480x360', type: 'image/jpeg' }]
      })
      navigator.mediaSession.setActionHandler('play', () => { audioRef.current?.play(); setIsPlaying(true) })
      navigator.mediaSession.setActionHandler('pause', () => { audioRef.current?.pause(); setIsPlaying(false) })
      navigator.mediaSession.setActionHandler('nexttrack', () => playNextRef.current?.())
      navigator.mediaSession.setActionHandler('previoustrack', () => playPrevRef.current?.())
    }
  }

  const recoverStream = async (cur, resumeAt = 0, attempt = 1) => {
    const audio = audioRef.current
    if (!cur?.videoId || !audio) return false
    try {
      setStreamError('')
      setBuffering(true)
      pendingResumeTimeRef.current = resumeAt
      let freshUrl = null
      if (attempt === 1) {
        freshUrl = await resolveStreamUrl(cur.videoId, API, { forceRefresh: true })
      } else if (attempt === 2) {
        freshUrl = await findAlternateStreamUrl(cur)
      }
      if (!freshUrl) {
        freshUrl = await resolveStreamUrl(cur.videoId, API, {
          forceRefresh: true,
          useProxyFallback: attempt >= 3,
        })
      }
      audio.src = freshUrl
      audio.preload = 'auto'
      audio.load()
      await audio.play()
      setIsPlaying(true)
      setBuffering(false)
      return true
    } catch (err) {
      if (err?.name === 'AbortError') return true
      setBuffering(false)
      setIsPlaying(false)
      return false
    }
  }

  const togglePlay = async () => {
    const audio = audioRef.current
    if (!audio) return
    if (audio.error || (audio.readyState === 0 && activeItemRef.current)) {
      await recoverStream(activeItemRef.current, audio.currentTime || 0)
      return
    }
    if (audio.paused) {
      try {
        await audio.play()
        setIsPlaying(true)
      } catch {
        if (activeItemRef.current) await recoverStream(activeItemRef.current, audio.currentTime || 0)
      }
    } else {
      audio.pause()
      setIsPlaying(false)
    }
  }

  const toggleLike = async (e, videoId, item) => {
    e.stopPropagation()
    const newVal = !liked[videoId]
    setLiked(prev => ({ ...prev, [videoId]: newVal }))
    try {
      await apiFetch('/api/liked/toggle', {
        method: 'POST',
        body: JSON.stringify({ videoId, title: item?.title || '', thumbnail: item?.thumbnail || '', channel: item?.channel || '' })
      })
    } catch {}
  }

  const playNext = async (manual = false) => {
    if (manual) consecutiveSkipRef.current = 0
    const q = queueRef.current
    const cur = activeItemRef.current
    if (q.length > 1) {
      const idx = q.findIndex(r => r.videoId === cur?.videoId)
      let next
      if (shuffleRef.current) {
        const others = q.filter(r => r.videoId !== cur?.videoId)
        next = others[Math.floor(Math.random() * others.length)]
      } else if (idx !== -1 && idx + 1 < q.length) {
        next = q[idx + 1]
      } else if (repeatRef.current === 'all' && q.length > 0) {
        next = q[0]
      }
      if (next && next.videoId !== cur?.videoId) {
        play(next)
        return
      }
    }

    // Fallback: auto-fetch real-time related tracks when queue is empty or single-track
    try {
      const url = `${API}/api/related?videoId=${encodeURIComponent(cur?.videoId || '')}&title=${encodeURIComponent(cur?.title || '')}&channel=${encodeURIComponent(cur?.channel || '')}`
      const res = await fetch(url)
      const data = await res.json()
      const list = (data.results || []).filter(r => r.videoId && r.videoId !== cur?.videoId)
      if (list.length > 0) {
        const nextQueue = cur ? [cur, ...list] : list
        play(list[0], nextQueue)
        return
      }
    } catch {}

    const recentFallback = (recentlyPlayed || []).filter(r => r.videoId && r.videoId !== cur?.videoId)
    if (recentFallback.length > 0) {
      play(recentFallback[0], recentFallback)
    }
  }

  const playPrev = () => {
    const q = queueRef.current
    const cur = activeItemRef.current
    if (!q.length) return
    const audio = audioRef.current
    if (audio && audio.currentTime > 3) { audio.currentTime = 0; return }
    const idx = q.findIndex(r => r.videoId === cur?.videoId)
    const prev = q[(idx - 1 + q.length) % q.length]
    if (prev) play(prev)
  }
  playNextRef.current = playNext
  playPrevRef.current = playPrev

  const openCard = () => {
    if (!activeItem) return
    if (typeof window !== 'undefined' && window.innerWidth <= 640 && playerBarRef.current) {
      npThumbRectRef.current = barThumbRef.current?.getBoundingClientRect() || null
      const r = playerBarRef.current.getBoundingClientRect()
      const vw = window.innerWidth
      const vh = window.innerHeight
      const top = Math.max(0, Math.round(r.top))
      const right = Math.max(0, Math.round(vw - r.right))
      const bottom = Math.max(0, Math.round(vh - r.bottom))
      const left = Math.max(0, Math.round(r.left))
      setNpThumbInset(`inset(${top}px ${right}px ${bottom}px ${left}px round 32px)`)
    } else {
      npThumbRectRef.current = null
      setNpThumbInset(null)
    }
    setCardClosing(false)
    setCardDismissing(false)
    setCardDragY(0)
    setShowCard(true)
  }

  useLayoutEffect(() => {
    if (!showCard || cardClosing || !npThumbRectRef.current || !npHeroRef.current) return
    const heroEl = npHeroRef.current
    const thumbRect = npThumbRectRef.current
    const heroRect = heroEl.getBoundingClientRect()
    if (!heroRect.width || !heroRect.height) return

    const dx = (thumbRect.left + thumbRect.width / 2) - (heroRect.left + heroRect.width / 2)
    const dy = (thumbRect.top + thumbRect.height / 2) - (heroRect.top + heroRect.height / 2)
    const sx = thumbRect.width / heroRect.width
    const sy = thumbRect.height / heroRect.height

    heroEl.style.transition = 'none'
    heroEl.style.transformOrigin = 'center center'
    heroEl.style.transform = `translate3d(${dx}px, ${dy}px, 0px) scale(${sx}, ${sy})`
    heroEl.style.borderRadius = '50%'
    void heroEl.offsetWidth

    const rafId = requestAnimationFrame(() => {
      heroEl.style.transition = 'transform 0.54s cubic-bezier(0.22, 1, 0.36, 1), border-radius 0.54s cubic-bezier(0.22, 1, 0.36, 1)'
      heroEl.style.transform = 'translate3d(0px, 0px, 0px) scale(1, 1)'
      heroEl.style.borderRadius = '0px'
    })
    return () => cancelAnimationFrame(rafId)
  }, [showCard, cardClosing])

  const closeCard = (fromDrag = false) => {
    if (cardClosing || cardDismissing) return
    setSleepMenuOpen(false)
    setShowVol(false)
    if (fromDrag) {
      setCardDismissing(true)
      setTimeout(() => {
        setShowCard(false)
        setCardDismissing(false)
        setCardDragY(0)
      }, 360)
    } else {
      if (typeof window !== 'undefined' && window.innerWidth <= 640 && playerBarRef.current) {
        const r = playerBarRef.current.getBoundingClientRect()
        const vw = window.innerWidth
        const vh = window.innerHeight
        setNpThumbInset(`inset(${Math.max(0, Math.round(r.top))}px ${Math.max(0, Math.round(vw - r.right))}px ${Math.max(0, Math.round(vh - r.bottom))}px ${Math.max(0, Math.round(r.left))}px round 32px)`)

        if (npHeroRef.current && barThumbRef.current) {
          const heroEl = npHeroRef.current
          const thumbRect = barThumbRef.current.getBoundingClientRect()
          const heroRect = heroEl.getBoundingClientRect()
          if (heroRect.width && heroRect.height) {
            const dx = (thumbRect.left + thumbRect.width / 2) - (heroRect.left + heroRect.width / 2)
            const dy = (thumbRect.top + thumbRect.height / 2) - (heroRect.top + heroRect.height / 2)
            const sx = thumbRect.width / heroRect.width
            const sy = thumbRect.height / heroRect.height
            heroEl.style.transition = 'transform 0.46s cubic-bezier(0.32, 0.72, 0, 1), border-radius 0.46s cubic-bezier(0.32, 0.72, 0, 1)'
            heroEl.style.transformOrigin = 'center center'
            heroEl.style.transform = `translate3d(${dx}px, ${dy}px, 0px) scale(${sx}, ${sy})`
            heroEl.style.borderRadius = '50%'
          }
        }
      }
      setCardClosing(true)
      setTimeout(() => {
        setShowCard(false)
        setCardClosing(false)
        setCardDragY(0)
      }, 480)
    }
  }

  const cycleRepeat = () => setRepeat(r => r === 'off' ? 'all' : r === 'all' ? 'one' : 'off')

  const handleEnter = () => { setLanded(true) }

  const handleAuth = (u) => {
    // clear any previous user's blob cache
    setUser(u)
    setLanded(true)
    setShowAuth(false)
    setRecentSearches([])
    setLiked({})
    setSearchQuery('')
    setSearchSuggestions([])
    setActiveItem(null)
    setTimeout(() => { fetchLiked(); fetchSearchHistory(); fetchPlaylists() }, 100)
  }

  const handleLogout = () => {
    const prevUrl = localStorage.getItem('rx_playing_key')
    if (prevUrl?.startsWith('blob:')) URL.revokeObjectURL(prevUrl)
    localStorage.removeItem('rx_playing_key')
    sessionStorage.clear()
    localStorage.removeItem('rx_token')
    localStorage.removeItem('rx_user')
    localStorage.removeItem('rx_playback_state')
    localStorage.removeItem('ra')
    resetPlaylists()
    setUser(null)
    setLiked({})
    setRecentSearches([])
    setSearchQuery('')
    setSearchSuggestions([])
    setActiveItem(null)
    setIsPlaying(false)
    setLanded(false)
    setShowAuth(false)
  }

  const navigate = (path) => {
    if (path === '/') {
      setSearchQuery('')
    }
    window.location.hash = path
  }

  let content
  if (route === '/' || route === '') {
    content = <Home onPlayTrack={play} activeItem={activeItem} isPlaying={isPlaying} downloading={downloading} liked={liked} onToggleLike={toggleLike} onAmbientChange={setHeroAmbientThumb} recentlyPlayed={recentlyPlayed} recentSearches={recentSearches} refreshNonce={refreshNonce} />
  } else if (route.startsWith('/search')) {
    const params = new URLSearchParams(route.split('?')[1])
    const q = params.get('q') || ''
    content = <Search searchQuery={q} onPlayTrack={play} activeItem={activeItem} isPlaying={isPlaying} downloading={downloading} liked={liked} onToggleLike={toggleLike} refreshNonce={refreshNonce} />
  } else if (route.startsWith('/playlist/')) {
    const type = route.split('/')[2]
    content = <Playlist type={type} onPlayTrack={play} activeItem={activeItem} isPlaying={isPlaying} downloading={downloading} liked={liked} onToggleLike={toggleLike} />
  } else if (route === '/liked') {
    content = <LikedPage onPlayTrack={play} activeItem={activeItem} isPlaying={isPlaying} downloading={downloading} liked={liked} onToggleLike={toggleLike} navigate={navigate} />
  } else if (route === '/radio') {
    content = <RadioPage onPlayTrack={(item, list) => { if (list) setQueue(list); play(item) }} activeItem={activeItem} isPlaying={isPlaying} downloading={downloading} liked={liked} onToggleLike={toggleLike} />
  } else if (route === '/artists') {
    content = <ArtistsPage recentlyPlayed={recentlyPlayed} onPlayTrack={(item, list) => { if (list) setQueue(list); play(item) }} activeItem={activeItem} isPlaying={isPlaying} liked={liked} onToggleLike={toggleLike} />
  } else if (route === '/trends') {
    content = <TrendsPage onPlayTrack={(item, list) => { if (list) setQueue(list); play(item) }} activeItem={activeItem} isPlaying={isPlaying} liked={liked} onToggleLike={toggleLike} />
  } else if (route.startsWith('/my-playlist/')) {
    const id = route.split('/')[2]
    content = <UserPlaylistPage playlistId={id} onPlayTrack={play} onSetQueue={setQueue} onSetRepeat={setRepeat} activeItem={activeItem} isPlaying={isPlaying} navigate={navigate} />
  } else if (route === '/account') {
    content = <AccountPage user={user} navigate={navigate} onLogout={handleLogout} />
  } else {
    content = <Home onPlayTrack={play} activeItem={activeItem} isPlaying={isPlaying} downloading={downloading} liked={liked} onToggleLike={toggleLike} onAmbientChange={setHeroAmbientThumb} recentlyPlayed={recentlyPlayed} recentSearches={recentSearches} refreshNonce={refreshNonce} />
  }

  if (updateRequired) {
    return (
      <div style={{
        minHeight: '100dvh',
        background: 'radial-gradient(circle at 50% 18%, rgba(255, 255, 255, 0.08) 0%, rgba(14, 15, 19, 0.96) 52%, #07080a 100%)',
        color: '#fff',
        display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center',
        padding: 24, textAlign: 'center', fontFamily: "'Plus Jakarta Sans','Inter',sans-serif",
        position: 'relative', overflow: 'hidden',
      }}>
        <div style={{
          position: 'relative', width: '100%', maxWidth: 360,
          padding: '34px 24px 28px', borderRadius: 28,
          background: 'linear-gradient(180deg, rgba(255, 255, 255, 0.09) 0%, rgba(22, 24, 30, 0.68) 100%)',
          backdropFilter: 'blur(14px) saturate(180%)',
          WebkitBackdropFilter: 'blur(14px) saturate(180%)',
          border: '1px solid rgba(255, 255, 255, 0.16)',
          boxShadow: 'inset 0 1px 0 rgba(255, 255, 255, 0.28), 0 24px 64px rgba(0, 0, 0, 0.65)',
          display: 'flex', flexDirection: 'column', alignItems: 'center',
        }}>
          <div style={{
            width: 72, height: 72, borderRadius: 22, marginBottom: 20,
            background: 'linear-gradient(180deg, rgba(255, 255, 255, 0.16) 0%, rgba(255, 255, 255, 0.04) 100%)',
            border: '1px solid rgba(255, 255, 255, 0.24)',
            boxShadow: 'inset 0 1px 0 rgba(255, 255, 255, 0.35), 0 10px 28px rgba(0, 0, 0, 0.35)',
            display: 'flex', alignItems: 'center', justifyContent: 'center', color: '#ffffff',
          }}>
            <Download size={32} strokeWidth={2} />
          </div>
          <h1 style={{ fontSize: 22, fontWeight: 800, letterSpacing: '-0.02em', marginBottom: 8 }}>
            New Release Ready
          </h1>
          <p style={{ fontSize: 13.5, color: 'rgba(255, 255, 255, 0.66)', maxWidth: 300, lineHeight: 1.6, marginBottom: 20 }}>
            {updateRequired.message}
          </p>
          <div style={{
            fontSize: 12, color: 'rgba(255, 255, 255, 0.9)',
            background: 'linear-gradient(180deg, rgba(255, 255, 255, 0.12) 0%, rgba(255, 255, 255, 0.04) 100%)',
            border: '1px solid rgba(255, 255, 255, 0.18)',
            boxShadow: 'inset 0 1px 0 rgba(255, 255, 255, 0.24)',
            borderRadius: 999, padding: '6px 14px', marginBottom: 24, fontWeight: 700,
          }}>
            Version v{updateRequired.latestVersion}
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 10, width: '100%' }}>
            {updateRequired.apkUrl && (
              <a
                href={updateRequired.apkUrl}
                target="_blank"
                rel="noopener noreferrer"
                onClick={(e) => {
                  e.preventDefault()
                  window.open(updateRequired.apkUrl, '_system') || window.open(updateRequired.apkUrl, '_blank')
                }}
                style={{
                  width: '100%',
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8,
                  padding: '13px 22px', borderRadius: 999, textDecoration: 'none',
                  background: 'linear-gradient(180deg, rgba(255, 255, 255, 0.24) 0%, rgba(255, 255, 255, 0.1) 100%)',
                  border: '1px solid rgba(255, 255, 255, 0.32)',
                  boxShadow: 'inset 0 1px 0 rgba(255, 255, 255, 0.45), 0 10px 26px rgba(0, 0, 0, 0.4)',
                  color: '#ffffff',
                  fontSize: 13.5, fontWeight: 700, cursor: 'pointer', fontFamily: 'inherit',
                }}
              >
                <Download size={16} />
                Download New Version
              </a>
            )}
            <button
              type="button"
              onClick={checkAppUpdate}
              disabled={checkingUpdate}
              style={{
                width: '100%',
                display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8,
                padding: '11px 22px', borderRadius: 999,
                border: '1px solid rgba(255, 255, 255, 0.14)',
                background: 'rgba(255, 255, 255, 0.05)',
                color: 'rgba(255, 255, 255, 0.8)',
                fontSize: 13, fontWeight: 600, cursor: 'pointer', fontFamily: 'inherit',
              }}
            >
              <RefreshCw size={15} className={checkingUpdate ? 'spin' : ''} />
              {checkingUpdate ? 'Checking...' : 'Check Again'}
            </button>
          </div>
        </div>
      </div>
    )
  }

  if (!isOnline) {
    return (
      <div style={{
        minHeight: '100vh', background: '#08080a', color: '#fff',
        display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center',
        padding: 24, textAlign: 'center', fontFamily: "'Plus Jakarta Sans','Inter',sans-serif"
      }}>
        <div style={{
          width: 72, height: 72, borderRadius: 20, marginBottom: 20,
          background: 'rgba(30, 215, 96,0.1)', border: '1px solid rgba(30, 215, 96,0.28)',
          display: 'flex', alignItems: 'center', justifyContent: 'center', color: '#1ed760'
        }}>
          <WifiOff size={34} />
        </div>
        <h1 style={{ fontSize: 24, fontWeight: 800, marginBottom: 8 }}>No Internet Connection</h1>
        <p style={{ fontSize: 14, color: '#a1a1aa', maxWidth: 360, lineHeight: 1.6, marginBottom: 24 }}>
          Relaxify requires an active internet connection to search, stream, and download songs.
        </p>
        <button
          type="button"
          onClick={() => { if (navigator.onLine) setIsOnline(true); else window.location.reload() }}
          style={{
            display: 'inline-flex', alignItems: 'center', gap: 8,
            padding: '11px 24px', borderRadius: 100, border: 'none',
            background: 'linear-gradient(135deg,#1ed760,#169c46)', color: '#05190d',
            fontSize: 13, fontWeight: 700, cursor: 'pointer', fontFamily: 'inherit'
          }}
        >
          <RefreshCw size={15} />
          Retry Connection
        </button>
      </div>
    )
  }

  if (!user && (landed || showAuth)) return <Auth onAuth={handleAuth} onBack={() => { setLanded(false); setShowAuth(false) }} />
  if (!landed) return <Landing onEnter={handleEnter} onSignIn={() => { setShowAuth(true); setLanded(true) }} />

  return (
    <>
    <div className="layout">
      <style>{`
        .sidebar-wrap {
          width: 240px; flex-shrink: 0;
          transform: translateX(0);
          transition: width 0.35s cubic-bezier(0.16,1,0.3,1), transform 0.35s cubic-bezier(0.16,1,0.3,1), opacity 0.3s ease;
          opacity: 1; overflow: hidden;
        }
        .sidebar-wrap.closed {
          width: 0; transform: translateX(-20px); opacity: 0;
        }
        .hamburger-btn {
          width: 38px; height: 38px; border-radius: 10px;
          display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 5px;
          background: rgba(255,255,255,0.04); border: 1px solid rgba(255,255,255,0.07);
          cursor: pointer; transition: all 0.25s cubic-bezier(0.34,1.56,0.64,1); flex-shrink: 0;
        }
        .hamburger-btn:hover { background: rgba(255,255,255,0.1); border-color: rgba(255,255,255,0.15); transform: scale(1.08); }
        .hamburger-line {
          width: 16px; height: 2px; background: #a1a1aa; border-radius: 2px;
          transition: all 0.3s cubic-bezier(0.16,1,0.3,1); transform-origin: center;
        }
        .hamburger-btn.open .hamburger-line:nth-child(1) { transform: translateY(7px) rotate(45deg); }
        .hamburger-btn.open .hamburger-line:nth-child(2) { opacity: 0; transform: scaleX(0); }
        .hamburger-btn.open .hamburger-line:nth-child(3) { transform: translateY(-7px) rotate(-45deg); }
        .track-card:hover .track-more-btn { opacity: 1 !important; }
      `}</style>
      <div className="main">
        {((isPlaying && activeItem?.thumbnail) || heroAmbientThumb) && (route === '/' || route === '') ? (
          <div
            className="app-ambient-backdrop"
            style={{ backgroundImage: `url(${(isPlaying && activeItem?.thumbnail) ? activeItem.thumbnail : heroAmbientThumb})` }}
          />
        ) : null}
        <svg aria-hidden="true" style={{ position: 'absolute', width: 0, height: 0, pointerEvents: 'none' }}>
          <defs>
            <linearGradient id="rx-glossy-heart" x1="0%" y1="0%" x2="0%" y2="100%">
              <stop offset="0%" stopColor="#ffffff" />
              <stop offset="48%" stopColor="rgba(255, 255, 255, 0.72)" />
              <stop offset="100%" stopColor="rgba(180, 195, 210, 0.42)" />
            </linearGradient>
          </defs>
        </svg>
        <div className={`sidebar-wrap${sidebarOpen ? '' : ' closed'}`} style={{ position: 'relative', zIndex: 2 }}>
          <Sidebar
            user={user}
            liked={liked}
            onPlayTrack={play}
            activeItem={activeItem}
            isPlaying={isPlaying}
            onLogout={handleLogout}
            navigate={navigate}
            currentRoute={route}
          />
        </div>
        <div style={{ flex: 1, display: 'flex', flexDirection: 'column', overflow: 'clip', position: 'relative', minWidth: 0 }}>
          <div className={`topbar${searchOpen ? ' search-open' : ''}`}>
            {/* Left: logo (shown on mobile) */}
            <div className="topbar-left-group">
              <div className="topbar-left desktop-hidden" onClick={() => navigate('/')}>
                <img src="/logo.svg" alt="Relaxify" className="topbar-logo-icon" style={{ borderRadius: 8 }} />
                <span className="topbar-logo-text">Relax<span>ify</span></span>
              </div>
            </div>

            {/* Right: iOS fluid expandable search + Account hover menu */}
            <div className="topbar-right">
              <div className={`topbar-search-ios${searchOpen ? ' open' : ''}`}>
                <button
                  type="button"
                  className="topbar-icon-btn topbar-search-trigger"
                  title="Search"
                  onClick={() => { setSearchOpen(true); setTimeout(() => searchInputRef.current?.focus(), 80) }}
                >
                  <SearchIcon size={18} />
                </button>

                <form
                  className={`topbar-search-pill${searchFocused ? ' focused' : ''}`}
                  onSubmit={e => { e.preventDefault(); handleSearch() }}
                >
                  <SearchIcon size={17} style={{ flexShrink: 0, color: searchFocused ? '#1ed760' : '#888', transition: 'color 0.2s' }} />
                  <input
                    ref={searchInputRef}
                    enterKeyHint="search"
                    placeholder="Songs, artists, albums..."
                    value={searchQuery}
                    onChange={e => { suppressSuggestionsRef.current = false; setSearchQuery(e.target.value) }}
                    onKeyDown={e => {
                      if (e.key === 'Escape') { setSearchOpen(false); setSearchQuery(''); setSearchSuggestions([]); setShowSuggestions(false) }
                    }}
                    onFocus={() => { suppressSuggestionsRef.current = false; setSearchFocused(true); if (!searchQuery.trim()) setShowRecentSearches(true) }}
                    onBlur={() => setTimeout(() => {
                      setSearchFocused(false); setShowRecentSearches(false); setShowSuggestions(false)
                    }, 180)}
                  />
                  {searchQuery && (
                    <button type="button" className="topbar-clear-btn" onClick={() => { suppressSuggestionsRef.current = false; setSearchQuery(''); setSearchSuggestions([]); searchInputRef.current?.focus() }}>
                      <X size={15} />
                    </button>
                  )}
                </form>

                <button
                  type="button"
                  className="topbar-search-close"
                  onClick={() => { setSearchOpen(false); setSearchQuery(''); setSearchSuggestions([]); setShowRecentSearches(false); setShowSuggestions(false) }}
                >
                  Cancel
                </button>

                {/* Dropdowns */}
                {searchOpen && showRecentSearches && recentSearches.length > 0 && !searchQuery.trim() && (
                  <div className="topbar-recent-searches">
                    <div className="topbar-recent-header">
                      <span>Recent</span>
                      <button onClick={clearAllRecentSearches}>Clear all</button>
                    </div>
                    {recentSearches.map((item, idx) => (
                      <div key={idx} className="topbar-recent-item"
                        onMouseDown={e => { e.preventDefault(); setSearchQuery(item); handleSearch(item) }}>
                        <History size={16} style={{ color: '#777', flexShrink: 0 }} />
                        <span className="topbar-recent-text">{item}</span>
                        <button className="topbar-recent-remove"
                          onMouseDown={e => { e.preventDefault(); e.stopPropagation(); removeRecentSearch(item) }}>
                          <X size={15} />
                        </button>
                      </div>
                    ))}
                  </div>
                )}
                {searchOpen && showSuggestions && searchSuggestions.length > 0 && searchQuery.trim() && (
                  <div className="topbar-recent-searches">
                    {searchSuggestions.map((item, idx) => (
                      <div key={idx} className="topbar-recent-item"
                        onMouseDown={e => { e.preventDefault(); setSearchQuery(item); handleSearch(item) }}>
                        <SearchIcon size={16} style={{ color: '#777', flexShrink: 0 }} />
                        <span className="topbar-recent-text">{item}</span>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* Account pill with hover (desktop) + tap/click (mobile & desktop) dropdown */}
              <div ref={accountWrapRef} className={`topbar-account-wrap${accountMenuOpen ? ' open' : ''}`}>
                <div
                  className="topbar-account-pill"
                  onClick={() => setAccountMenuOpen(v => !v)}
                >
                  <div className="topbar-account-avatar">{user?.name?.[0]?.toUpperCase()}</div>
                  <span className="topbar-user-name">Hi, {user?.name?.split(' ')[0]}</span>
                  <ChevronDown size={14} className="topbar-account-chevron" />
                </div>

                <div className="topbar-account-menu">
                  <div className="topbar-account-card" ref={accountCardRef}>
                    <div className="topbar-account-info">
                      <div className="topbar-account-avatar lg">{user?.name?.[0]?.toUpperCase()}</div>
                      <div style={{ minWidth: 0 }}>
                        <div className="topbar-account-fullname">{user?.name}</div>
                        <div className="topbar-account-email">{user?.email}</div>
                      </div>
                    </div>
                    <div className="topbar-account-divider" />
                    <button type="button" className="topbar-account-item" onClick={() => { setAccountMenuOpen(false); navigate('/account') }}>
                      <UserCog size={16} />
                      <span>Manage Account</span>
                    </button>
                    <button type="button" className="topbar-account-item danger" onClick={() => { setAccountMenuOpen(false); handleLogout() }}>
                      <LogOut size={16} />
                      <span>Sign Out</span>
                    </button>
                  </div>
                </div>
              </div>
            </div>
          </div>

        <div
          ref={contentRef}
          className="content"
          onScroll={handleContentScroll}
          style={showCard ? { overflowY: 'hidden' } : undefined}
          onTouchStart={(e) => {
            if ((contentRef.current?.scrollTop || 0) <= 2 && !pullRefreshing && e.touches.length === 1) {
              pullStartYRef.current = e.touches[0].clientY
              pullYRef.current = 0
            } else {
              pullStartYRef.current = null
            }
          }}
          onTouchMove={(e) => {
            if (pullStartYRef.current === null || pullRefreshing) return
            const dy = e.touches[0].clientY - pullStartYRef.current
            if (dy > 6 && (contentRef.current?.scrollTop || 0) <= 2) {
              const next = Math.min(84, (dy - 6) * 0.55)
              pullYRef.current = next
              setPullY(next)
            } else if (dy <= 0) {
              pullYRef.current = 0
              setPullY(0)
            }
          }}
          onTouchEnd={() => {
            if (pullStartYRef.current === null) return
            pullStartYRef.current = null
            const pulled = pullYRef.current
            pullYRef.current = 0
            if (pulled >= 45) {
              setPullRefreshing(true)
              setPullY(44)
              setRefreshNonce(n => n + 1)
              setTimeout(() => {
                setPullRefreshing(false)
                setPullY(0)
              }, 700)
            } else {
              setPullY(0)
            }
          }}
          onTouchCancel={() => { pullStartYRef.current = null; pullYRef.current = 0; setPullY(0) }}
          onMouseDown={(e) => {
            if (e.button !== 0 || (contentRef.current?.scrollTop || 0) > 2 || pullRefreshing) return
            if (e.target.closest('button, a, input, .track-card')) return
            const startY = e.clientY
            const onMove = (ev) => {
              const dy = ev.clientY - startY
              if (dy > 12 && (contentRef.current?.scrollTop || 0) <= 2) {
                const next = Math.min(84, (dy - 12) * 0.55)
                pullYRef.current = next
                setPullY(next)
              }
            }
            const onUp = () => {
              window.removeEventListener('mousemove', onMove)
              window.removeEventListener('mouseup', onUp)
              const pulled = pullYRef.current
              pullYRef.current = 0
              if (pulled >= 45) {
                setPullRefreshing(true)
                setPullY(44)
                setRefreshNonce(n => n + 1)
                setTimeout(() => { setPullRefreshing(false); setPullY(0) }, 700)
              } else {
                setPullY(0)
              }
            }
            window.addEventListener('mousemove', onMove)
            window.addEventListener('mouseup', onUp)
          }}
        >
          {(pullY > 6 || pullRefreshing) && (
            <div className="ptr-indicator" style={{ height: pullY, opacity: Math.min(1, pullY / 36) }}>
              <div className={`ptr-ios-circle${pullRefreshing ? ' refreshing' : ''}`} style={{ transform: `scale(${Math.min(1, 0.65 + pullY / 110)})` }}>
                <RefreshCw
                  size={16}
                  className={pullRefreshing ? 'spin' : ''}
                  style={{ transform: pullRefreshing ? undefined : `rotate(${pullY * 4.5}deg)` }}
                />
              </div>
            </div>
          )}
          <LazyMotion features={domAnimation}>
            <m.div
              key={route}
              initial={{ opacity: 0, y: 4 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.14, ease: [0.22, 1, 0.36, 1] }}
              style={{ width: '100%' }}
            >
              {content}
            </m.div>
          </LazyMotion>
        </div>
        </div>
      </div>
    </div>

      <audio
        ref={audioRef}
        onTimeUpdate={handleTimeUpdate}
        onLoadedMetadata={handleLoadedMetadata}
        onDurationChange={handleLoadedMetadata}
        onPlay={() => setIsPlaying(true)}
        onPause={() => setIsPlaying(false)}
        onWaiting={() => setBuffering(true)}
        onCanPlay={() => setBuffering(false)}
        onPlaying={() => {
          setBuffering(false)
          consecutiveSkipRef.current = 0
          if (activeItemRef.current?.videoId) {
            streamRetryRef.current = { videoId: activeItemRef.current.videoId, count: 0 }
          }
        }}
        onError={async e => {
          const cur = activeItemRef.current
          const resumeAt = audioRef.current?.currentTime || 0
          preloadedStreamRef.current = { videoId: null, url: null, expiresAt: 0 }
          if (cur?.videoId) {
            const tracker = streamRetryRef.current
            const nextCount = tracker.videoId === cur.videoId ? tracker.count + 1 : 1
            if (nextCount <= 3) {
              streamRetryRef.current = { videoId: cur.videoId, count: nextCount }
              const ok = await recoverStream(cur, resumeAt, nextCount)
              if (ok) return
            }
          }
          if (navigator.onLine && consecutiveSkipRef.current < 3) {
            consecutiveSkipRef.current += 1
            setStreamError('Track unavailable — skipping to next...')
            setTimeout(() => playNextRef.current?.(), 500)
            return
          }
          const m = { 1: 'Aborted', 2: 'Network error', 3: 'Decode error', 4: 'Unsupported format' }
          setStreamError(m[e.target.error?.code] || 'Stream error — tap Play to retry')
          setIsPlaying(false)
          setBuffering(false)
        }}
        style={{ display: 'none' }}
        onEnded={() => {
          if (sleepEndOfTrackRef.current) {
            setSleepEndOfTrack(false)
            setIsPlaying(false)
            return
          }
          const rep = repeatRef.current
          const cur = activeItemRef.current
          if (rep === 'one') {
            audioRef.current.currentTime = 0
            audioRef.current.play()
            return
          }
          // Revoke blob URL of finished song
          const prevUrl = localStorage.getItem('rx_playing_key')
          if (prevUrl) {
            if (prevUrl.startsWith('blob:')) URL.revokeObjectURL(prevUrl)
            localStorage.removeItem('rx_playing_key')
            const cacheKey = `rx_blob_${cur?.videoId}`
            sessionStorage.removeItem(cacheKey)
          }
          if (rep === 'all' || shuffleRef.current) {
            playNext()
          } else {
            playNext()
          }
        }}
      />

      <div
        className={`player-bar${activeItem ? ' visible' : ''}`}
        ref={playerBarRef}
        onPointerMove={(e) => {
          const r = e.currentTarget.getBoundingClientRect()
          if (!r.width || !r.height) return
          e.currentTarget.style.setProperty('--glass-x', `${Math.round(((e.clientX - r.left) / r.width) * 100)}%`)
          e.currentTarget.style.setProperty('--glass-y', `${Math.round(((e.clientY - r.top) / r.height) * 100)}%`)
        }}
      >
        <div className="bar-progress" ref={barSeekRef} onMouseDown={handleBarSeek}>
          <div className="bar-progress-fill" style={{ width: `${progress}%` }} />
        </div>

        <div className="bar-left" onClick={openCard}>
          <div className="bar-thumb-wrap" ref={barThumbRef}>
            {activeItem && <img src={activeItem.thumbnail} alt="" />}
            {isPlaying && (
              <div className="bar-eq">
                {[1,2,3].map(i => <span key={i} className="bar-eq-bar" style={{ animationDelay: `${i * 0.18}s` }} />)}
              </div>
            )}
          </div>
          <div className="bar-info">
            <p className="bar-title">{activeItem?.title}</p>
            <p className="bar-ch">{activeItem?.channel}</p>
          </div>
        </div>

        <div className="bar-center" onClick={e => e.stopPropagation()}>
          <button className="bar-skip" onClick={playPrev}><SkipBack size={20} /></button>
          <button className="bar-play" onClick={togglePlay} disabled={downloading || buffering}>
            {downloading || buffering
              ? <Loader2 size={20} className="spin" />
              : isPlaying
                ? <Pause size={20} fill="currentColor" />
                : <Play size={20} fill="currentColor" style={{ marginLeft: 2 }} />}
          </button>
          <button className="bar-skip" onClick={() => playNext(true)}><SkipForward size={20} /></button>
        </div>

        <div className="bar-right">
          {activeItem && (
            <button
              type="button"
              onClick={() => triggerTrackDownload(activeItem, API)}
              title="Download Audio"
              style={{ background: 'none', border: 'none', cursor: 'pointer', display: 'flex', alignItems: 'center', padding: 4, color: '#a1a1aa', transition: 'color 0.15s' }}
              onMouseEnter={e => e.currentTarget.style.color = '#1ed760'}
              onMouseLeave={e => e.currentTarget.style.color = '#a1a1aa'}
            >
              <Download size={18} />
            </button>
          )}
          <button
            type="button"
            className="bar-like"
            style={{ background: 'none', border: 'none', padding: 4, display: 'flex', alignItems: 'center', color: liked[activeItem?.videoId] ? '#1ed760' : '#3a3a3a' }}
            onClick={e => activeItem && toggleLike(e, activeItem.videoId, activeItem)}
          >
            <Heart size={19} fill={liked[activeItem?.videoId] ? '#1ed760' : 'none'} />
          </button>
          <button className="bar-expand" onClick={openCard}>
            <ChevronUp size={20} />
          </button>
        </div>

        {streamError && <p className="bar-err">{streamError}</p>}
      </div>

      {/* iOS 26 / BitChord Floating Liquid Glass Bottom Nav (Mobile) */}
      <LazyMotion features={domAnimation}>
        <div className="ios-bottom-progressive-blur" aria-hidden="true" />
        <div className={`ios-bottom-nav-wrap${navCollapsed ? ' collapsed' : ''}`}>
          <nav
            ref={navPillRef}
            className="ios-bottom-nav-pill"
            aria-label="Primary Navigation"
            onPointerDown={(e) => {
              if (navCollapsed) return
              navDragStartRef.current = { x: e.clientX, moved: false }
            }}
            onPointerMove={(e) => {
              const r = e.currentTarget.getBoundingClientRect()
              if (r.width && r.height) {
                e.currentTarget.style.setProperty('--glass-x', `${Math.round(((e.clientX - r.left) / r.width) * 100)}%`)
                e.currentTarget.style.setProperty('--glass-y', `${Math.round(((e.clientY - r.top) / r.height) * 100)}%`)
              }
              const start = navDragStartRef.current
              if (!start || navCollapsed) return
              if (!start.moved && Math.abs(e.clientX - start.x) > 8) {
                start.moved = true
                setNavDragging(true)
              }
              if (start.moved) updateNavFromClientX(e.clientX, true)
            }}
            onPointerUp={() => {
              navDragStartRef.current = null
              setNavDragging(false)
              setNavDragPct(null)
            }}
            onPointerCancel={() => {
              navDragStartRef.current = null
              setNavDragging(false)
              setNavDragPct(null)
            }}
          >
            {(() => {
              const isTabActive = (path) => {
                if (path === '/') return route === '/' || route.startsWith('/playlist/')
                if (path === '/liked') return route === '/liked' || route.startsWith('/my-playlist/')
                return route === path || route.startsWith(path + '/')
              }
              const rawIdx = NAV_TABS.findIndex(t => isTabActive(t.path))
              const activeIdx = rawIdx >= 0 ? rawIdx : 0
              const activeTab = NAV_TABS[activeIdx]
              const ActiveIcon = activeTab.Icon
              return (
                <>
                  <div className={`ios-nav-expanded-row${navCollapsed ? ' hidden' : ''}`}>
                    <div
                      className={`ios-nav-droplet${navDragging ? ' dragging' : ''}`}
                      style={{
                        transform: navDragPct !== null
                          ? `translate3d(${navDragPct}%, 0, 0) scaleX(1.12) scaleY(0.9)`
                          : `translate3d(${activeIdx * 100}%, 0, 0)`,
                      }}
                    >
                      <span key={route} className="ios-nav-droplet-glint" />
                    </div>
                    {NAV_TABS.map(({ path, label, Icon }) => {
                      const active = isTabActive(path)
                      return (
                        <button
                          key={path}
                          type="button"
                          className={`ios-nav-tab${active ? ' active' : ''}`}
                          onClick={() => { setNavCollapsed(false); navigate(path) }}
                        >
                          <Icon size={18} strokeWidth={active ? 2.3 : 1.9} />
                          <span>{label}</span>
                        </button>
                      )
                    })}
                  </div>
                  <button
                    type="button"
                    className={`ios-nav-collapsed-pill${navCollapsed ? ' visible' : ''}`}
                    onClick={() => setNavCollapsed(false)}
                  >
                    <ActiveIcon size={18} strokeWidth={2.2} />
                    <span>{activeTab.label}</span>
                  </button>
                </>
              )
            })()}
          </nav>

          <button
            type="button"
            className={`ios-nav-search-circle${searchOpen ? ' active' : ''}`}
            aria-label="Search"
            onClick={() => {
              setNavCollapsed(false)
              setSearchOpen(true)
              setTimeout(() => searchInputRef.current?.focus(), 80)
            }}
          >
            <SearchIcon size={19} strokeWidth={2.1} />
          </button>
        </div>
      </LazyMotion>

      <LazyMotion features={domAnimation}>
        {showCard && activeItem && (
          <m.div
            key="np-overlay"
            className="np-overlay"
            initial={{ opacity: 0 }}
            animate={(cardClosing || cardDismissing)
              ? { opacity: 0 }
              : { opacity: cardDragY > 0 ? Math.max(0.15, 1 - cardDragY / 440) : 1 }
            }
            transition={(cardClosing || cardDismissing)
              ? { duration: 0.44, delay: 0.02, ease: [0.32, 0.72, 0, 1] }
              : { duration: 0.36, ease: [0.22, 1, 0.36, 1] }
            }
            onClick={() => closeCard(false)}
          >
            <m.div
              className="np-card"
              initial={npThumbInset
                ? { clipPath: npThumbInset, opacity: 0.96, scale: 0.98 }
                : { opacity: 0, scale: 0.94, y: 24 }
              }
              animate={cardDismissing
                ? {
                    y: typeof window !== 'undefined' ? window.innerHeight : 800,
                    opacity: 0,
                    scale: 0.94,
                  }
                : cardClosing
                  ? (npThumbInset
                      ? { clipPath: npThumbInset, scale: 0.98, opacity: 0 }
                      : { opacity: 0, scale: 0.94, y: 24 })
                  : (npThumbInset
                      ? {
                          clipPath: 'inset(0px 0px 0px 0px round 0px)',
                          opacity: 1,
                          scale: cardDragY > 0 ? Math.max(0.94, 1 - cardDragY / 2800) : 1,
                          y: cardDragY,
                        }
                      : { opacity: 1, scale: 1, y: cardDragY })
              }
              transition={cardDragStartRef.current !== null && !cardClosing && !cardDismissing
                ? { duration: 0 }
                : cardDismissing
                  ? { duration: 0.34, ease: [0.32, 0.72, 0, 1] }
                  : cardClosing
                    ? (npThumbInset
                        ? {
                            clipPath: { duration: 0.46, ease: [0.32, 0.72, 0, 1] },
                            scale: { duration: 0.46, ease: [0.32, 0.72, 0, 1] },
                            opacity: { duration: 0.14, delay: 0.32, ease: 'easeIn' },
                          }
                        : { duration: 0.28, ease: [0.32, 0.72, 0, 1] })
                    : npThumbInset
                      ? {
                          clipPath: { duration: 0.54, ease: [0.22, 1, 0.36, 1] },
                          scale: { duration: 0.54, ease: [0.22, 1, 0.36, 1] },
                          y: { type: 'spring', stiffness: 360, damping: 32 },
                          opacity: { duration: 0.2, ease: 'easeOut' },
                        }
                      : { type: 'spring', stiffness: 380, damping: 32, mass: 0.8 }
              }
                style={{
                  '--np-rgb': npTheme.rgb,
                  '--np-rgb2': npTheme.rgb2,
                  '--np-fg': npTheme.fg,
                }}
                onClick={e => e.stopPropagation()}
                onTouchStart={(e) => {
                  if (e.target.closest('button, input, .np-seek, .np-vol-vert, .np-lyrics-scroll, .np-sleep-backdrop')) return
                  cardDragStartRef.current = e.touches[0].clientY
                  cardDragYRef.current = 0
                }}
                onTouchMove={(e) => {
                  if (cardDragStartRef.current === null) return
                  const dy = e.touches[0].clientY - cardDragStartRef.current
                  if (dy > 0) {
                    cardDragYRef.current = dy
                    setCardDragY(dy)
                  }
                }}
                onTouchEnd={() => {
                  if (cardDragStartRef.current === null) return
                  cardDragStartRef.current = null
                  const dragged = cardDragYRef.current
                  cardDragYRef.current = 0
                  if (dragged > 75) closeCard(true)
                  else setCardDragY(0)
                }}
                onTouchCancel={() => { cardDragStartRef.current = null; cardDragYRef.current = 0; setCardDragY(0) }}
                onMouseDown={(e) => {
                  if (e.button !== 0 || e.target.closest('button, input, .np-seek, .np-vol-vert, .np-lyrics-scroll, .np-sleep-backdrop')) return
                  const startY = e.clientY
                  cardDragStartRef.current = startY
                  cardDragYRef.current = 0
                  const onMove = (ev) => {
                    const dy = ev.clientY - startY
                    if (dy > 0) {
                      cardDragYRef.current = dy
                      setCardDragY(dy)
                    }
                  }
                  const onUp = () => {
                    window.removeEventListener('mousemove', onMove)
                    window.removeEventListener('mouseup', onUp)
                    cardDragStartRef.current = null
                    const dragged = cardDragYRef.current
                    cardDragYRef.current = 0
                    if (dragged > 75) closeCard(true)
                    else setCardDragY(0)
                  }
                  window.addEventListener('mousemove', onMove)
                  window.addEventListener('mouseup', onUp)
                }}
              >
                <div className="np-card-bg" style={{ backgroundImage: `url(${activeItem.thumbnail})` }} />
                <div className="np-mesh-bg" aria-hidden="true">
                  <span className="np-mesh-blob b1" />
                  <span className="np-mesh-blob b2" />
                </div>
                <div className="np-card-dim" />

                <m.div
                  className="np-card-body"
                  initial={false}
                  animate={{ opacity: 1, y: 0 }}
                >
              <div className="np-drag-handle" />

              <div className="np-header">
                <button className="np-close" onClick={() => { setSleepMenuOpen(false); closeCard() }}>
                  <ChevronDown size={22} />
                </button>
                <div className="np-label-wrap">
                  {(sleepTargetAt || sleepEndOfTrack) && (
                    <button
                      type="button"
                      className="np-sleep-badge"
                      onClick={() => setSleepMenuOpen(v => !v)}
                      title="Sleep Timer Active"
                    >
                      <Moon size={11} />
                      <span>{sleepEndOfTrack ? 'End of track' : fmt(sleepRemainingSec)}</span>
                    </button>
                  )}
                </div>
                <div className="np-header-right">
                  <div className="np-vol-wrap" ref={volWrapRef}>
                    {showVol && (
                      <div className="np-vol-popup">
                        <span className="np-vol-pct">{Math.round(volume * 100)}</span>
                        <div className="np-vol-vert" ref={volBarVertRef} onMouseDown={handleVolume}>
                          <div className="np-vol-vert-rail" />
                          <div className="np-vol-vert-fill" style={{ height: `${volume * 100}%` }}>
                            <div className="np-vol-vert-thumb" />
                          </div>
                        </div>
                      </div>
                    )}
                    <button className={`np-vol-btn np-icon-btn${showVol ? ' active' : ''}`} onClick={() => setShowVol(v => !v)} title="Volume">
                      {volume === 0 ? <VolumeX size={17} /> : volume < 0.5 ? <Volume1 size={17} /> : <Volume2 size={17} />}
                    </button>
                  </div>
                  <button
                    type="button"
                    className="np-like np-icon-btn"
                    title={liked[activeItem.videoId] ? 'Unlike' : 'Like'}
                    style={{ color: liked[activeItem.videoId] ? `rgb(${npTheme.rgb})` : 'rgba(255,255,255,0.55)' }}
                    onClick={e => toggleLike(e, activeItem.videoId, activeItem)}
                  >
                    <Heart size={17} fill={liked[activeItem.videoId] ? `rgb(${npTheme.rgb})` : 'none'} />
                  </button>
                  <button
                    type="button"
                    className={`np-icon-btn${showLyrics ? ' active' : ''}`}
                    title={showLyrics ? 'Show Album Art' : 'Show Live Lyrics'}
                    onClick={() => setShowLyrics(v => !v)}
                  >
                    <Mic2 size={17} />
                  </button>
                  <button
                    type="button"
                    className={`np-icon-btn${queueMenuOpen ? ' active' : ''}`}
                    title="Up Next Queue"
                    onClick={e => { e.stopPropagation(); setSleepMenuOpen(false); setQueueMenuOpen(v => !v) }}
                  >
                    <ListOrdered size={17} />
                  </button>
                  <button
                    type="button"
                    className={`np-icon-btn${(sleepTargetAt || sleepEndOfTrack || sleepMenuOpen) ? ' active' : ''}`}
                    title="Sleep Timer"
                    onClick={e => { e.stopPropagation(); setQueueMenuOpen(false); setSleepPendingMin(null); setSleepMenuOpen(v => !v) }}
                  >
                    <Moon size={17} />
                  </button>
                  <button
                    ref={npMenuBtnRef}
                    type="button"
                    className={`np-icon-btn${npMenuOpen ? ' active' : ''}`}
                    title="Add to Playlist / Download"
                    onClick={e => { e.stopPropagation(); setNpMenuOpen(v => !v) }}
                  >
                    <ListPlus size={17} />
                  </button>
                  {npMenuOpen && (
                    <TrackMenu
                      item={activeItem}
                      anchorRef={npMenuBtnRef}
                      onClose={() => setNpMenuOpen(false)}
                      liked={liked}
                      onToggleLike={toggleLike}
                    />
                  )}
                </div>
              </div>

              {queueMenuOpen && (
                <div
                  className="np-sleep-backdrop"
                  onClick={() => setQueueMenuOpen(false)}
                  onWheel={e => e.stopPropagation()}
                  onTouchMove={e => e.stopPropagation()}
                >
                  <div className="np-sleep-sheet" style={{ maxHeight: 360, display: 'flex', flexDirection: 'column' }} onClick={e => e.stopPropagation()}>
                    <div className="np-sleep-head">
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                        <ListOrdered size={17} style={{ color: `rgb(${npTheme.rgb})` }} />
                        <span>Up Next</span>
                      </div>
                      <span className="np-sleep-live">
                        {(() => {
                          const curIdx = queue.findIndex(x => x.videoId === activeItem?.videoId)
                          const visibleCount = curIdx > 0 ? queue.length - curIdx : queue.length
                          return `${visibleCount} tracks`
                        })()}
                      </span>
                    </div>
                    <div style={{ overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 4, scrollbarWidth: 'none' }}>
                      {(() => {
                        const curIdx = queue.findIndex(x => x.videoId === activeItem?.videoId)
                        const visibleQueue = curIdx > 0 ? queue.slice(curIdx) : queue
                        if (visibleQueue.length === 0) {
                          return (
                            <div style={{ padding: '24px 8px', textAlign: 'center', color: '#71717a', fontSize: 13 }}>
                              Queue is empty. Play a song to start Up Next radio.
                            </div>
                          )
                        }
                        return visibleQueue.map((qItem, idx) => {
                          const isCur = qItem.videoId === activeItem?.videoId
                          return (
                            <div
                              key={`${qItem.videoId}-${idx}`}
                              className={`np-sleep-opt${isCur ? ' selected' : ''}`}
                              style={{ gap: 10, padding: '8px 10px' }}
                              onClick={() => { play(qItem); setQueueMenuOpen(false) }}
                            >
                              <img src={qItem.thumbnail} alt="" style={{ width: 36, height: 36, borderRadius: 8, objectFit: 'cover', flexShrink: 0 }} />
                              <div style={{ flex: 1, minWidth: 0 }}>
                                <div style={{ fontSize: 13, fontWeight: 600, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{qItem.title}</div>
                                <div style={{ fontSize: 11, color: 'rgba(255,255,255,0.45)', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{qItem.channel}</div>
                              </div>
                              {isCur && <span className="np-sleep-dot" />}
                            </div>
                          )
                        })
                      })()}
                    </div>
                  </div>
                </div>
              )}

              {sleepMenuOpen && (
                <div
                  className="np-sleep-backdrop"
                  onClick={() => { setSleepPendingMin(null); setSleepMenuOpen(false) }}
                  onWheel={e => e.stopPropagation()}
                  onTouchMove={e => e.stopPropagation()}
                >
                  <div className="np-sleep-sheet" onClick={e => e.stopPropagation()}>
                    <div className="np-sleep-head">
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                        <Moon size={17} style={{ color: `rgb(${npTheme.rgb})` }} />
                        <span>{sleepPendingMin ? 'When timer ends' : 'Sleep Timer'}</span>
                      </div>
                      {(sleepTargetAt || sleepEndOfTrack) && !sleepPendingMin && (
                        <span className="np-sleep-live">
                          {sleepEndOfTrack ? 'Ends after track' : `${fmt(sleepRemainingSec)} left`}
                        </span>
                      )}
                    </div>

                    {sleepPendingMin ? (
                      <div className="np-sleep-options">
                        <button
                          type="button"
                          className="np-sleep-opt np-sleep-choice"
                          onClick={() => startSleepTimer(sleepPendingMin, false)}
                        >
                          <div className="np-sleep-choice-left">
                            <Pause size={16} style={{ color: `rgb(${npTheme.rgb})` }} />
                            <div>
                              <div className="np-sleep-choice-title">Stop immediately</div>
                              <div className="np-sleep-sub">
                                Pause after {sleepPendingMin >= 60 ? `${Math.floor(sleepPendingMin / 60)}h ${sleepPendingMin % 60 ? `${sleepPendingMin % 60}m` : ''}`.trim() : `${sleepPendingMin}m`}
                              </div>
                            </div>
                          </div>
                          <ChevronRight size={16} style={{ color: 'rgba(255,255,255,0.35)' }} />
                        </button>
                        <button
                          type="button"
                          className="np-sleep-opt np-sleep-choice"
                          onClick={() => startSleepTimer(sleepPendingMin, true)}
                        >
                          <div className="np-sleep-choice-left">
                            <Music size={16} style={{ color: `rgb(${npTheme.rgb})` }} />
                            <div>
                              <div className="np-sleep-choice-title">Finish current track</div>
                              <div className="np-sleep-sub">
                                Wait for song to end after {sleepPendingMin >= 60 ? `${Math.floor(sleepPendingMin / 60)}h ${sleepPendingMin % 60 ? `${sleepPendingMin % 60}m` : ''}`.trim() : `${sleepPendingMin}m`}
                              </div>
                            </div>
                          </div>
                          <ChevronRight size={16} style={{ color: 'rgba(255,255,255,0.35)' }} />
                        </button>
                        <button
                          type="button"
                          className="np-sleep-back"
                          onClick={() => setSleepPendingMin(null)}
                        >
                          ← Change time
                        </button>
                      </div>
                    ) : (
                      <>
                        <div className="np-sleep-dial">
                          <div className="np-sleep-col">
                            <button type="button" className="np-dial-step" onClick={() => setSleepHours(h => (h + 1) % 13)}><ChevronUp size={16} /></button>
                            <span className="np-dial-val">{String(sleepHours).padStart(2, '0')}</span>
                            <span className="np-dial-unit">hr</span>
                            <button type="button" className="np-dial-step" onClick={() => setSleepHours(h => (h + 12) % 13)}><ChevronDown size={16} /></button>
                          </div>
                          <span className="np-dial-colon">:</span>
                          <div className="np-sleep-col">
                            <button type="button" className="np-dial-step" onClick={() => setSleepMins(m => (m + 1) % 60)}><ChevronUp size={16} /></button>
                            <span className="np-dial-val">{String(sleepMins).padStart(2, '0')}</span>
                            <span className="np-dial-unit">min</span>
                            <button type="button" className="np-dial-step" onClick={() => setSleepMins(m => (m + 59) % 60)}><ChevronDown size={16} /></button>
                          </div>
                        </div>

                        <div className="np-sleep-presets">
                          {[
                            { label: '5m', min: 5 },
                            { label: '10m', min: 10 },
                            { label: '15m', min: 15 },
                            { label: '30m', min: 30 },
                            { label: '1h', min: 60 },
                          ].map(p => (
                            <button
                              key={p.label}
                              type="button"
                              className={`np-sleep-chip${(sleepHours * 60 + sleepMins) === p.min ? ' active' : ''}`}
                              onClick={() => {
                                setSleepHours(Math.floor(p.min / 60))
                                setSleepMins(p.min % 60)
                                setSleepPendingMin(p.min)
                              }}
                            >
                              {p.label}
                            </button>
                          ))}
                        </div>

                        <button
                          type="button"
                          className="np-sleep-save"
                          disabled={sleepHours === 0 && sleepMins === 0}
                          onClick={() => setSleepPendingMin(sleepHours * 60 + sleepMins)}
                        >
                          Set Timer ({sleepHours > 0 ? `${sleepHours}h ` : ''}{sleepMins}m)
                        </button>

                        {(sleepTargetAt || sleepEndOfTrack) && (
                          <button type="button" className="np-sleep-off" onClick={() => startSleepTimer(0)}>
                            Turn off timer
                          </button>
                        )}
                      </>
                    )}
                  </div>
                </div>
              )}

              {showLyrics ? (
                <div className="np-lyrics-wrap">
                  {lyricsLoading ? (
                    <div className="np-lyrics-empty">
                      <Loader2 size={26} className="spin" style={{ color: `rgb(${npTheme.rgb})` }} />
                      <span>Finding synced lyrics...</span>
                    </div>
                  ) : displayLyrics.length > 0 ? (
                    <div className="np-lyrics-scroll">
                      {displayLyrics.map((line, i) => {
                        const isCur = i === activeLyricIdx
                        const isPast = i < activeLyricIdx
                        return (
                          <div
                            key={line.key}
                            ref={isCur ? activeLyricRef : null}
                            className={`np-lyric-line${line.isBreak ? ' is-break' : ''}${isCur ? ' active' : ''}${isPast ? ' past' : ''}`}
                            onClick={() => {
                              if (audioRef.current) {
                                audioRef.current.currentTime = line.time
                                setRawTime(line.time)
                              }
                            }}
                          >
                            {line.isBreak ? (
                              <span className="np-lyric-dots" aria-label="Instrumental">
                                <span /><span /><span />
                              </span>
                            ) : line.text}
                          </div>
                        )
                      })}
                    </div>
                  ) : lyricsData.plain ? (
                    <div className="np-lyrics-scroll">
                      <p className="np-lyrics-plain">{lyricsData.plain}</p>
                    </div>
                  ) : (
                    <div className="np-lyrics-empty">
                      <Mic2 size={28} style={{ color: '#52525b' }} />
                      <span>{lyricsData.disabled ? 'Lyrics not available for mashups & long mixes' : 'Lyrics not available for this track'}</span>
                    </div>
                  )}
                </div>
              ) : (
                <>
                  <div className="np-cover-hero" ref={npHeroRef}>
                    <img src={activeItem.thumbnail} alt="" />
                    <div className="np-cover-hero-fade" />
                  </div>
                  <div className="np-art-wrap">
                    <div className={`np-disc${isPlaying ? ' spinning' : ''}`}>
                      <img src={activeItem.thumbnail} alt="" className="np-disc-img" />
                      <div className="np-disc-grooves" />
                      <div className="np-disc-hole" />
                    </div>
                  </div>
                </>
              )}

              <div className="np-meta np-meta-apple">
                <div className="np-meta-text">
                  <p className="np-title">{activeItem.title}</p>
                  <p className="np-ch">{activeItem.channel}</p>
                </div>
                <div className="np-meta-actions">
                  <button
                    type="button"
                    className={`np-meta-icon${liked[activeItem.videoId] ? ' active' : ''}`}
                    onClick={e => toggleLike(e, activeItem.videoId, activeItem)}
                    aria-label="Like"
                  >
                    <Heart size={18} fill={liked[activeItem.videoId] ? '#ffffff' : 'none'} />
                  </button>
                  <button
                    type="button"
                    className="np-meta-icon"
                    onClick={e => { e.stopPropagation(); setNpMenuOpen(v => !v) }}
                    aria-label="More options"
                  >
                    <MoreHorizontal size={18} />
                  </button>
                </div>
              </div>

              <div className="np-seek-wrap">
                <div className="np-seek" ref={cardSeekRef} onMouseDown={handleCardSeek}>
                  <div className="np-seek-rail" />
                  <div className="np-seek-fill" style={{ width: `${progress}%` }}>
                    <div className="np-seek-thumb" />
                  </div>
                </div>
                <div className="np-times">
                  <span>{currentTime}</span>
                  <span>{duration}</span>
                </div>
              </div>

              <div className="np-controls">
                <button className={`np-btn-sm${shuffle ? ' np-btn-active' : ''}`} onClick={() => setShuffle(v => !v)}>
                  <Shuffle size={19} />
                </button>
                <button className="np-btn-md" onClick={playPrev}>
                  <SkipBack size={22} />
                </button>
                <button className="np-btn-play" onClick={togglePlay} disabled={downloading || buffering}>
                  {downloading || buffering
                    ? <Loader2 size={26} className="spin" />
                    : isPlaying
                      ? <Pause size={26} fill="currentColor" />
                      : <Play size={26} fill="currentColor" style={{ marginLeft: 3 }} />}
                </button>
                <button className="np-btn-md" onClick={() => playNext(true)}>
                  <SkipForward size={22} />
                </button>
                <button className={`np-btn-sm${repeat !== 'off' ? ' np-btn-active' : ''}`} onClick={cycleRepeat}>
                  {repeat === 'one' ? <Repeat1 size={19} /> : <Repeat size={19} />}
                </button>
              </div>

              {/* Apple Music Horizontal Volume Bar + Bottom 3-Icon Dock (Mobile) */}
              <div className="np-vol-horizontal">
                <VolumeX size={15} className="np-vol-h-icon" onClick={() => {
                  const next = volume > 0 ? 0 : 0.7
                  if (audioRef.current) audioRef.current.volume = next
                  setVolume(next)
                }} />
                <input
                  type="range"
                  min={0}
                  max={1}
                  step={0.01}
                  value={volume}
                  aria-label="Volume"
                  className="np-vol-range"
                  onChange={e => {
                    const v = parseFloat(e.target.value)
                    if (audioRef.current) audioRef.current.volume = v
                    setVolume(v)
                    try { localStorage.setItem('rx_volume', String(v)) } catch {}
                  }}
                />
                <Volume2 size={15} className="np-vol-h-icon" />
              </div>

              <div className="np-bottom-dock">
                <button
                  type="button"
                  className={`np-dock-btn${showLyrics ? ' active' : ''}`}
                  onClick={() => setShowLyrics(v => !v)}
                  title="Lyrics"
                >
                  <Mic2 size={18} />
                </button>
                <button
                  type="button"
                  className={`np-dock-btn${(sleepTargetAt || sleepEndOfTrack || sleepMenuOpen) ? ' active' : ''}`}
                  onClick={e => { e.stopPropagation(); setQueueMenuOpen(false); setSleepPendingMin(null); setSleepMenuOpen(v => !v) }}
                  title="Sleep Timer"
                >
                  <Moon size={18} />
                </button>
                <button
                  type="button"
                  className={`np-dock-btn${queueMenuOpen ? ' active' : ''}`}
                  onClick={e => { e.stopPropagation(); setSleepMenuOpen(false); setQueueMenuOpen(v => !v) }}
                  title="Up Next Queue"
                >
                  <ListOrdered size={18} />
                </button>
                <button
                  type="button"
                  className="np-dock-btn"
                  onClick={() => triggerTrackDownload(activeItem, API)}
                  title="Download Audio"
                >
                  <Download size={18} />
                </button>
              </div>

              {streamError && <p className="np-err">{streamError}</p>}
                </m.div>
              </m.div>
            </m.div>
          )}
      </LazyMotion>
    </>
  )
}

export default function App() {
  return (
    <PlaylistProvider>
      <AppInner />
    </PlaylistProvider>
  )
}
