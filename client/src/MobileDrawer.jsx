import { useState } from 'react'
import { X, Home, Heart, Plus, ListMusic, Trash2, Radio, Mic2, Flame } from 'lucide-react'
import { usePlaylists } from './PlaylistContext'

export default function MobileDrawer({ open, onClose, user, liked, navigate, onLogout, currentRoute }) {
  const { playlists, loaded, fetchPlaylists, createPlaylist, deletePlaylist } = usePlaylists()
  const [newName, setNewName] = useState('')
  const [creating, setCreating] = useState(false)
  const [showInput, setShowInput] = useState(false)

  const go = (path) => { navigate(path); onClose() }

  const isActive = (path) => currentRoute === path || currentRoute.startsWith(path + '/')
  const likedCount = Object.values(liked).filter(Boolean).length

  const handleCreate = async () => {
    if (!newName.trim()) return
    setCreating(true)
    try { await createPlaylist(newName.trim()); setNewName(''); setShowInput(false) } catch {}
    setCreating(false)
  }

  const handleDelete = async (e, id) => {
    e.stopPropagation()
    await deletePlaylist(id)
    if (currentRoute === `/my-playlist/${id}`) go('/')
  }

  const navItem = (active) => ({
    display: 'flex', alignItems: 'center', gap: 14,
    padding: '13px 22px', margin: '2px 0', cursor: 'pointer', fontSize: 14.5, fontWeight: active ? 700 : 500,
    color: active ? '#1ed760' : '#a1a1aa',
    background: 'transparent',
    border: 'none',
    transition: 'color 0.15s',
  })

  return (
    <>
      {/* Backdrop */}
      {open && (
        <div onClick={onClose} style={{
          position: 'fixed', inset: 0, zIndex: 149,
          background: 'rgba(0,0,0,0.6)',
          backdropFilter: 'blur(4px)',
          WebkitBackdropFilter: 'blur(4px)',
          animation: 'fadeIn 0.2s ease',
        }} />
      )}

      {/* Drawer */}
      <div style={{
        position: 'fixed', top: 0, left: 0, bottom: 0,
        width: 300, maxWidth: '85vw',
        background: '#1b1d1e',
        borderRight: '1px solid rgba(255,255,255,0.06)',
        zIndex: 150,
        display: 'flex', flexDirection: 'column',
        overflowY: 'auto', overflowX: 'hidden',
        scrollbarWidth: 'none',
        transform: open ? 'translateX(0)' : 'translateX(-100%)',
        transition: 'transform 0.32s cubic-bezier(0.22,1,0.36,1)',
        fontFamily: "'Plus Jakarta Sans','Inter',sans-serif",
      }}>

        {/* Header */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', padding: '16px 18px 12px', flexShrink: 0 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <img src="/logo.svg" alt="Relaxify" style={{ width: 28, height: 28, borderRadius: 8 }} />
            <span style={{ fontSize: '1.1rem', fontWeight: 800, color: '#fff' }}>Relax<span style={{ color: '#1ed760' }}>ify</span></span>
          </div>
          <button onClick={onClose} style={{ width: 34, height: 34, borderRadius: '50%', background: 'rgba(255,255,255,0.06)', border: 'none', display: 'flex', alignItems: 'center', justifyContent: 'center', color: '#888', cursor: 'pointer' }}>
            <X size={18} />
          </button>
        </div>

        {/* Nav */}
        <div style={{ fontSize: 12, fontWeight: 700, color: '#9ca3af', letterSpacing: '0.02em', padding: '14px 22px 6px' }}>Menu</div>

        <div style={navItem(isActive('/'))} onClick={() => go('/')}>
          <Home size={19} style={{ color: isActive('/') ? '#ffffff' : '#a1a1aa' }} fill={isActive('/') ? '#ffffff' : 'none'} />
          Home
        </div>

        <div style={navItem(isActive('/radio'))} onClick={() => go('/radio')}>
          <Radio size={19} style={{ color: isActive('/radio') ? '#ffffff' : '#a1a1aa' }} />
          Radio
        </div>

        <div style={navItem(isActive('/artists'))} onClick={() => go('/artists')}>
          <Mic2 size={19} style={{ color: isActive('/artists') ? '#ffffff' : '#a1a1aa' }} />
          Artists
        </div>

        <div style={navItem(isActive('/trends'))} onClick={() => go('/trends')}>
          <Flame size={19} style={{ color: isActive('/trends') ? '#ffffff' : '#a1a1aa' }} fill={isActive('/trends') ? '#ffffff' : 'none'} />
          Trends
        </div>

        <div style={navItem(isActive('/liked'))} onClick={() => go('/liked')}>
          <Heart size={19} style={{ color: isActive('/liked') ? '#ffffff' : '#a1a1aa' }} fill={isActive('/liked') ? '#ffffff' : 'none'} />
          Liked Songs
          {likedCount > 0 && (
            <span style={{ marginLeft: 'auto', fontSize: 10, background: 'rgba(30, 215, 96,0.14)', color: '#1ed760', borderRadius: 100, padding: '2px 7px', fontWeight: 700 }}>{likedCount}</span>
          )}
        </div>

        <div style={{ height: 1, background: 'rgba(255,255,255,0.05)', margin: '10px 22px' }} />

        {/* My Playlists */}
        <div style={{ display: 'flex', alignItems: 'center', padding: '10px 22px 6px' }}>
          <span style={{ fontSize: 12, fontWeight: 700, color: '#9ca3af', letterSpacing: '0.02em', flex: 1 }}>My Playlists</span>
          <button onClick={() => setShowInput(v => !v)} style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#8e8e93', display: 'flex', alignItems: 'center', padding: 4, borderRadius: 6 }}
            onMouseEnter={e => e.currentTarget.style.color = '#1ed760'}
            onMouseLeave={e => e.currentTarget.style.color = '#8e8e93'}>
            <Plus size={19} />
          </button>
        </div>

        {showInput && (
          <div style={{ display: 'flex', gap: 6, padding: '6px 16px', alignItems: 'center' }}>
            <input autoFocus
              style={{ flex: 1, padding: '8px 12px', borderRadius: 8, background: 'rgba(255,255,255,0.06)', border: '1px solid rgba(255,255,255,0.1)', color: '#fff', fontSize: 13, outline: 'none', fontFamily: 'inherit' }}
              placeholder="Playlist name..."
              value={newName}
              onChange={e => setNewName(e.target.value)}
              onKeyDown={e => { if (e.key === 'Enter') handleCreate(); if (e.key === 'Escape') { setShowInput(false); setNewName('') } }}
            />
            <button onClick={handleCreate} disabled={creating || !newName.trim()}
              style={{ background: '#1ed760', border: 'none', borderRadius: 8, padding: '8px 12px', cursor: 'pointer', fontSize: 12, fontWeight: 700, color: '#0a0a0a', flexShrink: 0 }}>
              {creating ? '...' : 'Add'}
            </button>
          </div>
        )}

        {playlists.length === 0 && !showInput && (
          <div style={{ padding: '8px 22px', fontSize: 12, color: '#6b7280' }}>No playlists yet. Tap + to create.</div>
        )}

        {playlists.map(p => {
          const active = isActive(`/my-playlist/${p.id}`)
          return (
            <div key={p.id} onClick={() => go(`/my-playlist/${p.id}`)}
              style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '10px 16px 10px 22px', cursor: 'pointer', background: 'transparent', border: 'none', transition: 'color 0.15s' }}>
              <ListMusic size={17} style={{ color: active ? '#ffffff' : '#8e8e93', flexShrink: 0 }} />
              <span style={{ fontSize: 13.5, fontWeight: active ? 700 : 500, color: active ? '#1ed760' : '#a1a1aa', flex: 1, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{p.name}</span>
              <span style={{ fontSize: 11, color: '#6b7280', flexShrink: 0 }}>{p.song_count}</span>
              <button onClick={e => handleDelete(e, p.id)}
                style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#8e8e93', display: 'flex', alignItems: 'center', padding: 4, borderRadius: 6, flexShrink: 0 }}
                onMouseEnter={e => e.currentTarget.style.color = '#f87171'}
                onMouseLeave={e => e.currentTarget.style.color = '#8e8e93'}>
                <Trash2 size={15} />
              </button>
            </div>
          )
        })}

        <div style={{ flex: 1 }} />
        <div style={{ height: 20 }} />
      </div>
    </>
  )
}
