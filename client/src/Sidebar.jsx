import { useState, useEffect } from 'react'
import { Home, Heart, Plus, ListMusic, Trash2, Radio, Mic2, Flame } from 'lucide-react'
import { usePlaylists } from './PlaylistContext'

export default function Sidebar({ user, liked, onPlayTrack, activeItem, isPlaying, onLogout, navigate, currentRoute }) {
  const { playlists, loaded, fetchPlaylists, createPlaylist, deletePlaylist } = usePlaylists()
  const [newPlaylistName, setNewPlaylistName] = useState('')
  const [creating, setCreating] = useState(false)
  const [showCreateInput, setShowCreateInput] = useState(false)

  useEffect(() => { if (!loaded) fetchPlaylists() }, [loaded])

  const handleCreate = async () => {
    if (!newPlaylistName.trim()) return
    setCreating(true)
    try {
      await createPlaylist(newPlaylistName.trim())
      setNewPlaylistName('')
      setShowCreateInput(false)
    } catch {}
    setCreating(false)
  }

  const handleDelete = async (e, id) => {
    e.stopPropagation()
    await deletePlaylist(id)
    if (currentRoute === `/my-playlist/${id}`) navigate('/')
  }

  const isActive = (path) => currentRoute === path || currentRoute.startsWith(path + '/')
  const likedCount = Object.values(liked).filter(Boolean).length

  const S = {
    sidebar: { width: 240, height: '100%', flexShrink: 0, background: '#1b1d1e', borderRight: '1px solid rgba(255,255,255,0.05)', display: 'flex', flexDirection: 'column', overflowY: 'auto', overflowX: 'hidden', scrollbarWidth: 'none', fontFamily: "'Plus Jakarta Sans','Inter',sans-serif" },
    logoBar: { height: 74, flexShrink: 0, display: 'flex', alignItems: 'center', gap: 10, padding: '0 22px', cursor: 'pointer', marginBottom: 4 },
    section: { padding: '16px 22px 8px', fontSize: 12, fontWeight: 700, color: '#9ca3af', letterSpacing: '0.02em' },
    navItem: (active) => ({ display: 'flex', alignItems: 'center', gap: 14, padding: '12px 22px', margin: '2px 0', cursor: 'pointer', fontSize: 14, fontWeight: active ? 700 : 500, color: active ? '#1ed760' : '#a1a1aa', background: 'transparent', border: 'none', transition: 'color 0.18s ease' }),
    navIcon: (active) => ({ fontSize: 18, color: active ? '#ffffff' : '#a1a1aa', flexShrink: 0, transition: 'color 0.18s ease' }),
    divider: { height: 1, background: 'rgba(255,255,255,0.05)', margin: '14px 22px' },
    playlistRow: (active) => ({ display: 'flex', alignItems: 'center', gap: 12, padding: '10px 14px 10px 22px', margin: '1px 0', cursor: 'pointer', color: active ? '#1ed760' : '#a1a1aa', background: 'transparent', border: 'none', transition: 'color 0.15s' }),
    iconBtn: { background: 'none', border: 'none', cursor: 'pointer', padding: 4, borderRadius: 6, display: 'flex', alignItems: 'center', color: '#8e8e93', transition: 'color 0.15s', flexShrink: 0 },
    createInput: { display: 'flex', gap: 6, padding: '6px 14px 6px 22px', alignItems: 'center' },
    userCard: { margin: '8px 12px', borderRadius: 12, padding: '12px 14px', background: 'rgba(255,255,255,0.04)', border: '1px solid rgba(255,255,255,0.06)', display: 'flex', alignItems: 'center', gap: 10 },
    avatar: { width: 36, height: 36, borderRadius: '50%', flexShrink: 0, background: 'linear-gradient(135deg,#1ed760,#169c46)', display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: 14, fontWeight: 800, color: '#05190d' },
    logoutBtn: { display: 'flex', alignItems: 'center', gap: 8, padding: '10px 22px', cursor: 'pointer', fontSize: 13, fontWeight: 600, color: '#f87171', background: 'transparent', border: 'none', transition: 'opacity 0.2s', width: '100%' },
    badge: { marginLeft: 'auto', fontSize: 10, background: 'rgba(30, 215, 96,0.14)', color: '#1ed760', borderRadius: 100, padding: '1px 7px', fontWeight: 700, flexShrink: 0 },
  }

  return (
    <div style={S.sidebar}>
      <div style={S.logoBar} onClick={() => navigate('/')}>
        <img src="/logo.svg" alt="Relaxify" style={{ width: 32, height: 32, borderRadius: 9, flexShrink: 0 }} />
        <span style={{ fontSize: '1.25rem', fontWeight: 800, color: '#fff', letterSpacing: '-0.5px' }}>
          Relax<span style={{ color: '#1ed760' }}>ify</span>
        </span>
      </div>

      <div style={S.section}>Menu</div>

      <div style={S.navItem(isActive('/'))} onClick={() => navigate('/')}>
        <Home size={18} style={S.navIcon(isActive('/'))} fill={isActive('/') ? '#ffffff' : 'none'} />
        Home
      </div>

      <div style={S.navItem(isActive('/radio'))} onClick={() => navigate('/radio')}>
        <Radio size={18} style={S.navIcon(isActive('/radio'))} />
        Radio
      </div>

      <div style={S.navItem(isActive('/artists'))} onClick={() => navigate('/artists')}>
        <Mic2 size={18} style={S.navIcon(isActive('/artists'))} />
        Artists
      </div>

      <div style={S.navItem(isActive('/trends'))} onClick={() => navigate('/trends')}>
        <Flame size={18} style={S.navIcon(isActive('/trends'))} fill={isActive('/trends') ? '#ffffff' : 'none'} />
        Trends
      </div>

      <div style={S.navItem(isActive('/liked'))} onClick={() => navigate('/liked')}>
        <Heart size={18} style={S.navIcon(isActive('/liked'))} fill={isActive('/liked') ? '#ffffff' : 'none'} />
        Liked Songs
        {likedCount > 0 && <span style={S.badge}>{likedCount}</span>}
      </div>

      <div style={S.divider} />

      <div style={{ display: 'flex', alignItems: 'center', padding: '12px 22px 6px' }}>
        <span style={{ fontSize: 12, fontWeight: 700, color: '#9ca3af', letterSpacing: '0.02em', flex: 1 }}>My Playlists</span>
        <button style={{ ...S.iconBtn, color: '#555' }} title="New playlist"
          onClick={() => setShowCreateInput(v => !v)}
          onMouseEnter={e => e.currentTarget.style.color = '#1ed760'}
          onMouseLeave={e => e.currentTarget.style.color = '#555'}>
          <Plus size={18} />
        </button>
      </div>

      {showCreateInput && (
        <div style={S.createInput}>
          <input autoFocus
            style={{ flex: 1, padding: '7px 10px', borderRadius: 8, background: 'rgba(0,0,0,0.4)', border: '1px solid rgba(255,255,255,0.1)', color: '#fff', fontSize: 12, outline: 'none', fontFamily: 'inherit' }}
            placeholder="Playlist name..."
            value={newPlaylistName}
            onChange={e => setNewPlaylistName(e.target.value)}
            onKeyDown={e => { if (e.key === 'Enter') handleCreate(); if (e.key === 'Escape') { setShowCreateInput(false); setNewPlaylistName('') } }}
          />
          <button onClick={handleCreate} disabled={creating || !newPlaylistName.trim()}
            style={{ background: '#1ed760', border: 'none', borderRadius: 6, padding: '7px 10px', cursor: 'pointer', fontSize: 12, fontWeight: 700, color: '#0a0a0a', flexShrink: 0 }}>
            {creating ? '...' : 'Add'}
          </button>
        </div>
      )}

      {playlists.length === 0 && !showCreateInput && (
        <div style={{ padding: '8px 20px', fontSize: 12, color: '#3a3a3a' }}>No playlists yet. Click + to create.</div>
      )}

      {playlists.map(p => (
        <div key={p.id} style={S.playlistRow(isActive(`/my-playlist/${p.id}`))} onClick={() => navigate(`/my-playlist/${p.id}`)}>
          <ListMusic size={16} style={{ color: isActive(`/my-playlist/${p.id}`) ? '#ffffff' : '#8e8e93', flexShrink: 0 }} />
          <span style={{ fontSize: 13, fontWeight: isActive(`/my-playlist/${p.id}`) ? 700 : 500, color: isActive(`/my-playlist/${p.id}`) ? '#1ed760' : '#a1a1aa', flex: 1, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{p.name}</span>
          <span style={{ fontSize: 11, color: '#6b7280', flexShrink: 0 }}>{p.song_count}</span>
          <button style={S.iconBtn} onClick={e => handleDelete(e, p.id)}
            onMouseEnter={e => e.currentTarget.style.color = '#f87171'}
            onMouseLeave={e => e.currentTarget.style.color = '#8e8e93'}>
            <Trash2 size={15} />
          </button>
        </div>
      ))}

      <div style={{ flex: 1 }} />
      <div style={{ height: 16 }} />
    </div>
  )
}
