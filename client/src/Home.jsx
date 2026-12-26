import { useState, useEffect, useRef } from 'react';
import {
  Play, Pause, Heart, MoreVertical, Loader2, AlertCircle,
  CheckCircle2, RefreshCw, TrendingUp, Music, Disc3,
  ListMusic, Sparkles, Flame, ChevronLeft, ChevronRight, History
} from 'lucide-react';
import TrackMenu from './TrackMenu';
import { getCachedDuration, useMissingDurations } from './format';

const API = import.meta.env.VITE_API_URL || '';

// Per-card wrapper that holds its own anchorRef
function TrackCard({ item, list, activeItem, isPlaying, downloading, liked, onPlayTrack, onToggleLike, playlistKey, menuOpen, setMenuOpen }) {
  const btnRef = useRef(null)
  const isActive = activeItem?.videoId === item.videoId
  const isOpen = menuOpen === item.videoId

  return (
    <div style={{ position: 'relative' }}
      className={`track-card${isActive ? ' active' : ''}${isActive && downloading ? ' loading' : ''}`}>

      {/* Thumbnail */}
      <div className="track-thumb" onClick={() => onPlayTrack(item)}>
        <img src={item.thumbnail} alt={item.title} />
        <div className="track-overlay">
          <div className="play-icon">
            {isActive && downloading
              ? <Loader2 size={20} className="spin" style={{ color: '#05190d' }} />
              : isActive && isPlaying
                ? <Pause size={20} fill="#05190d" stroke="#05190d" />
                : <Play size={20} fill="#05190d" stroke="#05190d" style={{ marginLeft: 2 }} />}
          </div>
          <button
            type="button"
            className="like-btn"
            style={{ background: 'none', border: 'none', padding: 0, display: 'flex', alignItems: 'center', color: liked[item.videoId] ? '#1ed760' : '#fff' }}
            onClick={e => onToggleLike(e, item.videoId, item)}>
            <Heart size={18} fill={liked[item.videoId] ? '#1ed760' : 'none'} />
          </button>
        </div>
      </div>

      {/* Info */}
      <div
        className="track-info"
        style={{ cursor: 'pointer' }}
        onClick={() => playlistKey ? (window.location.hash = `/playlist/${playlistKey}`) : onPlayTrack(item)}
      >
        <p className="track-title">{item.title}</p>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8, marginTop: 4 }}>
          <p className="track-channel" style={{ marginTop: 0, flex: 1, minWidth: 0 }}>{item.channel}</p>
          {getCachedDuration(item.videoId, item.duration) && (
            <span style={{ fontSize: 11, fontWeight: 600, color: '#8b9199', fontVariantNumeric: 'tabular-nums', flexShrink: 0 }}>
              {getCachedDuration(item.videoId, item.duration)}
            </span>
          )}
        </div>
      </div>

      {/* ⋮ button — outside thumb, uses ref for portal positioning */}
      <button ref={btnRef}
        onClick={e => { e.stopPropagation(); setMenuOpen(isOpen ? null : item.videoId) }}
        className="track-more-btn"
        style={{ position: 'absolute', top: 8, right: 8, width: 30, height: 30, borderRadius: '50%', background: 'rgba(0,0,0,0.55)', backdropFilter: 'blur(8px)', WebkitBackdropFilter: 'blur(8px)', border: '1px solid rgba(255,255,255,0.12)', cursor: 'pointer', display: 'flex', alignItems: 'center', justifyContent: 'center', color: '#fff', zIndex: 4, padding: 0 }}>
        <MoreVertical size={16} />
      </button>

      {/* Menu portal */}
      {isOpen && (
        <TrackMenu
          item={item}
          anchorRef={btnRef}
          onClose={() => setMenuOpen(null)}
          liked={liked}
          onToggleLike={onToggleLike}
        />
      )}
    </div>
  )
}

export default function Home({ onPlayTrack, activeItem, isPlaying, downloading, liked, onToggleLike, onAmbientChange, recentlyPlayed = [], recentSearches = [], refreshNonce = 0 }) {
  const [playlists, setPlaylists] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [syncing, setSyncing] = useState(false);
  const [lastSync, setLastSync] = useState(null);
  const [menuOpen, setMenuOpen] = useState(null);
  const [heroIdx, setHeroIdx] = useState(0);
  const [heroPaused, setHeroPaused] = useState(false);
  const [recommended, setRecommended] = useState([]);
  const [recReason, setRecReason] = useState('');
  const [recAi, setRecAi] = useState(false);
  const homeRef = useRef(null);

  const heroSlides = playlists.trending || [];

  useEffect(() => {
    if (heroSlides.length <= 1 || heroPaused) return;
    const t = setInterval(() => {
      setHeroIdx(i => (i + 1) % heroSlides.length);
    }, 4500);
    return () => clearInterval(t);
  }, [heroSlides.length, heroPaused]);

  useEffect(() => {
    if (heroIdx >= heroSlides.length && heroSlides.length > 0) {
      setHeroIdx(0);
    }
  }, [heroSlides.length, heroIdx]);

  useEffect(() => {
    const slideThumb = heroSlides[heroIdx]?.thumbnail || '';
    onAmbientChange?.(slideThumb);
  }, [heroIdx, heroSlides, onAmbientChange]);

  useEffect(() => {
    fetchPlaylists();
    const interval = setInterval(fetchPlaylists, 1800000);
    const onOnline = () => {
      setError(prev => {
        if (prev) fetchPlaylists();
        return prev;
      });
    };
    window.addEventListener('online', onOnline);
    return () => {
      clearInterval(interval);
      window.removeEventListener('online', onOnline);
    };
  }, []);

  useEffect(() => {
    const content = document.querySelector('.content');
    if (!content) return;
    let rafId = 0;
    const updateScroll = () => {
      rafId = 0;
      const topbar = document.querySelector('.topbar');
      if (topbar) topbar.classList.toggle('scrolled', content.scrollTop > 10);
      const ambient = document.querySelector('.app-ambient-backdrop');
      if (ambient) {
        ambient.style.transform = `translate3d(0, ${-content.scrollTop}px, 0) scale(1.04)`;
      }
    };
    const onScroll = () => {
      if (!rafId) rafId = requestAnimationFrame(updateScroll);
    };
    updateScroll();
    content.addEventListener('scroll', onScroll, { passive: true });
    return () => {
      content.removeEventListener('scroll', onScroll);
      if (rafId) cancelAnimationFrame(rafId);
    };
  }, []);

  useEffect(() => {
    if (refreshNonce > 0) {
      try {
        Object.keys(sessionStorage).forEach(k => {
          if (k.startsWith('rx_rec_')) sessionStorage.removeItem(k);
        });
      } catch {}
      fetchPlaylists(true);
    }
  }, [refreshNonce]);

  useEffect(() => {
    if (loading) return;
    document.querySelectorAll('.playlist-section').forEach(el => el.classList.add('visible'));
  }, [loading, recentlyPlayed.length, recommended.length]);

  // Fetch AI-powered personalized recommendations from listening & search history
  const recentSig = recentlyPlayed.slice(0, 6).map(t => t.videoId).join(',');
  const searchSig = (recentSearches || []).slice(0, 5).map(s => typeof s === 'string' ? s : s.query).join(',');
  const likedSig = Object.keys(liked || {}).slice(0, 4).join(',');

  useEffect(() => {
    const likedTracks = Object.values(liked || {}).filter(v => v && v.videoId);
    const searchQueries = (recentSearches || []).map(s => typeof s === 'string' ? s : s.query).filter(Boolean);
    if (!recentlyPlayed.length && !searchQueries.length && !likedTracks.length) {
      setRecommended([]);
      setRecReason('');
      return;
    }

    const cacheKey = `rx_rec_${recentSig}_${searchSig}_${likedSig}`;
    if (refreshNonce === 0) {
      try {
        const cached = sessionStorage.getItem(cacheKey);
        if (cached) {
          const parsed = JSON.parse(cached);
          if (parsed?.tracks?.length) {
            setRecommended(parsed.tracks);
            setRecReason(parsed.reason || '');
            setRecAi(Boolean(parsed.aiPowered));
            return;
          }
        }
      } catch {}
    }

    let cancelled = false;
    fetch(`${API}/api/recommendations`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        recentTracks: recentlyPlayed.slice(0, 10).map(({ videoId, title, channel }) => ({ videoId, title, channel })),
        searchQueries: searchQueries.slice(0, 8),
        likedTracks: likedTracks.slice(0, 8).map(({ videoId, title, channel }) => ({ videoId, title, channel })),
      }),
    })
      .then(r => r.json())
      .then(d => {
        if (cancelled) return;
        const tracks = Array.isArray(d.tracks) ? d.tracks.slice(0, 6) : [];
        setRecommended(tracks);
        setRecReason(d.reason || '');
        setRecAi(Boolean(d.aiPowered));
        if (tracks.length > 0) {
          try { sessionStorage.setItem(cacheKey, JSON.stringify({ tracks, reason: d.reason || '', aiPowered: Boolean(d.aiPowered) })); } catch {}
        }
      })
      .catch(() => {});

    return () => { cancelled = true; };
  }, [recentSig, searchSig, likedSig, refreshNonce]);

  useEffect(() => {
    if (loading) return;
    const onMove = (e) => {
      const card = e.currentTarget;
      const rect = card.getBoundingClientRect();
      card.style.setProperty('--mx', `${((e.clientX - rect.left) / rect.width) * 100}%`);
      card.style.setProperty('--my', `${((e.clientY - rect.top) / rect.height) * 100}%`);
    };
    const cards = document.querySelectorAll('.track-card');
    cards.forEach(c => c.addEventListener('mousemove', onMove));
    return () => cards.forEach(c => c.removeEventListener('mousemove', onMove));
  }, [loading, playlists]);

  const fetchPlaylists = async (forceFresh = false) => {
    try {
      setSyncing(true);
      setError('');
      const res = await fetch(`${API}/api/playlists/all${forceFresh ? '?fresh=1' : ''}`);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Failed to load playlists');
      setPlaylists(data);
      setLoading(false);
      setLastSync(new Date());
    } catch (err) {
      setError(err.message);
      setLoading(false);
    } finally {
      setSyncing(false);
    }
  };

  const categories = [
    { key: 'trending', title: "Today's biggest hits", Icon: TrendingUp },
    { key: 'hindiTop', title: 'Top Hindi Songs', Icon: Music },
    { key: 'englishTop', title: 'Top English Songs', Icon: Disc3 },
    { key: 'punjabi', title: 'Punjabi Hits', Icon: ListMusic },
    { key: 'romantic', title: 'Romantic', Icon: Heart },
    { key: 'party', title: 'Party Anthems', Icon: Sparkles },
  ];

  const sidePicks = recommended.length > 0 ? recommended.slice(0, 4) : (playlists.hindiTop || []).slice(0, 4);
  const sidePicksTitle = recommended.length > 0 ? 'Recommended for You' : 'Top Picks';
  useMissingDurations([
    ...recentlyPlayed,
    ...sidePicks,
    ...(playlists.trending || []).slice(0, 4),
    ...(playlists.hindiTop || []).slice(0, 4),
    ...(playlists.englishTop || []).slice(0, 4),
    ...(playlists.punjabi || []).slice(0, 4),
    ...(playlists.romantic || []).slice(0, 4),
    ...(playlists.party || []).slice(0, 4),
  ]);

  if (loading) return <div className="home-loading"><Loader2 size={32} className="spin" /><p>Loading playlists...</p></div>;
  if (error) return <div className="home-error"><AlertCircle size={32} /><p>{error}</p><button onClick={() => { setLoading(true); setError(''); fetchPlaylists(); }}>Retry</button></div>;

  const currentSlide = heroSlides[heroIdx];
  const isSlideActive = currentSlide && activeItem?.videoId === currentSlide.videoId;

  const renderSideRow = (item, list, keyPrefix) => {
    const isRowActive = activeItem?.videoId === item.videoId;
    return (
      <div
        key={`${keyPrefix}-${item.videoId}`}
        className={`side-track-row${isRowActive ? ' active' : ''}`}
        onClick={() => onPlayTrack(item)}
      >
        <div className="side-track-thumb">
          <img src={item.thumbnail} alt={item.title} />
          <div className="side-track-play">
            {isRowActive && downloading
              ? <Loader2 size={14} className="spin" style={{ color: '#fff' }} />
              : isRowActive && isPlaying
                ? <Pause size={14} fill="#fff" stroke="#fff" />
                : <Play size={14} fill="#fff" stroke="#fff" style={{ marginLeft: 1 }} />}
          </div>
        </div>
        <div className="side-track-meta">
          <p className="side-track-title">{item.title}</p>
          <p className="side-track-ch">{item.channel}</p>
        </div>
        {getCachedDuration(item.videoId, item.duration) && (
          <span style={{ fontSize: 11, fontWeight: 600, color: '#71717a', fontVariantNumeric: 'tabular-nums', flexShrink: 0 }}>
            {getCachedDuration(item.videoId, item.duration)}
          </span>
        )}
        <button
          type="button"
          className="side-track-like"
          style={{ color: liked[item.videoId] ? '#1ed760' : 'rgba(255,255,255,0.65)' }}
          onClick={e => { e.stopPropagation(); onToggleLike(e, item.videoId, item); }}
        >
          <Heart size={16} fill={liked[item.videoId] ? '#1ed760' : 'none'} />
        </button>
      </div>
    );
  };

  return (
    <div className="home" ref={homeRef}>
      <div className="home-layout">
        <div className="home-main">
          {currentSlide ? (
            <div className="hero-ambient-wrap">
              <div
                className="hero-slideshow"
                onMouseEnter={() => setHeroPaused(true)}
                onMouseLeave={() => setHeroPaused(false)}
                onClick={() => onPlayTrack(currentSlide)}
              >
                {currentSlide.thumbnail && (
                  <div
                    className="hero-glass-backdrop"
                    style={{ backgroundImage: `url(${currentSlide.thumbnail})` }}
                  />
                )}
                <div className="hero-slide-scrim" />

                <div className="hero-slide-content">
                  <div className="hero-slide-meta">
                    <div className="hero-trending-badge">
                      <span>Trending New Hits · #{heroIdx + 1}</span>
                    </div>
                    <h1 className="hero-slide-title">{currentSlide.title}</h1>
                    <p className="hero-slide-channel">{currentSlide.channel}</p>

                    <div className="hero-slide-actions" onClick={e => e.stopPropagation()}>
                      <button
                        className="hero-play-btn"
                        onClick={() => onPlayTrack(currentSlide)}
                      >
                        {isSlideActive && downloading
                          ? <><Loader2 size={15} className="spin" /><span>Loading...</span></>
                          : isSlideActive && isPlaying
                            ? <><Pause size={15} fill="#08241d" stroke="#08241d" /><span>Playing</span></>
                            : <span>Listen now</span>}
                      </button>
                      <button
                        className={`hero-like-btn${liked[currentSlide.videoId] ? ' liked' : ''}`}
                        onClick={e => onToggleLike(e, currentSlide.videoId, currentSlide)}
                        title={liked[currentSlide.videoId] ? 'Unlike' : 'Like'}
                      >
                        <Heart size={18} fill={liked[currentSlide.videoId] ? '#1ed760' : 'none'} />
                      </button>
                    </div>
                  </div>

                  <div className="hero-slide-thumb-wrap">
                    <img src={currentSlide.thumbnail} alt={currentSlide.title} className="hero-slide-thumb" />
                    <div className="hero-slide-thumb-play">
                      {isSlideActive && downloading
                        ? <Loader2 size={24} className="spin" />
                        : isSlideActive && isPlaying
                          ? <Pause size={24} fill="#05190d" stroke="#05190d" />
                          : <Play size={24} fill="#05190d" stroke="#05190d" style={{ marginLeft: 2 }} />}
                    </div>
                  </div>
                </div>

                {heroSlides.length > 1 && (
                  <>
                    <button
                      className="hero-nav-btn prev"
                      onClick={e => { e.stopPropagation(); setHeroIdx(i => (i - 1 + heroSlides.length) % heroSlides.length); }}
                      aria-label="Previous trending song"
                    >
                      <ChevronLeft size={20} />
                    </button>
                    <button
                      className="hero-nav-btn next"
                      onClick={e => { e.stopPropagation(); setHeroIdx(i => (i + 1) % heroSlides.length); }}
                      aria-label="Next trending song"
                    >
                      <ChevronRight size={20} />
                    </button>
                    <div className="hero-dots" onClick={e => e.stopPropagation()}>
                      {heroSlides.map((s, i) => (
                        <button
                          key={s.videoId || i}
                          className={`hero-dot${i === heroIdx ? ' active' : ''}`}
                          onClick={() => setHeroIdx(i)}
                          aria-label={`Slide ${i + 1}`}
                        />
                      ))}
                    </div>
                  </>
                )}
              </div>
            </div>
          ) : null}

          <div className="home-categories">
            {categories.map(({ key, title }) => (
              playlists[key]?.length > 0 && (
                <div key={key} className="playlist-section visible">
                  <div className="playlist-header">
                    <h2>{title}</h2>
                    <a href={`#/playlist/${key}`} className="view-all">See more</a>
                  </div>
                  <div className="playlist-grid">
                    {playlists[key].slice(0, 4).map((item) => (
                      <TrackCard
                        key={item.videoId}
                        item={item}
                        list={playlists[key]}
                        activeItem={activeItem}
                        isPlaying={isPlaying}
                        downloading={downloading}
                        liked={liked}
                        onPlayTrack={onPlayTrack}
                        onToggleLike={onToggleLike}
                        playlistKey={key}
                        menuOpen={menuOpen}
                        setMenuOpen={setMenuOpen}
                      />
                    ))}
                  </div>
                </div>
              )
            ))}
          </div>
        </div>

        {(sidePicks.length > 0 || recentlyPlayed.length > 0) && (
          <aside className="home-side">
            {sidePicks.length > 0 && (
              <div className="side-section side-section--picks">
                <div className="playlist-header">
                  <h2>{sidePicksTitle}</h2>
                  {recommended.length === 0 && playlists.hindiTop?.length > 0 && (
                    <a href="#/playlist/hindiTop" className="view-all">See more</a>
                  )}
                </div>
                <div className="side-panel">
                  {sidePicks.map(item => renderSideRow(item, recommended.length > 0 ? recommended : playlists.hindiTop, 'pick'))}
                </div>
              </div>
            )}

            {recentlyPlayed.length > 0 && (
              <div className="side-section side-section--recent">
                <div className="playlist-header">
                  <h2>Recently played</h2>
                </div>
                <div className="side-panel">
                  {recentlyPlayed.slice(0, 6).map(item => renderSideRow(item, recentlyPlayed, 'recent'))}
                </div>
              </div>
            )}
          </aside>
        )}
      </div>
    </div>
  );
}
